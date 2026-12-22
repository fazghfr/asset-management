import { statusLabels } from '../lib/status'
import { useState } from 'react'
import { useAuth } from '../auth/context'
import { Brand } from '../components/Brand'
import { OperationDialog } from '../components/OperationDialog'
import {
  Button,
  DataTable,
  ErrorNotice,
  Field,
  StatusBadge,
} from '../components/ui'
import { useDebounced, useRemote } from '../hooks/useRemote'
import { businessToday, dateLabel, validatePeriod } from '../lib/dates'

export function DashboardPage() {
  const { account, logout } = useAuth()
  const admin = account.role === 'ADMIN'
  const [tab, setTab] = useState('assets')
  const [search, setSearch] = useState('')
  const debouncedSearch = useDebounced(search.trim())
  const [filter, setFilter] = useState('')
  const [availability, setAvailability] = useState('')
  const [page, setPage] = useState(0)
  const [revision, setRevision] = useState(0)
  const [period, setPeriod] = useState({ borrowDate: '', returnDueDate: '' })
  const [draftFrom, setDraftFrom] = useState('')
  const [draftTo, setDraftTo] = useState('')
  const [periodError, setPeriodError] = useState(null)
  const [operation, setOperation] = useState(null)
  const [notice, setNotice] = useState('')
  const [logoutError, setLogoutError] = useState(null)
  const [loggingOut, setLoggingOut] = useState(false)
  const isAssets = tab === 'assets'
  const isCategories = tab === 'categories'
  const tabs = [
    ['assets', admin ? 'Kelola Aset' : 'Daftar Aset'],
    ...(admin ? [['categories', 'Kelola Kategori']] : []),
    ['requests', admin ? 'Pengajuan Peminjaman' : 'Riwayat Pengajuan'],
  ]
  const title = isCategories
    ? 'Daftar kategori'
    : isAssets
      ? admin
        ? 'Daftar aset'
        : 'Aset yang dapat diajukan'
      : admin
        ? 'Semua pengajuan'
        : 'Pengajuan saya'
  const description = isCategories
    ? 'Tambah, ubah, atau hapus kategori aset.'
    : isAssets
      ? admin
        ? 'Tambah, ubah, atau hapus data aset.'
        : 'Pilih aset, lalu tentukan periode peminjaman.'
      : admin
        ? 'Tinjau permintaan dan konfirmasi pengembalian.'
        : 'Pantau status permintaan peminjaman Anda.'
  const categoriesResult = useRemote('/categories', {}, revision)
  const categories = categoriesResult.data
  const path = isCategories
    ? '/categories'
    : isAssets
      ? admin
        ? '/admin/assets'
        : '/assets'
      : admin
        ? '/admin/requisitions'
        : '/requisitions/me'
  const query = isCategories
    ? { search: debouncedSearch }
    : {
        page,
        size: 10,
        search: debouncedSearch,
        ...(isAssets
          ? {
              categoryId: filter,
              ...(admin ? { availabilityStatus: availability } : period),
            }
          : { status: filter }),
      }
  const result = useRemote(path, query, revision)
  const rows = result.data

  function changeTab(next) {
    setTab(next)
    setSearch('')
    setFilter('')
    setAvailability('')
    setPage(0)
    setNotice('')
  }
  function refresh() {
    setRevision((value) => value + 1)
  }
  function applyPeriod(event) {
    event.preventDefault()
    const failure = validatePeriod(draftFrom, draftTo, { future: true })
    setPeriodError(failure ? new Error(failure) : null)
    if (!failure) {
      setPeriod({ borrowDate: draftFrom, returnDueDate: draftTo })
      setPage(0)
    }
  }
  async function handleLogout() {
    if (loggingOut) return
    setLoggingOut(true)
    setLogoutError(null)
    try {
      await logout()
    } catch (error) {
      setLogoutError(error)
    } finally {
      setLoggingOut(false)
    }
  }
  function saved(type) {
    setOperation(null)
    setPage(0)
    if (type === 'borrow') {
      changeTab('requests')
      setNotice('Pengajuan peminjaman berhasil dikirim.')
    } else
      setNotice(
        type.endsWith('delete')
          ? 'Data berhasil dihapus.'
          : 'Perubahan berhasil disimpan.',
      )
    refresh()
  }
  function open(type, item) {
    setNotice('')
    setOperation({ type, item })
  }
  const action = (label, type, item, primary = false) => (
    <Button
      className="small"
      primary={primary}
      onClick={() => open(type, item)}
    >
      {label}
    </Button>
  )
  const headers = isCategories
    ? ['Nama kategori', 'Jumlah aset aktif', 'Aksi']
    : isAssets
      ? [
          'Kode',
          'Nama aset',
          'Kategori',
          ...(admin ? ['Status operasional'] : []),
          admin
            ? 'Status peminjaman'
            : period.borrowDate
              ? 'Ketersediaan periode'
              : 'Ketersediaan hari ini',
          'Aksi',
        ]
      : [
          'Aset',
          ...(admin ? ['Pemohon'] : []),
          'Tgl. pinjam',
          'Tgl. kembali',
          'Status',
          'Aksi',
        ]
  return (
    <>
      <header className="bar">
        <Brand />
        <div className="account">
          <div className="identity">
            <strong>{account.username}</strong>
            <small>{admin ? 'Administrator' : 'Karyawan'}</small>
          </div>
          <Button disabled={loggingOut} onClick={handleLogout}>
            {loggingOut ? 'Keluar…' : 'Keluar'}
          </Button>
        </div>
      </header>
      <main id="main" className="content">
        <div className="intro">
          <h1>{admin ? 'Dashboard Admin' : 'Peminjaman Aset'}</h1>
          <p className="muted">
            {admin
              ? 'Kelola aset, kategori, dan pengajuan peminjaman.'
              : 'Cari aset kantor dan ajukan peminjaman sesuai kebutuhan.'}
          </p>
        </div>
        <ErrorNotice error={logoutError} />
        <nav className="tabs" aria-label="Bagian dashboard">
          {tabs.map(([value, label]) => (
            <button
              key={value}
              className={'tab ' + (tab === value ? 'active' : '')}
              type="button"
              aria-current={tab === value ? 'page' : undefined}
              onClick={() => changeTab(value)}
            >
              {label}
            </button>
          ))}
        </nav>
        {notice && (
          <p className="success-notice" role="status">
            {notice}
          </p>
        )}
        <section className="panel" aria-labelledby="panel-title">
          <div className="panelhead">
            <div>
              <h2 id="panel-title">{title}</h2>
              <p className="muted">{description}</p>
            </div>
            <div className="actions">
              <Button
                className="small"
                onClick={refresh}
                disabled={result.loading}
              >
                Muat ulang
              </Button>
              {admin && (isAssets || isCategories) && (
                <Button
                  primary
                  onClick={() =>
                    open(isCategories ? 'category-add' : 'asset-add')
                  }
                  disabled={
                    isAssets &&
                    (categoriesResult.loading ||
                      Boolean(categoriesResult.error))
                  }
                >
                  + Tambah {isCategories ? 'kategori' : 'aset'}
                </Button>
              )}
            </div>
          </div>
          <div className="tools">
            <Field label="Cari" id="search" className="find">
              <input
                id="search"
                type="search"
                value={search}
                onChange={(event) => {
                  setSearch(event.target.value)
                  setPage(0)
                }}
                placeholder={
                  isCategories
                    ? 'Cari nama kategori'
                    : !isAssets && admin
                      ? 'Cari aset atau pemohon'
                      : 'Cari nama atau kode aset'
                }
              />
            </Field>
            {!isCategories && (
              <Field label={isAssets ? 'Kategori' : 'Status'} id="filter">
                <select
                  id="filter"
                  value={filter}
                  onChange={(event) => {
                    setFilter(event.target.value)
                    setPage(0)
                  }}
                  disabled={isAssets && categoriesResult.loading}
                >
                  <option value="">Semua</option>
                  {isAssets
                    ? categories.map((category) => (
                        <option key={category.id} value={category.id}>
                          {category.name}
                        </option>
                      ))
                    : ['PENDING', 'APPROVED', 'REJECTED', 'RETURNED'].map(
                        (status) => (
                          <option key={status} value={status}>
                            {statusLabels[status]}
                          </option>
                        ),
                      )}
                </select>
              </Field>
            )}
            {isAssets && admin && (
              <Field label="Status operasional" id="operationalFilter">
                <select
                  id="operationalFilter"
                  value={availability}
                  onChange={(event) => {
                    setAvailability(event.target.value)
                    setPage(0)
                  }}
                >
                  <option value="">Semua</option>
                  <option value="AVAILABLE">Tersedia</option>
                  <option value="UNAVAILABLE">Tidak tersedia</option>
                </select>
              </Field>
            )}
          </div>
          {isAssets && !admin && (
            <form className="tools period-tools" onSubmit={applyPeriod}>
              <Field label="Tanggal pinjam" id="borrowDate">
                <input
                  id="borrowDate"
                  type="date"
                  min={businessToday()}
                  value={draftFrom}
                  onChange={(event) => setDraftFrom(event.target.value)}
                />
              </Field>
              <Field label="Tanggal kembali" id="returnDueDate">
                <input
                  id="returnDueDate"
                  type="date"
                  min={draftFrom || businessToday()}
                  value={draftTo}
                  onChange={(event) => setDraftTo(event.target.value)}
                />
              </Field>
              <Button type="submit">Cek ketersediaan</Button>
              <Button
                onClick={() => {
                  setDraftFrom('')
                  setDraftTo('')
                  setPeriod({ borrowDate: '', returnDueDate: '' })
                  setPeriodError(null)
                  setPage(0)
                }}
              >
                Reset tanggal
              </Button>
              <p className="muted period-caption">
                {period.borrowDate
                  ? 'Periode aktif: ' +
                    dateLabel(period.borrowDate) +
                    ' – ' +
                    dateLabel(period.returnDueDate)
                  : 'Menampilkan ketersediaan hari ini.'}
              </p>
            </form>
          )}
          <div className="panel-notices">
            <ErrorNotice error={periodError} />
            <ErrorNotice error={result.error} />
            {!isCategories && <ErrorNotice error={categoriesResult.error} />}
            {(result.error || (!isCategories && categoriesResult.error)) && (
              <Button onClick={refresh}>Coba lagi</Button>
            )}
          </div>
          {!result.error && (
            <DataTable
              headers={headers}
              count={rows.length}
              loading={result.loading}
              pagination={result.pagination}
              onPage={setPage}
            >
              {rows.map((item) =>
                isCategories ? (
                  <tr key={item.id}>
                    <td>
                      <strong>{item.name}</strong>
                    </td>
                    <td>{item.activeAssetCount}</td>
                    <td>
                      <div className="actions">
                        {action('Ubah', 'category-edit', item)}
                        {action('Hapus', 'category-delete', item)}
                      </div>
                    </td>
                  </tr>
                ) : isAssets ? (
                  <tr key={item.id}>
                    <td className="code">{item.code}</td>
                    <td>
                      <strong>{item.name}</strong>
                    </td>
                    <td>{item.category.name}</td>
                    {admin && (
                      <td>
                        <StatusBadge status={item.availabilityStatus} />
                      </td>
                    )}
                    <td>
                      <StatusBadge status={item.borrowingStatus} />
                    </td>
                    <td>
                      <div className="actions">
                        {admin ? (
                          <>
                            <Button
                              className="small"
                              disabled={
                                categoriesResult.loading ||
                                Boolean(categoriesResult.error)
                              }
                              onClick={() => open('asset-edit', item)}
                            >
                              Ubah
                            </Button>
                            {action('Hapus', 'asset-delete', item)}
                          </>
                        ) : (
                          action('Ajukan', 'borrow', item, true)
                        )}
                      </div>
                    </td>
                  </tr>
                ) : (
                  <tr key={item.id}>
                    <td>
                      <strong>{item.asset.name}</strong>
                      <br />
                      <span className="code">{item.asset.code}</span>
                    </td>
                    {admin && <td>{item.requestedBy.username}</td>}
                    <td>{dateLabel(item.borrowDate)}</td>
                    <td>{dateLabel(item.returnDueDate)}</td>
                    <td>
                      <StatusBadge status={item.status} />
                      {item.overdue && (
                        <span className="overdue-label">Terlambat</span>
                      )}
                    </td>
                    <td>
                      <div className="actions">
                        {admin && item.status === 'PENDING' && (
                          <>
                            {action('Setujui', 'approve', item, true)}
                            {action('Tolak', 'reject', item)}
                          </>
                        )}
                        {admin &&
                          item.status === 'APPROVED' &&
                          item.borrowDate <= businessToday() &&
                          action('Kembalikan', 'return', item, true)}
                        {action('Detail', 'detail', item)}
                      </div>
                    </td>
                  </tr>
                ),
              )}
            </DataTable>
          )}
        </section>
        {(isCategories || (isAssets && !admin)) && (
          <p className="hint">
            <span aria-hidden="true">i</span>
            {isCategories
              ? 'Kategori yang masih digunakan oleh aset, termasuk aset yang telah dihapus, tidak dapat dihapus.'
              : 'Aset yang dipinjam hari ini mungkin tersedia pada tanggal lain. Ketersediaan dipastikan saat pengajuan.'}
          </p>
        )}
      </main>
      {operation && (
        <OperationDialog
          key={operation.type + (operation.item?.id ?? '')}
          operation={operation}
          admin={admin}
          categories={categories}
          from={period.borrowDate}
          to={period.returnDueDate}
          onClose={() => setOperation(null)}
          onSuccess={saved}
        />
      )}
    </>
  )
}
