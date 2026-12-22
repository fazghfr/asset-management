const labels = {
  AVAILABLE: 'Tersedia',
  UNAVAILABLE: 'Tidak tersedia',
  BORROWED: 'Dipinjam',
  RESERVED: 'Dipesan',
  OVERDUE: 'Terlambat',
  CONFLICT: 'Bentrok',
  PENDING: 'Menunggu',
  APPROVED: 'Disetujui',
  REJECTED: 'Ditolak',
  RETURNED: 'Dikembalikan',
}

export function StatusBadge({ status }) {
  return (
    <span className={'status status-' + status.toLowerCase()}>
      {labels[status] ?? status}
    </span>
  )
}

export function Field({ label, id, children, className = '' }) {
  return (
    <div className={'field ' + className}>
      <label htmlFor={id}>{label}</label>
      {children}
    </div>
  )
}

export function PreviewButton({ children, primary = false }) {
  return (
    <button
      type="button"
      className={'btn small ' + (primary ? 'primary' : '')}
      disabled
      title="Tersedia setelah integrasi API"
    >
      {children}
    </button>
  )
}

export function DataTable({ headers, children, count, noun = 'data' }) {
  return (
    <>
      <div
        className="table-wrap"
        role="region"
        aria-label="Tabel data"
        tabIndex={0}
      >
        <table>
          <thead>
            <tr>
              {headers.map((header) => (
                <th key={header} scope="col">
                  {header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {count ? (
              children
            ) : (
              <tr>
                <td colSpan={headers.length} className="empty">
                  Tidak ada data yang sesuai.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      <div className="table-footer">
        <span aria-live="polite">
          Menampilkan {count} {noun}
        </span>
        <span>Halaman 1 dari 1</span>
      </div>
    </>
  )
}
