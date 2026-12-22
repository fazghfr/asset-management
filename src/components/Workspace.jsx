import { useState } from 'react'
import { Brand } from './Brand'
import { Icon } from './Icon'
import { Button, ErrorNotice } from './ui'

export function Workspace({
  account,
  tab,
  tabs,
  onTab,
  pending,
  loggingOut,
  onLogout,
  logoutError,
  children,
}) {
  const [menuOpen, setMenuOpen] = useState(false)
  function changeTab(value) {
    onTab(value)
    setMenuOpen(false)
  }
  function glassHover(event) {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const box = event.currentTarget.getBoundingClientRect()
    event.currentTarget.style.setProperty(
      '--glass-x',
      event.clientX - box.left + 'px',
    )
    event.currentTarget.style.setProperty(
      '--glass-y',
      event.clientY - box.top + 'px',
    )
  }
  const admin = account.role === 'ADMIN'
  return (
    <div className={'shell ' + (menuOpen ? 'menu-open' : '')}>
      <header className="mobile-bar">
        <Brand />
        <Button
          aria-label="Menu navigasi"
          aria-expanded={menuOpen}
          aria-controls="sidebar"
          onClick={() => setMenuOpen(!menuOpen)}
        >
          <Icon name="menu" />
        </Button>
      </header>
      <aside className="sidebar" id="sidebar">
        <Brand />
        <nav className="side-nav" aria-label="Navigasi utama">
          {tabs.map(([value, label]) => (
            <div key={value}>
              {admin && value === 'assets' && (
                <div className="nav-group-label">Pengelolaan</div>
              )}
              <button
                className={'navitem ' + (tab === value ? 'active' : '')}
                aria-current={tab === value ? 'page' : undefined}
                onClick={() => changeTab(value)}
                onPointerMove={glassHover}
              >
                <Icon
                  name={value === 'requests' && !admin ? 'history' : value}
                />
                <span>{label}</span>
                {admin && value === 'requests' && pending > 0 && (
                  <span className="nav-count">{pending}</span>
                )}
              </button>
            </div>
          ))}
        </nav>
        <div className="profile">
          <div className="account">
            <span className="avatar" aria-hidden="true">
              {account.username.slice(0, 1).toUpperCase()}
            </span>
            <div className="identity">
              <strong title={account.username}>{account.username}</strong>
              <small>{admin ? 'Administrator' : 'Karyawan'}</small>
            </div>
          </div>
          <button
            className="signout"
            disabled={loggingOut}
            onClick={onLogout}
            onPointerMove={glassHover}
          >
            <Icon name="logout" />
            {loggingOut ? 'Keluar…' : 'Keluar'}
          </button>
        </div>
      </aside>
      <section className="workspace" aria-label="Konten">
        <main id="main" className="content">
          <ErrorNotice error={logoutError} />
          {children}
        </main>
      </section>
    </div>
  )
}
