import { test, expect } from '@playwright/test'
import { businessToday } from '../../src/lib/dates.js'

test('employee catalog explains empty results, applies dates explicitly, and prefills requests', async ({
  page,
}) => {
  const today = businessToday()
  let empty = false
  let fail = false
  let borrowingStatus = 'AVAILABLE'
  const queries = []
  await page.route(
    /\/api\/(auth|assets|categories)(\/|$|\?)/,
    async (route) => {
      const url = new URL(route.request().url())
      if (url.pathname.endsWith('/auth/csrf'))
        return route.fulfill({
          json: { data: { headerName: 'X-CSRF-TOKEN', token: 'fixture' } },
        })
      if (url.pathname.endsWith('/auth/me'))
        return route.fulfill({
          json: {
            data: {
              id: 2,
              username: 'employee@example.com',
              firstName: 'Employee',
              lastName: 'Account',
              name: 'Employee Account',
              role: 'USER',
            },
          },
        })
      if (url.pathname.endsWith('/categories'))
        return route.fulfill({
          json: { data: [{ id: 1, name: 'Elektronik' }] },
        })
      if (url.pathname.endsWith('/assets')) {
        queries.push(url.searchParams)
        if (fail)
          return route.fulfill({
            status: 503,
            json: { message: 'Server sedang tidak tersedia.' },
          })
        const data =
          empty || url.searchParams.get('search')
            ? []
            : [
                {
                  id: 1,
                  code: 'LPT-001',
                  name: 'Laptop operasional',
                  category: { id: 1, name: 'Elektronik' },
                  availabilityStatus: 'AVAILABLE',
                  borrowingStatus,
                  borrowingAvailable: borrowingStatus === 'AVAILABLE',
                },
              ]
        return route.fulfill({
          json: {
            data,
            pagination: {
              page: 0,
              size: 10,
              totalElements: data.length,
              totalPages: data.length ? 1 : 0,
            },
          },
        })
      }
      return route.fulfill({
        status: 404,
        json: { message: 'Unexpected test request' },
      })
    },
  )
  await page.goto('/user')
  await expect(
    page.getByText('Laptop operasional', { exact: true }),
  ).toBeVisible()
  await expect(page.getByRole('button', { name: 'Berikutnya' })).toHaveCount(0)
  await page.getByLabel('Tanggal pinjam', { exact: true }).fill(today)
  await expect(page.locator('#period-state')).toContainText(
    'Tanggal belum diterapkan',
  )
  await page.getByRole('button', { name: 'Cek ketersediaan' }).click()
  await expect(page.getByRole('alert')).toContainText(
    'Isi tanggal pinjam dan tanggal kembali',
  )
  await page.getByLabel('Tanggal kembali', { exact: true }).fill(today)
  await page.getByRole('button', { name: 'Cek ketersediaan' }).click()
  await expect(page.locator('.catalog-results')).toContainText('Periode aktif:')
  await expect(page.getByRole('alert')).toHaveCount(0)
  await expect(
    page.getByText('Laptop operasional', { exact: true }),
  ).toBeVisible()
  expect(queries.at(-1).get('borrowDate')).toBe(today)
  expect(queries.at(-1).get('returnDueDate')).toBe(today)
  await page.getByRole('button', { name: 'Ajukan', exact: true }).click()
  await expect(
    page.getByRole('dialog').getByLabel('Tanggal pinjam', { exact: true }),
  ).toHaveValue(today)
  await expect(
    page.getByRole('dialog').getByLabel('Tanggal kembali', { exact: true }),
  ).toHaveValue(today)
  await page.getByRole('button', { name: 'Batal', exact: true }).click()
  await page.getByRole('button', { name: 'Reset tanggal' }).click()
  await expect(page.locator('.catalog-results')).toContainText(
    'Ketersediaan hari ini',
  )
  await page.getByLabel('Cari', { exact: true }).fill('kamera')
  await expect(
    page.getByRole('heading', { name: 'Aset tidak ditemukan' }),
  ).toBeVisible()
  await expect(page.locator('.pagination')).toHaveCount(0)
  await page.screenshot({
    path: '.integration/catalog-empty-filtered.png',
    fullPage: true,
  })
  await page.getByRole('button', { name: 'Hapus filter pencarian' }).click()
  await expect(
    page.getByText('Laptop operasional', { exact: true }),
  ).toBeVisible()
  await page.setViewportSize({ width: 1440, height: 900 })
  await page.screenshot({
    path: '.integration/catalog-desktop.png',
    fullPage: true,
  })
  for (const width of [390, 320, 768]) {
    await page.setViewportSize({ width, height: 900 })
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    ).toBeTruthy()
    await expect(
      page.getByRole('button', { name: 'Ajukan', exact: true }),
    ).toBeVisible()
    if (width === 390)
      await page.screenshot({
        path: '.integration/catalog-mobile.png',
        fullPage: true,
      })
  }
  for (const status of ['BORROWED', 'OVERDUE']) {
    borrowingStatus = status
    await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
    await expect(page.locator('tbody tr')).toContainText('Tidak tersedia')
    await expect(
      page.getByRole('button', { name: 'Ajukan', exact: true }),
    ).toBeDisabled()
  }
  borrowingStatus = 'AVAILABLE'
  await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
  await expect(
    page.getByRole('button', { name: 'Ajukan', exact: true }),
  ).toBeEnabled()
  empty = true
  await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
  await expect(
    page.getByRole('heading', { name: 'Belum ada aset untuk ditampilkan' }),
  ).toBeVisible()
  await expect(
    page.getByRole('button', { name: 'Hapus filter pencarian' }),
  ).toHaveCount(0)
  fail = true
  await page.getByRole('button', { name: 'Muat ulang', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText(
    'Server sedang tidak tersedia',
  )
  await expect(page.locator('.catalog-empty')).toHaveCount(0)
  fail = false
  await page.getByRole('button', { name: 'Coba lagi', exact: true }).click()
  await expect(
    page.getByRole('heading', { name: 'Belum ada aset untuk ditampilkan' }),
  ).toBeVisible()
})
