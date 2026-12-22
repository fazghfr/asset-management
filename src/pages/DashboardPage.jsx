import { useState } from 'react'
import { Brand } from '../components/Brand'
import { DataTable, Field, PreviewButton, StatusBadge } from '../components/ui'
import { assets, categories, previewUser, requisitions } from '../data/preview'

const dateFormatter = new Intl.DateTimeFormat('id-ID', {
  day: 'numeric',
  month: 'short',
})
const formatDate = (date) => dateFormatter.format(new Date(date + 'T00:00:00'))

export function DashboardPage({ role }) {
  const admin = role === 'ADMIN'
  const [tab, setTab] = useState('assets')
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState('')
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
  const query = search.trim().toLocaleLowerCase('id-ID')
  const matches = (text) => text.toLocaleLowerCase('id-ID').includes(query)
  const visibleAssets = assets.filter(
    (asset) =>
      (admin || asset.availabilityStatus === 'AVAILABLE') &&
      (!filter || String(asset.category.id) === filter) &&
      matches(asset.name + ' ' + asset.code),
  )
  const visibleCategories = categories.filter((category) =>
    matches(category.name),
  )
  const visibleRequests = requisitions.filter(
    (request) =>
      (admin || request.requestedBy.id === previewUser.id) &&
      (!filter || request.status === filter) &&
      matches(
        request.asset.name +
          ' ' +
          request.asset.code +
          ' ' +
          (admin ? request.requestedBy.username : ''),
      ),
  )
  function changeTab(next) {
    setTab(next)
    setSearch('')
    setFilter('')
  }
  return (
    <>
      <header className="bar">
        <Brand />
        <div className="account">
          <div className="identity">
            <strong>{admin ? 'Admin' : previewUser.username}</strong>
            <small>{admin ? 'Administrator' : 'Karyawan'}</small>
          </div>
          <button
            className="btn"
            type="button"
            disabled
            title="Tersedia setelah integrasi autentikasi"
          >
            Keluar
          </button>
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
        <nav className="tabs" aria-label="Bagian dashboard">
          {tabs.map(([value, label]) => (
            <button
              key={value}
              type="button"
              className={'tab ' + (tab === value ? 'active' : '')}
              aria-current={tab === value ? 'page' : undefined}
              onClick={() => changeTab(value)}
            >
              {label}
            </button>
          ))}
        </nav>
        <section className="panel" aria-labelledby="panel-title">
          <div className="panelhead">
            <div>
              <h2 id="panel-title">{title}</h2>
              <p className="muted">{description}</p>
            </div>
            {admin && (isAssets || isCategories) && (
              <PreviewButton primary>
                + Tambah {isCategories ? 'kategori' : 'aset'}
              </PreviewButton>
            )}
          </div>
          <div className="tools">
            <Field label="Cari" id="search" className="find">
              <input
                id="search"
                type="search"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder={
                  isCategories
                    ? 'Cari nama kategori'
                    : isAssets
                      ? 'Cari nama atau kode aset'
                      : admin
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
                  onChange={(event) => setFilter(event.target.value)}
                >
                  <option value="">Semua</option>
                  {isAssets
                    ? categories.map((category) => (
                        <option key={category.id} value={category.id}>
                          {category.name}
                        </option>
                      ))
                    : [
                        ['PENDING', 'Menunggu'],
                        ['APPROVED', 'Disetujui'],
                        ['REJECTED', 'Ditolak'],
                        ['RETURNED', 'Dikembalikan'],
                      ].map(([value, label]) => (
                        <option key={value} value={value}>
                          {label}
                        </option>
                      ))}
                </select>
              </Field>
            )}
            {isAssets && !admin && (
              <>
                <Field label="Tanggal pinjam" id="borrowDate">
                  <input
                    id="borrowDate"
                    type="date"
                    disabled
                    title="Pencarian periode tersedia setelah integrasi API"
                  />
                </Field>
                <Field label="Tanggal kembali" id="returnDueDate">
                  <input
                    id="returnDueDate"
                    type="date"
                    disabled
                    title="Pencarian periode tersedia setelah integrasi API"
                  />
                </Field>
              </>
            )}
          </div>
          {isCategories ? (
            <DataTable
              headers={['Nama kategori', 'Jumlah aset aktif', 'Aksi']}
              count={visibleCategories.length}
              noun="kategori"
            >
              {visibleCategories.map((category) => (
                <tr key={category.id}>
                  <td>
                    <strong>{category.name}</strong>
                  </td>
                  <td>{category.activeAssetCount}</td>
                  <td>
                    <div className="actions">
                      <PreviewButton>Ubah</PreviewButton>
                      <PreviewButton>Hapus</PreviewButton>
                    </div>
                  </td>
                </tr>
              ))}
            </DataTable>
          ) : isAssets ? (
            <DataTable
              headers={[
                'Kode',
                'Nama aset',
                'Kategori',
                ...(admin ? ['Status operasional'] : []),
                admin ? 'Status peminjaman' : 'Ketersediaan hari ini',
                'Aksi',
              ]}
              count={visibleAssets.length}
            >
              {visibleAssets.map((asset) => (
                <tr key={asset.id}>
                  <td className="code">{asset.code}</td>
                  <td>
                    <strong>{asset.name}</strong>
                  </td>
                  <td>{asset.category.name}</td>
                  {admin && (
                    <td>
                      <StatusBadge status={asset.availabilityStatus} />
                    </td>
                  )}
                  <td>
                    <StatusBadge status={asset.borrowingStatus} />
                  </td>
                  <td>
                    <div className="actions">
                      {admin ? (
                        <>
                          <PreviewButton>Ubah</PreviewButton>
                          <PreviewButton>Hapus</PreviewButton>
                        </>
                      ) : (
                        <PreviewButton primary>Ajukan</PreviewButton>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </DataTable>
          ) : (
            <DataTable
              headers={[
                'Aset',
                ...(admin ? ['Pemohon'] : []),
                'Tgl. pinjam',
                'Tgl. kembali',
                'Status',
                'Aksi',
              ]}
              count={visibleRequests.length}
            >
              {visibleRequests.map((request) => (
                <tr key={request.id}>
                  <td>
                    <strong>{request.asset.name}</strong>
                    <br />
                    <span className="code">{request.asset.code}</span>
                  </td>
                  {admin && <td>{request.requestedBy.username}</td>}
                  <td>{formatDate(request.borrowDate)}</td>
                  <td>{formatDate(request.returnDueDate)}</td>
                  <td>
                    <StatusBadge status={request.status} />
                  </td>
                  <td>
                    <div className="actions">
                      {admin && request.status === 'PENDING' ? (
                        <>
                          <PreviewButton primary>Setujui</PreviewButton>
                          <PreviewButton>Tolak</PreviewButton>
                        </>
                      ) : admin &&
                        request.status === 'APPROVED' &&
                        request.borrowDate <= '2026-12-22' ? (
                        <PreviewButton primary>Kembalikan</PreviewButton>
                      ) : (
                        <PreviewButton>Detail</PreviewButton>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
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
        <p className="preview-note">
          Pratinjau tampilan. Aksi data, autentikasi, dan pencarian periode akan
          diaktifkan saat integrasi API.
        </p>
      </main>
    </>
  )
}
