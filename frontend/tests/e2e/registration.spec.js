import { test, expect } from '@playwright/test'

test('registration validates, handles duplicates, and signs in with the real API', async ({
  page,
}) => {
  test.skip(
    !process.env.E2E_API_URL,
    'Use npm run test:e2e for the disposable backend.',
  )
  const username = 'employee-' + Date.now() + '@example.com'
  const password = 'Office borrowing 2026!'
  await page.goto('/login')
  await page.getByRole('link', { name: 'Daftar', exact: true }).click()
  await expect(page).toHaveURL(/register$/)
  await expect(
    page.getByRole('heading', { name: 'Daftar akun', exact: true }),
  ).toBeVisible()
  await page.getByLabel('Nama depan', { exact: true }).fill('Employee')
  await page.getByLabel('Nama belakang', { exact: true }).fill('Testing')
  await page.getByLabel('Email', { exact: true }).fill(username)
  await page.getByLabel('Kata sandi', { exact: true }).fill('short')
  await page.getByLabel('Konfirmasi kata sandi', { exact: true }).fill('short')
  await page.getByRole('button', { name: 'Daftar', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('minimal 12 karakter')
  await page.getByLabel('Kata sandi', { exact: true }).fill(password)
  await page.getByRole('button', { name: 'Daftar', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('tidak cocok')
  await expect(
    page.getByLabel('Konfirmasi kata sandi', { exact: true }),
  ).toBeFocused()
  await page.getByLabel('Konfirmasi kata sandi', { exact: true }).fill(password)
  await page
    .getByRole('button', { name: 'Lihat konfirmasi kata sandi', exact: true })
    .click()
  await expect(
    page.getByLabel('Konfirmasi kata sandi', { exact: true }),
  ).toHaveAttribute('type', 'text')
  await page.screenshot({
    path: '.integration/register-desktop.png',
    fullPage: true,
  })
  await page.setViewportSize({ width: 390, height: 844 })
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBeTruthy()
  await page.screenshot({
    path: '.integration/register-mobile.png',
    fullPage: true,
  })
  await page.getByRole('button', { name: 'Daftar', exact: true }).click()
  await expect(page).toHaveURL(/login$/)
  await expect(page.getByRole('status')).toContainText('Akun berhasil dibuat')
  await expect(page.getByLabel('Email', { exact: true })).toHaveValue(username)
  await page.getByRole('link', { name: 'Daftar', exact: true }).click()
  await expect(
    page.getByRole('heading', { name: 'Daftar akun', exact: true }),
  ).toBeVisible()
  await page.getByLabel('Nama depan', { exact: true }).fill('Employee')
  await page.getByLabel('Nama belakang', { exact: true }).fill('Testing')
  await page.getByLabel('Email', { exact: true }).fill(username)
  await page.getByLabel('Kata sandi', { exact: true }).fill(password)
  await page.getByLabel('Konfirmasi kata sandi', { exact: true }).fill(password)
  await page.getByRole('button', { name: 'Daftar', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('Email sudah terdaftar')
  await page.getByRole('link', { name: 'Masuk', exact: true }).click()
  await expect(
    page.getByRole('heading', { name: 'Masuk', exact: true }),
  ).toBeVisible()
  await page.setViewportSize({ width: 1440, height: 900 })
  await page.screenshot({
    path: '.integration/login-desktop.png',
    fullPage: true,
  })
  await page.getByLabel('Email', { exact: true }).fill(username)
  await page.getByLabel('Kata sandi', { exact: true }).fill(password)
  await page.getByRole('button', { name: 'Masuk', exact: true }).click()
  await expect(page).toHaveURL(/user$/)
  await expect(
    page.getByRole('heading', { name: 'Daftar Aset', exact: true }),
  ).toBeVisible()
  await expect(
    page.getByText('Employee Testing', { exact: true }),
  ).toBeVisible()
  await page.reload()
  await expect(
    page.getByText('Employee Testing', { exact: true }),
  ).toBeVisible()
  await page.goto('/register')
  await expect(page).toHaveURL(/user$/)
  await expect(
    page.getByRole('button', { name: 'Kelola Aset', exact: true }),
  ).toHaveCount(0)
})

test('registration rejection does not report invalid login credentials', async ({
  page,
}) => {
  test.skip(
    !process.env.E2E_API_URL,
    'Use npm run test:e2e for the disposable backend.',
  )
  await page.route(/\/api\/auth\/register$/, (route) =>
    route.fulfill({
      status: 401,
      json: {
        errorCode: 'UNAUTHENTICATED',
        message: 'Authentication required or invalid credentials.',
      },
    }),
  )
  await page.goto('/register')
  await page.getByLabel('Nama depan', { exact: true }).fill('Employee')
  await page.getByLabel('Nama belakang', { exact: true }).fill('Testing')
  await page.getByLabel('Email', { exact: true }).fill('testing@example.com')
  await page.getByLabel('Kata sandi', { exact: true }).fill('passwordtesting')
  await page
    .getByLabel('Konfirmasi kata sandi', { exact: true })
    .fill('passwordtesting')
  await page.getByRole('button', { name: 'Daftar', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText(
    'Registrasi ditolak oleh server',
  )
  await expect(page.getByRole('alert')).not.toContainText(
    'Email atau kata sandi salah',
  )
  await expect(page.getByLabel('Email', { exact: true })).toHaveValue(
    'testing@example.com',
  )
  await expect(page).toHaveURL(/register$/)
})
