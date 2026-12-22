import { Icon } from './Icon'
import { errorMessage } from '../api/errors'

import { statusLabels } from '../lib/status'

export function StatusBadge({ status }) {
  return (
    <span
      data-status={statusLabels[status] ?? status}
      className={'status status-' + String(status).toLowerCase()}
    >
      <Icon
        name={
          {
            AVAILABLE: 'check',
            PENDING: 'clock',
            APPROVED: 'check',
            REJECTED: 'cross',
            RETURNED: 'check',
            UNAVAILABLE: 'unavailable',
            OVERDUE: 'clock',
            CONFLICT: 'cross',
            RESERVED: 'calendar',
          }[status] || 'assets'
        }
      />
      {statusLabels[status] ?? status}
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
export function Button({
  children,
  primary = false,
  className = '',
  ...props
}) {
  return (
    <button
      type="button"
      className={'btn ' + (primary ? 'primary ' : '') + className}
      {...props}
    >
      {children}
    </button>
  )
}
export function TableAction({ kind, itemName, ...props }) {
  const label = kind === 'edit' ? 'Ubah' : 'Hapus'
  return (
    <Button
      className={'table-action table-action-' + kind}
      aria-label={label}
      title={label + ' ' + itemName}
      {...props}
    >
      <Icon name={kind} />
    </Button>
  )
}

export function ErrorNotice({ error }) {
  if (!error) return null
  return (
    <div className="error-notice" role="alert">
      <p>{errorMessage(error)}</p>
      {Object.entries(error.fieldErrors ?? {}).length > 0 && (
        <ul>
          {Object.entries(error.fieldErrors).map(([field, message]) => (
            <li key={field}>
              {field}: {message}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
export function DataTable({
  headers,
  children,
  count,
  loading,
  pagination,
  onPage,
  totalCount,
  emptyMessage = 'Tidak ada data yang sesuai.',
  emptyState,
  compactPagination = false,
}) {
  if (!loading && !count && emptyState) return emptyState
  return (
    <>
      <div
        className="table-wrap"
        role="region"
        aria-label="Tabel data"
        tabIndex={0}
        aria-busy={loading}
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
            {loading ? (
              <tr>
                <td colSpan={headers.length} className="empty" role="status">
                  Memuat data…
                </td>
              </tr>
            ) : count ? (
              children
            ) : (
              <tr>
                <td colSpan={headers.length} className="empty">
                  {emptyMessage}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      <div className="table-footer">
        <span aria-live="polite">
          {loading
            ? 'Memuat…'
            : 'Menampilkan ' +
              count +
              ' dari ' +
              (pagination?.totalElements ?? totalCount ?? count) +
              ' data'}
        </span>
        {pagination && (!compactPagination || pagination.totalPages > 1) && (
          <div className="pagination">
            <Button
              className="small"
              disabled={loading || pagination.page <= 0}
              onClick={() => onPage(pagination.page - 1)}
            >
              Sebelumnya
            </Button>
            <span>
              Halaman {pagination.totalPages ? pagination.page + 1 : 1} dari{' '}
              {Math.max(1, pagination.totalPages)}
            </span>
            <Button
              className="small"
              disabled={loading || pagination.page + 1 >= pagination.totalPages}
              onClick={() => onPage(pagination.page + 1)}
            >
              Berikutnya
            </Button>
          </div>
        )}
      </div>
    </>
  )
}
