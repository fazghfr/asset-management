import { statusLabels } from '../lib/status'
import { useState } from 'react'
import { useAuth } from '../auth/context'
import { Workspace } from '../components/Workspace'
import { AdminOverview } from '../components/AdminOverview'
import { useOverview } from '../hooks/useOverview'
import { OperationDialog } from '../components/OperationDialog'
import { Icon } from '../components/Icon'
import {
  Button,
  DataTable,
  ErrorNotice,
  Field,
  StatusBadge,
  TableAction,
} from '../components/ui'
import { useDebounced, useRemote } from '../hooks/useRemote'
import { businessToday, dateLabel, validatePeriod } from '../lib/dates'

export function DashboardPage() {
  const { account, logout } = useAuth()
  const admin = account.role === 'ADMIN'
  const [tab, setTab] = useState(admin ? 'overview' : 'assets')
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
  const overview = useOverview(admin, revision)
  const isOverview = tab === 'overview'
  const isAssets = tab === 'assets'
  const isCategories = tab === 'categories'
  const isCatalog = isAssets && !admin
  const periodChanged =
    draftFrom !== period.borrowDate || draftTo !== period.returnDueDate
  const hasCatalogFilters = Boolean(search.trim() || filter)
  const tabs = [
    ...(admin ? [['overview', 'Dashboard']] : []),
    ['assets', admin ? 'Kelola Aset' : 'Daftar Aset'],
    ...(admin ? [['categories', 'Kelola Kategori']] : []),
    ['requests', admin ? 'Persetujuan' : 'Riwayat Pengajuan'],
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
        : 'Temukan aset untuk kebutuhan kerja Anda, lalu ajukan peminjaman.'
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
  const result = useRemote(isOverview ? null : path, query, revision)
  const rows = result.data

  function changeTab(next) {
    refresh()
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
  function resetPeriod() {
    setDraftFrom('')
    setDraftTo('')
    setPeriod({ borrowDate: '', returnDueDate: '' })
    setPeriodError(null)
    setPage(0)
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
  const action = (label, type, item, primary = false) =>
    type.endsWith('-edit') || type.endsWith('-delete') ? (
      <TableAction
        kind={type.endsWith('-edit') ? 'edit' : 'delete'}
        itemName={item.name}
        onClick={() => open(type, item)}
      />
    ) : (
      <Button
        className="small"
        primary={primary}
        disabled={type === 'borrow' && item.borrowingAvailable === false}
        onClick={() => open(type, item)}
      >
        {label}
      </Button>
    )
  const headers = isCategories
    ? ['Nama kategori', 'Jumlah aset aktif', 'Aksi']
    : isAssets
      ? [
          ...(admin ? ['Kode', 'Nama aset'] : ['Aset']),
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
      <Workspace
        account={account}
        tab={tab}
        tabs={tabs}
        onTab={changeTab}
        pending={overview.error || overview.loading ? 0 : overview.pendingCount}
        loggingOut={loggingOut}
        onLogout={handleLogout}
        logoutError={logoutError}
      >
        {notice && (
          <p className="success-notice" role="status">
            {notice}
          </p>
        )}
        {isOverview ? (
          <AdminOverview
            result={overview}
            open={open}
            refresh={refresh}
            onRequests={(status) => {
              changeTab('requests')
              setFilter(status)
            }}
          />
        ) : (
          <>
            <div className="page-heading">
              <div className="intro">
                <h1>
                  {isCategories
                    ? 'Kelola Kategori'
                    : isAssets
                      ? admin
                        ? 'Kelola Aset'
                        : 'Daftar Aset'
                      : admin
                        ? 'Persetujuan Peminjaman'
                        : 'Riwayat Pengajuan'}
                </h1>
                <p className="muted">{description}</p>
              </div>
              <div className="actions">
                <Button onClick={refresh} disabled={result.loading}>
                  {isCatalog && <Icon name="refresh" />}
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
            <section
              className={'panel' + (isCatalog ? ' asset-catalog' : '')}
              aria-label={title}
            >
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
                <form className="catalog-period" onSubmit={applyPeriod}>
                  <div className="period-heading">
                    <Icon name="calendar" />
                    <div>
                      <h2>Cek periode peminjaman</h2>
                      <p className="muted">
                        Opsional. Pilih tanggal untuk melihat ketersediaan pada
                        periode Anda.
                      </p>
                    </div>
                  </div>
                  <div className="period-fields">
                    <Field label="Tanggal pinjam" id="borrowDate">
                      <input
                        id="borrowDate"
                        type="date"
                        min={businessToday()}
                        value={draftFrom}
                        onChange={(event) => {
                          setDraftFrom(event.target.value)
                          setPeriodError(null)
                        }}
                        aria-describedby="period-state"
                        aria-invalid={Boolean(periodError)}
                      />
                    </Field>
                    <Field label="Tanggal kembali" id="returnDueDate">
                      <input
                        id="returnDueDate"
                        type="date"
                        min={draftFrom || businessToday()}
                        value={draftTo}
                        onChange={(event) => {
                          setDraftTo(event.target.value)
                          setPeriodError(null)
                        }}
                        aria-describedby="period-state"
                        aria-invalid={Boolean(periodError)}
                      />
                    </Field>
                    <Button type="submit" primary>
                      Cek ketersediaan
                    </Button>
                    {(draftFrom || draftTo || period.borrowDate) && (
                      <Button className="reset-period" onClick={resetPeriod}>
                        Reset tanggal
                      </Button>
                    )}
                  </div>
                  <ErrorNotice error={periodError} />
                  <p className="muted" id="period-state" role="status">
                    {periodChanged
                      ? 'Tanggal belum diterapkan. Klik Cek ketersediaan untuk memperbarui hasil.'
                      : 'Tanggal yang dipilih akan terisi otomatis saat Anda mengajukan peminjaman.'}
                  </p>
                </form>
              )}
              <div className="panel-notices">
                <ErrorNotice error={result.error} />
                {!isCategories && (
                  <ErrorNotice error={categoriesResult.error} />
                )}
                {(result.error ||
                  (!isCategories && categoriesResult.error)) && (
                  <Button onClick={refresh}>Coba lagi</Button>
                )}
              </div>
              {isCatalog && !result.error && (
                <div className="catalog-results" role="status">
                  <h2>
                    {result.loading
                      ? 'Memuat aset…'
                      : `${result.pagination?.totalElements ?? rows.length} aset${hasCatalogFilters ? ' ditemukan' : ''}`}
                  </h2>
                  <span className="muted">
                    {period.borrowDate
                      ? 'Periode aktif: ' +
                        dateLabel(period.borrowDate) +
                        ' – ' +
                        dateLabel(period.returnDueDate)
                      : 'Ketersediaan hari ini · ' + dateLabel(businessToday())}
                  </span>
                </div>
              )}
              {!result.error && (
                <DataTable
                  headers={headers}
                  count={rows.length}
                  loading={result.loading}
                  pagination={result.pagination}
                  onPage={setPage}
                  compactPagination={isCatalog}
                  emptyState={
                    isCatalog && (
                      <div className="catalog-empty">
                        <Icon name={hasCatalogFilters ? 'search' : 'assets'} />
                        <h2>
                          {hasCatalogFilters
                            ? 'Aset tidak ditemukan'
                            : 'Belum ada aset untuk ditampilkan'}
                        </h2>
                        <p className="muted">
                          {hasCatalogFilters
                            ? 'Coba kata kunci lain atau hapus filter kategori untuk melihat lebih banyak aset.'
                            : 'Daftar aset akan muncul di sini setelah ditambahkan oleh admin.'}
                        </p>
                        {hasCatalogFilters && (
                          <Button
                            onClick={() => {
                              setSearch('')
                              setFilter('')
                              setPage(0)
                            }}
                          >
                            Hapus filter pencarian
                          </Button>
                        )}
                      </div>
                    )
                  }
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
                        {admin && <td className="code">{item.code}</td>}
                        <td
                          className={
                            isCatalog ? 'catalog-asset-name' : undefined
                          }
                        >
                          <strong>{item.name}</strong>
                          {isCatalog && (
                            <span className="code">{item.code}</span>
                          )}
                        </td>
                        <td data-label="Kategori">{item.category.name}</td>
                        {admin && (
                          <td>
                            <StatusBadge status={item.availabilityStatus} />
                          </td>
                        )}
                        <td data-label="Ketersediaan">
                          <StatusBadge
                            status={
                              isCatalog &&
                              ['BORROWED', 'OVERDUE'].includes(
                                item.borrowingStatus,
                              )
                                ? 'UNAVAILABLE'
                                : item.borrowingStatus
                            }
                          />
                        </td>
                        <td
                          className={
                            isCatalog ? 'catalog-asset-action' : undefined
                          }
                        >
                          <div className="actions">
                            {admin ? (
                              <>
                                <TableAction
                                  kind="edit"
                                  itemName={item.name}
                                  disabled={
                                    categoriesResult.loading ||
                                    Boolean(categoriesResult.error)
                                  }
                                  onClick={() => open('asset-edit', item)}
                                />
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
                        {admin && <td>{item.requestedBy.name}</td>}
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
                  ? 'Kategori dapat dihapus setelah semua aset aktif di dalamnya dihapus atau dipindahkan ke kategori lain.'
                  : 'Aset yang dipinjam hari ini mungkin tersedia pada tanggal lain. Ketersediaan dipastikan saat pengajuan.'}
              </p>
            )}
          </>
        )}
      </Workspace>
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
