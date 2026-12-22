export function Brand() {
  return (
    <span className="brand">
      <BrandMark />
      Peminjaman Aset
    </span>
  )
}

export function BrandMark({ className = '' }) {
  return (
    <span className={'logo ' + className} aria-hidden="true">
      <span className="brand-mark" />
    </span>
  )
}
