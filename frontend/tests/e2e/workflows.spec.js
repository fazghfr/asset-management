import { test, expect } from '@playwright/test'
import { businessToday } from '../../src/lib/dates.js'

test('real API workflows and session expiry', async ({ browser, baseURL }) => {
  test.skip(
    !process.env.E2E_API_URL,
    'Run npm run test:e2e to start the disposable backend.',
  )
  const adminContext = await browser.newContext({ baseURL })
  const userContext = await browser.newContext({ baseURL })
  const admin = await adminContext.newPage()
  const user = await userContext.newPage()
  const errors = []
  for (const page of [admin, user])
    page.on('pageerror', (error) => errors.push(error.message))
  const dialog = (page) => page.getByRole('dialog')
  const row = (page, text) => page.locator('tbody tr').filter({ hasText: text })
  const button = (page, name) => page.getByRole('button', { name, exact: true })
  const field = (page, name) => page.getByLabel(name, { exact: true })
  const today = businessToday()
  async function login(page, username, password) {
    await page.goto('/login')
    await field(page, 'Email').fill(username)
    await field(page, 'Kata sandi').fill(password)
    await button(page, 'Masuk').click()
    await expect(page).toHaveURL(
      new RegExp(
        '/' + (username === 'admin@example.com' ? 'admin' : 'user') + '$',
      ),
    )
  }
  async function save(page, name = 'Simpan') {
    await button(dialog(page), name).click()
    await expect(dialog(page)).toBeHidden()
  }
  async function write(path, body) {
    const csrf = (
      await (
        await adminContext.request.get(process.env.E2E_API_URL + '/auth/csrf')
      ).json()
    ).data
    const result = await adminContext.request.post(
      process.env.E2E_API_URL + path,
      { data: body, headers: { [csrf.headerName]: csrf.token } },
    )
    expect(result.ok()).toBeTruthy()
    return (await result.json()).data
  }
  try {
    await user.goto('/admin')
    await expect(user).toHaveURL(/login$/)
    await field(user, 'Email').fill('invalid@example.com')
    await field(user, 'Kata sandi').fill('invalid-password')
    await button(user, 'Masuk').click()
    await expect(user.getByRole('alert')).toContainText(
      'Email atau kata sandi salah',
    )
    await login(admin, 'admin@example.com', process.env.DEMO_ADMIN_PASSWORD)
    expect(
      (await adminContext.cookies()).find(
        (cookie) => cookie.name === 'JSESSIONID',
      ).httpOnly,
    ).toBeTruthy()
    await admin.reload()
    await expect(
      admin.getByRole('heading', { name: 'Dashboard', exact: true }),
    ).toBeVisible()

    await button(admin, 'Kelola Kategori').click()
    await button(admin, '+ Tambah kategori').click()
    await field(dialog(admin), 'Nama kategori').fill('E2E devices')
    await save(admin)
    await button(row(admin, 'E2E devices'), 'Ubah').click()
    await field(dialog(admin), 'Nama kategori').fill('E2E equipment')
    await save(admin)
    await button(admin, '+ Tambah kategori').click()
    await field(dialog(admin), 'Nama kategori').fill('E2E equipment')
    await button(dialog(admin), 'Simpan').click()
    await expect(dialog(admin).getByRole('alert')).toContainText(
      'sudah digunakan',
    )
    await button(dialog(admin), 'Batal').click()
    const opener = button(admin, '+ Tambah kategori')
    await opener.click()
    await admin.keyboard.press('Escape')
    await expect(dialog(admin)).toBeHidden()
    await expect(opener).toBeFocused()
    await opener.click()
    await field(dialog(admin), 'Nama kategori').fill('E2E temporary')
    await save(admin)
    await button(row(admin, 'E2E temporary'), 'Hapus').click()
    await save(admin, 'Hapus kategori')

    await button(admin, 'Kelola Aset').click()
    await button(admin, '+ Tambah aset').click()
    await field(dialog(admin), 'Nama aset').fill('E2E camera')
    await field(dialog(admin), 'Kode aset').fill('E2E001')
    await field(dialog(admin), 'Kategori').selectOption({
      label: 'E2E equipment',
    })
    await save(admin)
    await button(row(admin, 'E2E001'), 'Ubah').click()
    await field(dialog(admin), 'Nama aset').fill('E2E camera updated')
    await save(admin)
    await button(admin, 'Kelola Kategori').click()
    await button(row(admin, 'E2E equipment'), 'Hapus').click()
    await button(dialog(admin), 'Hapus kategori').click()
    await expect(dialog(admin).getByRole('alert')).toContainText(
      'masih digunakan',
    )
    await button(dialog(admin), 'Batal').click()

    await login(user, 'user@example.com', process.env.DEMO_USER_PASSWORD)
    await user.goto('/admin')
    await expect(user).toHaveURL(/user$/)
    await expect(button(user, 'Kelola Kategori')).toHaveCount(0)
    await field(user, 'Kategori').selectOption({ label: 'E2E equipment' })
    await field(user, 'Tanggal pinjam').fill(today)
    await button(user, 'Cek ketersediaan').click()
    await expect(user.getByRole('alert')).toContainText(
      'Isi tanggal pinjam dan tanggal kembali',
    )
    await field(user, 'Tanggal kembali').fill(today)
    await button(user, 'Cek ketersediaan').click()
    await expect(
      user.getByText('Periode aktif:', { exact: false }),
    ).toBeVisible()
    for (const purpose of ['E2E presentation', 'E2E competing request']) {
      await button(user, 'Daftar Aset').click()
      await button(row(user, 'E2E001'), 'Ajukan').click()
      if (purpose === 'E2E presentation') {
        await user.setViewportSize({ width: 390, height: 844 })
        await expect(dialog(user)).toBeVisible()
        expect(
          await dialog(user).evaluate(
            (node) => node.scrollWidth <= node.clientWidth,
          ),
        ).toBeTruthy()
        await user.screenshot({
          path: '.integration/borrow-mobile.png',
          fullPage: true,
        })
        await user.setViewportSize({ width: 1440, height: 900 })
      }
      await field(dialog(user), 'Keperluan').fill(purpose)
      await save(user, 'Ajukan')
      await expect(
        user.getByRole('heading', { name: 'Riwayat Pengajuan', exact: true }),
      ).toBeVisible()
    }
    await button(user.locator('tbody tr').first(), 'Detail').click()
    await expect(dialog(user).locator('.history li')).toHaveCount(1)
    await button(dialog(user), 'Tutup').click()
    await button(admin, 'Dashboard').click()
    await expect(admin.locator('.metric').first().locator('strong')).toHaveText(
      '2',
    )
    await expect(
      admin.locator('.dashboard-panels .panel').first().locator('tbody tr'),
    ).toHaveCount(2)
    await admin.screenshot({
      path: '.integration/overview-desktop.png',
      fullPage: true,
    })
    // Leave a form open while another session approves the loan.
    await button(user, 'Daftar Aset').click()
    await button(row(user, 'E2E001'), 'Ajukan').click()
    await field(dialog(user), 'Keperluan').fill('E2E stale catalog')
    await button(admin, 'Lihat semua').click()
    await expect(field(admin, 'Status')).toHaveValue('PENDING')
    await field(admin, 'Status').selectOption('')
    await expect(admin.locator('tbody tr')).toHaveCount(2)
    await button(admin.locator('tbody tr').last(), 'Setujui').click()
    await expect(field(dialog(admin), 'Catatan admin')).toBeEnabled()
    await field(dialog(admin), 'Catatan admin').fill('E2E approved')
    await save(admin, 'Setujui')
    await button(row(admin, 'Menunggu'), 'Setujui').click()
    await expect(field(dialog(admin), 'Catatan admin')).toBeEnabled()
    await field(dialog(admin), 'Catatan admin').fill('E2E conflict')
    await button(dialog(admin), 'Setujui').click()
    await expect(dialog(admin).getByRole('alert')).toContainText(
      'masih dipinjam dan belum dikembalikan',
    )
    await button(dialog(admin), 'Batal').click()
    await button(row(admin, 'Menunggu'), 'Tolak').click()
    await expect(field(dialog(admin), 'Catatan admin')).toBeEnabled()
    await field(dialog(admin), 'Catatan admin').fill('E2E rejected')
    await save(admin, 'Tolak')

    await button(dialog(user), 'Ajukan').click()
    await expect(dialog(user).getByRole('alert')).toContainText(
      'masih dipinjam dan belum dikembalikan',
    )
    await button(dialog(user), 'Batal').click()
    await button(user, 'Muat ulang').click()
    await expect(row(user, 'E2E001')).toContainText('Tidak tersedia')
    await expect(button(row(user, 'E2E001'), 'Ajukan')).toBeDisabled()
    const futureDate = new Date(today + 'T00:00:00Z')
    futureDate.setUTCDate(futureDate.getUTCDate() + 30)
    const futureDay = futureDate.toISOString().slice(0, 10)
    await field(user, 'Tanggal pinjam').fill(futureDay)
    await field(user, 'Tanggal kembali').fill(futureDay)
    await button(user, 'Cek ketersediaan').click()
    await expect(row(user, 'E2E001')).toContainText('Tidak tersedia')
    await expect(button(row(user, 'E2E001'), 'Ajukan')).toBeDisabled()
    await button(row(admin, 'Disetujui'), 'Kembalikan').click()
    await expect(field(dialog(admin), 'Catatan admin (opsional)')).toBeEnabled()
    await save(admin, 'Konfirmasi')
    await button(user, 'Muat ulang').click()
    await expect(row(user, 'E2E001')).toContainText('Tersedia')
    await expect(button(row(user, 'E2E001'), 'Ajukan')).toBeEnabled()
    await button(row(admin, 'Dikembalikan'), 'Detail').click()
    await expect(dialog(admin).locator('.history li')).toHaveCount(3)
    await expect(dialog(admin)).toContainText('E2E approved')
    await button(dialog(admin), 'Tutup').click()
    await button(user, 'Riwayat Pengajuan').click()
    await field(user, 'Status').selectOption('RETURNED')
    await expect(user.locator('tbody tr')).toHaveCount(1)
    await button(user.locator('tbody tr'), 'Detail').click()
    await expect(dialog(user).locator('.history li')).toHaveCount(3)
    await button(dialog(user), 'Tutup').click()

    const categories = (
      await (
        await adminContext.request.get(process.env.E2E_API_URL + '/categories')
      ).json()
    ).data
    const categoryId = categories.find(
      (item) => item.name === 'E2E equipment',
    ).id
    for (let index = 0; index < 11; index++)
      await write('/admin/assets', {
        name: 'E2E spare ' + index,
        code: 'SPARE' + index,
        categoryId,
        availabilityStatus: 'AVAILABLE',
      })
    await button(admin, 'Kelola Aset').click()
    await expect(admin.locator('tbody tr')).toHaveCount(10)
    await button(admin, 'Berikutnya').click()
    await expect(admin.locator('tbody tr')).toHaveCount(2)
    await field(admin, 'Cari').fill('SPARE10')
    await expect(admin.locator('tbody tr')).toHaveCount(1)
    await expect(admin.locator('tbody')).toContainText('SPARE10')
    await button(admin.locator('tbody tr'), 'Ubah').click()
    await field(dialog(admin), 'Status operasional').selectOption('UNAVAILABLE')
    await save(admin)
    await expect(admin.locator('tbody')).toContainText('Tidak tersedia')
    await button(admin.locator('tbody tr'), 'Hapus').click()
    await save(admin, 'Hapus aset')
    await expect(admin.locator('tbody')).toContainText('Tidak ada data')
    await field(admin, 'Cari').fill('E2E001')
    await button(row(admin, 'E2E001'), 'Hapus').click()
    await save(admin, 'Hapus aset')
    await expect(admin.locator('tbody')).toContainText('Tidak ada data')
    await button(user, 'Muat ulang').click()
    await expect(user.locator('tbody')).toContainText('E2E camera updated')
    await admin.setViewportSize({ width: 1440, height: 900 })
    await user.setViewportSize({ width: 1440, height: 900 })
    await admin.screenshot({
      path: '.integration/admin-desktop.png',
      fullPage: true,
    })
    await user.screenshot({
      path: '.integration/user-desktop.png',
      fullPage: true,
    })
    for (const page of [admin, user]) {
      await page.setViewportSize({ width: 390, height: 844 })
      expect(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
      ).toBeTruthy()
    }
    await button(admin, 'Menu navigasi').click()
    await field(admin, 'Cari').fill('')
    await expect(admin.locator('tbody tr')).toHaveCount(10)
    await admin.screenshot({
      path: '.integration/admin-mobile.png',
      fullPage: true,
    })
    await user.screenshot({
      path: '.integration/user-mobile.png',
      fullPage: true,
    })

    await button(admin, 'Kelola Kategori').click()
    await button(admin, '+ Tambah kategori').click()
    await field(dialog(admin), 'Nama kategori').fill('MUST NOT BE CREATED')
    await adminContext.clearCookies()
    let writes = 0
    admin.on('request', (request) => {
      if (
        request.method() === 'POST' &&
        request.url().endsWith('/admin/categories')
      )
        writes++
    })
    await button(dialog(admin), 'Simpan').click()
    await expect(admin).toHaveURL(/login$/)
    expect(writes).toBe(1)
    await login(admin, 'admin@example.com', process.env.DEMO_ADMIN_PASSWORD)
    const finalCategories = (
      await (
        await adminContext.request.get(process.env.E2E_API_URL + '/categories')
      ).json()
    ).data
    expect(
      finalCategories.some((item) => item.name === 'MUST NOT BE CREATED'),
    ).toBeFalsy()
    await button(user, 'Menu navigasi').click()
    await button(user, 'Keluar').click()
    await expect(user).toHaveURL(/login$/)
    await user.goto('/user')
    await expect(user).toHaveURL(/login$/)
    expect(errors).toEqual([])
  } finally {
    await adminContext.close()
    await userContext.close()
  }
})
