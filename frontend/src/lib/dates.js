export function businessToday(now = new Date()) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Jakarta',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(now)
  const get = (type) => parts.find((part) => part.type === type).value
  return get('year') + '-' + get('month') + '-' + get('day')
}
export function dateLabel(date) {
  if (!date) return '—'
  return new Intl.DateTimeFormat('id-ID', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    timeZone: 'Asia/Jakarta',
  }).format(new Date(date.length === 10 ? date + 'T00:00:00+07:00' : date))
}
export function timestampLabel(date) {
  if (!date) return '—'
  return new Intl.DateTimeFormat('id-ID', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'Asia/Jakarta',
  }).format(new Date(date))
}
export function validatePeriod(
  from,
  to,
  { required = false, future = false } = {},
) {
  if (!from && !to && !required) return ''
  if (!from || !to) return 'Isi tanggal pinjam dan tanggal kembali.'
  if (to < from) return 'Tanggal kembali tidak boleh sebelum tanggal pinjam.'
  if (future && from < businessToday())
    return 'Tanggal pinjam tidak boleh sebelum hari ini.'
  return ''
}
