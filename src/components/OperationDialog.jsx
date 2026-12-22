import { useRef, useState } from 'react'
import { api } from '../api/client'
import { useRemote } from '../hooks/useRemote'
import {
  businessToday,
  dateLabel,
  timestampLabel,
  validatePeriod,
} from '../lib/dates'
import { Modal } from './Modal'
import { Button, ErrorNotice, Field, StatusBadge } from './ui'

const titles = {
  'asset-add': 'Tambah aset',
  'asset-edit': 'Ubah aset',
  'asset-delete': 'Hapus aset?',
  'category-add': 'Tambah kategori',
  'category-edit': 'Ubah kategori',
  'category-delete': 'Hapus kategori?',
  borrow: 'Ajukan peminjaman',
  approve: 'Setujui pengajuan',
  reject: 'Tolak pengajuan',
  return: 'Konfirmasi pengembalian',
  detail: 'Detail pengajuan',
}
function readText(form, name, label, limit, required = true) {
  const value = String(form.get(name) ?? '').trim()
  if (required && !value) throw new Error(label + ' wajib diisi.')
  if ([...value].length > limit)
    throw new Error(label + ' maksimal ' + limit + ' karakter.')
  return value
}
function Summary({ items }) {
  return (
    <dl className="summary">
      {items.map(([name, value]) => (
        <div key={name}>
          <dt>{name}</dt>
          <dd>{value ?? '—'}</dd>
        </div>
      ))}
    </dl>
  )
}

export function OperationDialog({
  operation,
  admin,
  categories,
  from,
  to,
  onClose,
  onSuccess,
}) {
  const { type, item } = operation
  const isAsset = type.startsWith('asset-')
  const isCategory = type.startsWith('category-')
  const isDelete = type.endsWith('-delete')
  const isDetail = type === 'detail'
  const needsDetail = ['detail', 'approve', 'reject', 'return'].includes(type)
  const [retry, setRetry] = useState(0)
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const [error, setError] = useState(null)
  const [borrowDate, setBorrowDate] = useState(from || businessToday())
  const [returnDueDate, setReturnDueDate] = useState(
    to || from || businessToday(),
  )
  const requestBase = admin ? '/admin/requisitions' : '/requisitions/me'
  const detailResult = useRemote(
    needsDetail ? requestBase + '/' + item.id : null,
    {},
    retry,
  )
  const loading = needsDetail && detailResult.loading
  const detail =
    needsDetail && !loading && !detailResult.error ? detailResult.data : null

  async function submit(event) {
    event.preventDefault()
    if (pending.current) return
    setError(null)
    const values = new FormData(event.currentTarget)
    let path,
      method = 'POST',
      body
    try {
      if (isCategory) {
        path = '/admin/categories' + (item ? '/' + item.id : '')
        method = isDelete ? 'DELETE' : item ? 'PUT' : 'POST'
        if (!isDelete)
          body = { name: readText(values, 'name', 'Nama kategori', 100) }
      } else if (isAsset) {
        path = '/admin/assets' + (item ? '/' + item.id : '')
        method = isDelete ? 'DELETE' : item ? 'PUT' : 'POST'
        if (!isDelete) {
          const categoryId = Number(values.get('categoryId'))
          if (!Number.isSafeInteger(categoryId) || categoryId <= 0)
            throw new Error('Pilih kategori aset.')
          body = {
            name: readText(values, 'name', 'Nama aset', 200),
            code: readText(values, 'code', 'Kode aset', 50),
            categoryId,
            availabilityStatus: values.get('availabilityStatus'),
          }
        }
      } else if (type === 'borrow') {
        const periodError = validatePeriod(borrowDate, returnDueDate, {
          required: true,
          future: true,
        })
        if (periodError) throw new Error(periodError)
        path = '/requisitions'
        body = {
          assetId: item.id,
          borrowDate,
          returnDueDate,
          necessityRemarks: readText(
            values,
            'necessityRemarks',
            'Keperluan',
            2000,
          ),
        }
      } else {
        path = '/admin/requisitions/' + item.id + '/' + type
        body = {
          notes: readText(
            values,
            'notes',
            'Catatan admin',
            2000,
            type !== 'return',
          ),
        }
      }
      pending.current = true
      setBusy(true)
      await api.request(path, { method, body })
      onSuccess(type)
    } catch (failure) {
      setError(failure)
    } finally {
      pending.current = false
      setBusy(false)
    }
  }
  const request = detail ?? item
  const submitLabel = isDelete
    ? isCategory
      ? 'Hapus kategori'
      : 'Hapus aset'
    : type === 'borrow'
      ? 'Ajukan'
      : type === 'approve'
        ? 'Setujui'
        : type === 'reject'
          ? 'Tolak'
          : type === 'return'
            ? 'Konfirmasi'
            : 'Simpan'
  const statusChanged =
    detail &&
    ((['approve', 'reject'].includes(type) && detail.status !== 'PENDING') ||
      (type === 'return' &&
        (detail.status !== 'APPROVED' || detail.borrowDate > businessToday())))
  return (
    <Modal title={titles[type]} busy={busy} onClose={onClose}>
      <form onSubmit={submit} aria-busy={busy}>
        <div className="dialog-body">
          {loading && <p role="status">Memuat detail pengajuan…</p>}
          {needsDetail && !loading && !detail && (
            <Button onClick={() => setRetry(retry + 1)}>Coba lagi</Button>
          )}
          <fieldset disabled={busy || loading || (needsDetail && !detail)}>
            {isCategory && !isDelete && (
              <Field label="Nama kategori" id="categoryName">
                <input
                  id="categoryName"
                  name="name"
                  defaultValue={item?.name ?? ''}
                  placeholder="Contoh: Peralatan Audio"
                  required
                />
              </Field>
            )}
            {isAsset && !isDelete && (
              <>
                <Field label="Nama aset" id="assetName">
                  <input
                    id="assetName"
                    name="name"
                    defaultValue={item?.name ?? ''}
                    placeholder="Contoh: Lenovo ThinkPad"
                    required
                  />
                </Field>
                <Field label="Kode aset" id="assetCode">
                  <input
                    id="assetCode"
                    name="code"
                    defaultValue={item?.code ?? ''}
                    placeholder="Contoh: LPT003"
                    required
                  />
                </Field>
                <Field label="Kategori" id="categoryId">
                  <select
                    id="categoryId"
                    name="categoryId"
                    defaultValue={item?.category.id ?? ''}
                    required
                  >
                    <option value="">Pilih kategori</option>
                    {categories.map((category) => (
                      <option key={category.id} value={category.id}>
                        {category.name}
                      </option>
                    ))}
                  </select>
                </Field>
                {!categories.length && (
                  <p className="muted">
                    Tambahkan kategori sebelum menyimpan aset.
                  </p>
                )}
                <Field label="Status operasional" id="availabilityStatus">
                  <select
                    id="availabilityStatus"
                    name="availabilityStatus"
                    defaultValue={item?.availabilityStatus ?? 'AVAILABLE'}
                  >
                    <option value="AVAILABLE">Tersedia</option>
                    <option value="UNAVAILABLE">Tidak tersedia</option>
                  </select>
                </Field>
              </>
            )}
            {isDelete && (
              <>
                <Summary
                  items={
                    isCategory
                      ? [
                          ['Kategori', item.name],
                          ['Jumlah aset aktif', item.activeAssetCount],
                        ]
                      : [
                          ['Aset', item.name],
                          ['Kode', item.code],
                        ]
                  }
                />
                <p className="muted">
                  {isCategory
                    ? 'Kategori dapat dihapus jika tidak digunakan oleh aset aktif. Riwayat aset dan peminjaman tetap tersimpan.'
                    : 'Aset tidak akan muncul di daftar aktif. Riwayat peminjaman tetap tersimpan.'}
                </p>
              </>
            )}
            {type === 'borrow' && (
              <>
                <Summary
                  items={[
                    ['Aset', item.name],
                    ['Kode', item.code],
                    ['Kategori', item.category.name],
                  ]}
                />
                <div className="two">
                  <Field label="Tanggal pinjam" id="borrowDateForm">
                    <input
                      id="borrowDateForm"
                      type="date"
                      value={borrowDate}
                      min={businessToday()}
                      onChange={(event) => setBorrowDate(event.target.value)}
                      required
                    />
                  </Field>
                  <Field label="Tanggal kembali" id="returnDueDateForm">
                    <input
                      id="returnDueDateForm"
                      type="date"
                      value={returnDueDate}
                      min={borrowDate || businessToday()}
                      onChange={(event) => setReturnDueDate(event.target.value)}
                      required
                    />
                  </Field>
                </div>
                <Field label="Keperluan" id="necessityRemarks">
                  <textarea
                    id="necessityRemarks"
                    name="necessityRemarks"
                    rows="3"
                    placeholder="Tulis keperluan peminjaman"
                    required
                  />
                </Field>
                <p className="muted">
                  Ketersediaan diperiksa pada rentang tanggal yang dipilih.
                </p>
              </>
            )}
            {needsDetail && detail && (
              <>
                <Summary
                  items={[
                    ['Aset', request.asset.name],
                    ['Kode', request.asset.code],
                    ['Pemohon', request.requestedBy.username],
                    [
                      'Periode',
                      dateLabel(request.borrowDate) +
                        ' – ' +
                        dateLabel(request.returnDueDate),
                    ],
                    [
                      'Status',
                      <StatusBadge key="status" status={request.status} />,
                    ],
                    ['Keperluan', request.necessityRemarks],
                    ['Diajukan', timestampLabel(request.requestedAt)],
                    ...(request.returnedAt
                      ? [['Dikembalikan', timestampLabel(request.returnedAt)]]
                      : []),
                  ]}
                />
                {request.overdue && (
                  <p className="error-notice">
                    Peminjaman melewati tanggal kembali.
                  </p>
                )}
                {isDetail ? (
                  <section aria-labelledby="history-title">
                    <h3 id="history-title">Riwayat status</h3>
                    <ol className="history">
                      {request.statusHistory.map((entry) => (
                        <li key={entry.id}>
                          <StatusBadge status={entry.status} />
                          <p>
                            {entry.changedBy.username} ·{' '}
                            {timestampLabel(entry.changedAt)}
                          </p>
                          {entry.notes && (
                            <p className="history-notes">{entry.notes}</p>
                          )}
                        </li>
                      ))}
                    </ol>
                  </section>
                ) : (
                  <>
                    {type === 'return' && (
                      <p className="muted">
                        Konfirmasi bahwa aset telah dikembalikan. Tanggal
                        pengembalian dicatat oleh server.
                      </p>
                    )}
                    <Field
                      label={
                        type === 'return'
                          ? 'Catatan admin (opsional)'
                          : 'Catatan admin'
                      }
                      id="notes"
                    >
                      <textarea
                        id="notes"
                        name="notes"
                        rows="3"
                        required={type !== 'return'}
                        placeholder="Tulis catatan admin"
                      />
                    </Field>
                  </>
                )}
              </>
            )}
          </fieldset>
          {statusChanged && (
            <p role="alert" className="error-notice">
              Aksi tidak tersedia untuk status atau tanggal pengajuan saat ini.
              Tutup dialog dan muat ulang daftar.
            </p>
          )}
          <ErrorNotice error={error || detailResult.error} />
        </div>
        <footer>
          <Button disabled={busy} onClick={onClose}>
            {isDetail ? 'Tutup' : 'Batal'}
          </Button>
          {!isDetail && (
            <Button
              type="submit"
              primary
              disabled={
                busy ||
                loading ||
                (needsDetail && !detail) ||
                Boolean(statusChanged) ||
                (isAsset && !isDelete && !categories.length)
              }
            >
              {busy ? 'Menyimpan…' : submitLabel}
            </Button>
          )}
        </footer>
      </form>
    </Modal>
  )
}
