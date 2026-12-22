import { test, expect } from '@playwright/test'
import { businessToday } from '../../src/lib/dates.js'

test('overview counts all approved pages, excludes reservations, and handles read errors', async ({
  page,
}) => {
  const today = businessToday()
  const yesterday = new Date(Date.parse(today + 'T00:00:00Z') - 86400000)
    .toISOString()
    .slice(0, 10)
  const tomorrow = new Date(Date.parse(today + 'T00:00:00Z') + 86400000)
    .toISOString()
    .slice(0, 10)
  const item = (id, overrides = {}) => ({
    id,
    asset: { id, code: 'ASSET' + id, name: 'Office equipment ' + id },
    requestedBy: {
      id: 2,
      username: 'employee@example.com',
      firstName: 'Employee',
      lastName: 'Account',
      name: 'Employee Account',
    },
    borrowDate: today,
    returnDueDate: today,
    status: 'APPROVED',
    overdue: false,
    ...overrides,
  })
  const records = Array.from({ length: 100 }, (_, index) => item(index + 1))
  records[0] = item(1, { returnDueDate: yesterday, overdue: true })
  const pending = item(200, { status: 'PENDING' })
  let fail = false
  let secondPageReads = 0
  await page.route(/\/api\/(auth|admin|categories)(\/|$|\?)/, async (route) => {
    const url = new URL(route.request().url())
    let body
    if (url.pathname.endsWith('/auth/csrf'))
      body = { data: { headerName: 'X-CSRF-TOKEN', token: 'fixture' } }
    else if (url.pathname.endsWith('/auth/me'))
      body = {
        data: {
          id: 1,
          username: 'admin@example.com',
          firstName: 'Admin',
          lastName: 'Account',
          name: 'Admin Account',
          role: 'ADMIN',
        },
      }
    else if (url.pathname.endsWith('/categories')) body = { data: [] }
    else if (url.pathname.endsWith('/admin/requisitions')) {
      if (fail)
        return route.fulfill({
          status: 503,
          json: { message: 'Server sedang tidak tersedia.' },
        })
      if (url.searchParams.get('status') === 'PENDING')
        body = {
          data: [pending],
          pagination: { page: 0, size: 5, totalElements: 8, totalPages: 2 },
        }
      else {
        const second = url.searchParams.get('page') === '1'
        if (second) secondPageReads++
        body = {
          data: second
            ? [item(101, { borrowDate: tomorrow, returnDueDate: tomorrow })]
            : records,
          pagination: {
            page: second ? 1 : 0,
            size: 100,
            totalElements: 101,
            totalPages: 2,
          },
        }
      }
    } else
      return route.fulfill({
        status: 404,
        json: { message: 'Unexpected test request' },
      })
    return route.fulfill({ json: body })
  })
  await page.goto('/admin')
  await expect(page.locator('.metric strong')).toHaveText(['8', '100', '1'])
  expect(secondPageReads).toBe(1)
  const schedule = page.locator('.dashboard-panels .panel').last()
  await expect(schedule.locator('tbody tr')).toHaveCount(5)
  await expect(schedule.locator('tbody tr').first()).toContainText(
    'Office equipment 1',
  )
  await expect(schedule.locator('tbody tr').first()).toContainText('Terlambat')
  await page.setViewportSize({ width: 390, height: 844 })
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBeTruthy()
  await page.getByRole('button', { name: 'Menu navigasi' }).click()
  await expect(
    page.getByRole('navigation', { name: 'Navigasi utama' }),
  ).toBeVisible()
  await page.screenshot({
    path: '.integration/overview-mobile.png',
    fullPage: true,
  })
  await page.getByRole('button', { name: 'Menu navigasi' }).click()
  fail = true
  await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText(
    'Server sedang tidak tersedia',
  )
  await expect(page.locator('.metrics')).toHaveCount(0)
  fail = false
  await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
  await expect(page.locator('.metric strong')).toHaveText(['8', '100', '1'])
})
