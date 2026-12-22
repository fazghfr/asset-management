import { Icon } from './Icon'
import { Button, DataTable, ErrorNotice, StatusBadge } from './ui'
import { dateLabel } from '../lib/dates'

export function AdminOverview({ result, onRequests, open, refresh }) {
  const overdue = result.active.filter((item) => item.overdue).length
  const metrics = [
    ['Menunggu persetujuan', result.pendingCount, 'Perlu ditinjau', 'clock'],
    ['Sedang dipinjam', result.active.length, 'Belum dikembalikan', 'assets'],
    ['Terlambat kembali', overdue, 'Lewat jatuh tempo', 'calendar'],
  ]
  return (
    <>
      <div className="page-heading">
        <div className="intro">
          <h1>Dashboard</h1>
          <p className="muted">Pantau pengajuan dan peminjaman aset kantor.</p>
        </div>
        <Button onClick={refresh} disabled={result.loading}>
          Muat ulang
        </Button>
      </div>
      {result.error ? (
        <div className="overview-error">
          <ErrorNotice error={result.error} />
        </div>
      ) : (
        <>
          <div className="metrics" aria-busy={result.loading}>
            {metrics.map(([label, count, description, icon], index) => {
              const content = (
                <>
                  <span className="metric-label">
                    <Icon name={icon} />
                    {label}
                  </span>
                  <strong>{result.loading ? '—' : count}</strong>
                  <small>{description}</small>
                </>
              )
              return index === 0 ? (
                <button
                  className="metric"
                  key={label}
                  onClick={() => onRequests('PENDING')}
                >
                  {content}
                </button>
              ) : (
                <div
                  key={label}
                  className={
                    'metric ' + (index === 2 && overdue ? 'overdue' : '')
                  }
                >
                  {content}
                </div>
              )
            })}
          </div>
          <div className="dashboard-panels">
            {[true, false].map((pending) => {
              const rows = pending ? result.pending : result.active.slice(0, 5)
              return (
                <section
                  className="panel"
                  key={String(pending)}
                  aria-labelledby={pending ? 'pending-title' : 'returns-title'}
                >
                  <div className="panelhead">
                    <div>
                      <h2 id={pending ? 'pending-title' : 'returns-title'}>
                        {pending
                          ? 'Menunggu persetujuan'
                          : 'Jadwal pengembalian'}
                      </h2>
                      <p className="muted">
                        {pending
                          ? 'Tinjau pengajuan peminjaman yang baru masuk.'
                          : 'Aset yang sedang dipinjam, diurutkan menurut jatuh tempo.'}
                      </p>
                    </div>
                    <button
                      className="link-btn"
                      onClick={() =>
                        onRequests(pending ? 'PENDING' : 'APPROVED')
                      }
                    >
                      {pending ? 'Lihat semua' : 'Lihat peminjaman'}
                      <Icon name="arrow" />
                    </button>
                  </div>
                  <DataTable
                    headers={[
                      'Aset',
                      'Pemohon',
                      pending ? 'Periode pinjam' : 'Jatuh tempo',
                      'Aksi',
                    ]}
                    count={rows.length}
                    loading={result.loading}
                    totalCount={
                      pending ? result.pendingCount : result.active.length
                    }
                    emptyMessage={
                      pending
                        ? 'Tidak ada pengajuan yang menunggu persetujuan.'
                        : 'Tidak ada aset yang sedang dipinjam.'
                    }
                  >
                    {rows.map((item) => (
                      <tr key={item.id}>
                        <td>
                          <strong>{item.asset.name}</strong>
                          <span className="request-code">
                            {item.asset.code}
                          </span>
                        </td>
                        <td>{item.requestedBy.username}</td>
                        <td>
                          {pending
                            ? dateLabel(item.borrowDate) +
                              ' – ' +
                              dateLabel(item.returnDueDate)
                            : dateLabel(item.returnDueDate)}
                          {!pending && item.overdue && (
                            <>
                              {' '}
                              <StatusBadge status="OVERDUE" />
                            </>
                          )}
                        </td>
                        <td className="actions-cell">
                          <div className="actions">
                            {pending ? (
                              <>
                                <Button
                                  primary
                                  className="small"
                                  onClick={() => open('approve', item)}
                                >
                                  Setujui
                                </Button>
                                <Button
                                  className="small"
                                  onClick={() => open('reject', item)}
                                >
                                  Tolak
                                </Button>
                              </>
                            ) : (
                              <Button
                                className="small"
                                onClick={() => open('return', item)}
                              >
                                Kembalikan
                              </Button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </DataTable>
                </section>
              )
            })}
          </div>
        </>
      )}
    </>
  )
}
