import { NavLink, Outlet } from 'react-router'

export function PreviewLayout() {
  return (
    <>
      <a className="skip-link" href="#main">
        Lewati ke konten
      </a>
      <header className="preview">
        <nav aria-label="Pratinjau wireframe">
          <strong>Wireframe preview</strong>
          <NavLink to="/login">Login</NavLink>
          <NavLink to="/admin">Admin</NavLink>
          <NavLink to="/user">User</NavLink>
        </nav>
        <small>Data contoh · Tidak terhubung API</small>
      </header>
      <Outlet />
    </>
  )
}
