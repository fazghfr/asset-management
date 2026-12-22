const messages = {
  DUPLICATE_USERNAME: 'Email sudah terdaftar. Gunakan email lain.',
  UNAUTHENTICATED:
    'Sesi berakhir atau akun tidak valid. Silakan masuk kembali.',
  FORBIDDEN:
    'Akses ditolak atau token keamanan berakhir. Muat ulang data, lalu coba kembali.',
  DUPLICATE_CATEGORY_NAME: 'Nama kategori sudah digunakan. Gunakan nama lain.',
  DUPLICATE_ASSET_CODE:
    'Kode aset sudah digunakan, termasuk oleh aset yang dihapus.',
  CATEGORY_IN_USE:
    'Kategori masih digunakan oleh aset aktif. Hapus aset atau pindahkan ke kategori lain terlebih dahulu.',
  ASSET_DATE_CONFLICT:
    'Aset sudah dipesan pada periode tersebut. Pilih tanggal lain.',
  ASSET_OVERDUE: 'Aset belum dikembalikan dari peminjaman sebelumnya.',
  ASSET_NOT_RETURNED: 'Aset masih dipinjam dan belum dikembalikan.',
  ASSET_UNAVAILABLE: 'Aset tidak tersedia untuk dipinjam.',
  ASSET_HAS_ACTIVE_REQUISITIONS:
    'Aset memiliki pengajuan aktif. Selesaikan pengajuan sebelum menghapus atau menonaktifkan aset.',
  INVALID_STATUS_TRANSITION:
    'Status pengajuan sudah berubah atau aksi belum dapat dilakukan. Muat ulang data.',
  CONCURRENT_MODIFICATION:
    'Data sedang diproses oleh pengguna lain. Muat ulang data lalu coba kembali.',
  DATA_CONFLICT: 'Data bertentangan dengan perubahan lain. Muat ulang data.',
  NOT_FOUND:
    'Data tidak ditemukan atau tidak dapat diakses. Muat ulang daftar.',
}
export const errorMessage = (error) =>
  messages[error?.errorCode] ??
  error?.message ??
  'Terjadi kesalahan. Coba lagi.'
