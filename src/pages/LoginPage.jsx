import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { Brand, BrandMark } from '../components/Brand'
import { ErrorNotice, Field } from '../components/ui'
import { useAuth } from '../auth/context'
import { api } from '../api/client'

function PasswordField({ id, label, busy, register }) {
  const [visible, setVisible] = useState(false)
  return (
    <Field label={label} id={id}>
      <div className="password">
        <input
          id={id}
          name={id}
          type={visible ? 'text' : 'password'}
          autoComplete={register ? 'new-password' : 'current-password'}
          placeholder={
            id === 'confirm-password'
              ? 'Ulangi kata sandi'
              : 'Masukkan kata sandi'
          }
          required
          disabled={busy}
          aria-describedby={
            register && id === 'password' ? 'password-help' : undefined
          }
        />
        <button
          className="password-toggle"
          type="button"
          aria-controls={id}
          aria-pressed={visible}
          aria-label={
            (visible ? 'Sembunyikan ' : 'Lihat ') + label.toLowerCase()
          }
          onClick={() => setVisible(!visible)}
        >
          {visible ? 'Sembunyi' : 'Lihat'}
        </button>
      </div>
    </Field>
  )
}

export function LoginPage({ register = false }) {
  const { login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  async function handleSubmit(event) {
    event.preventDefault()
    if (busy) return
    const values = new FormData(event.currentTarget)
    const username = values.get('username').trim()
    const firstName = values.get('firstName')?.trim()
    const lastName = values.get('lastName')?.trim()
    const password = values.get('password')
    setError(null)
    if (
      !username ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(username) ||
      (register &&
        (!firstName ||
          !lastName ||
          [...firstName].length > 100 ||
          [...lastName].length > 100)) ||
      [...username].length > 100 ||
      !password.trim() ||
      new TextEncoder().encode(password).length > 72
    ) {
      setError(
        new Error(
          register
            ? 'Isi email yang valid, nama depan dan belakang (maksimal 100 karakter masing-masing), dan kata sandi (maksimal 72 byte).'
            : 'Isi email yang valid (maksimal 100 karakter) dan kata sandi (maksimal 72 byte).',
        ),
      )
      return
    }
    if (register && [...password].length < 12) {
      setError(new Error('Kata sandi harus berisi minimal 12 karakter.'))
      return
    }
    if (register && password !== values.get('confirm-password')) {
      setError(new Error('Konfirmasi kata sandi tidak cocok.'))
      event.currentTarget.elements.namedItem('confirm-password').focus()
      return
    }
    setBusy(true)
    try {
      if (register) {
        await api.request('/auth/register', {
          method: 'POST',
          body: { username, firstName, lastName, password },
          notify: false,
        })
        navigate('/login', {
          replace: true,
          state: { username, registered: true },
        })
      } else await login({ username, password })
    } catch (failure) {
      setError(
        failure.status === 401
          ? new Error(
              register
                ? 'Registrasi ditolak oleh server. Pastikan backend sudah diperbarui dan dijalankan ulang, lalu coba lagi.'
                : 'Email atau kata sandi salah.',
            )
          : failure,
      )
    } finally {
      setBusy(false)
    }
  }
  return (
    <main id="main" className="auth-layout">
      <aside className="auth-brand-panel">
        <Brand />
        <div className="auth-brand-content">
          <BrandMark className="auth-symbol" />
          <h2>Pengelolaan aset kantor.</h2>
          <p>Peminjaman dan pengembalian aset dalam satu sistem.</p>
        </div>
      </aside>
      <section className="auth-form-panel" aria-labelledby="auth-title">
        <div className="auth-form">
          <div className="mobile-auth-brand">
            <Brand />
          </div>
          <div className="auth-heading">
            <h1 id="auth-title">{register ? 'Daftar akun' : 'Masuk'}</h1>
            <p>
              {register
                ? 'Buat akun untuk mengakses sistem.'
                : 'Masukkan kredensial akun Anda.'}
            </p>
          </div>
          {!register && location.state?.registered && (
            <p className="success-notice" role="status">
              Akun berhasil dibuat. Silakan masuk.
            </p>
          )}
          <form onSubmit={handleSubmit} aria-busy={busy}>
            {register && (
              <>
                <Field label="Nama depan" id="firstName">
                  <input
                    id="firstName"
                    name="firstName"
                    autoComplete="given-name"
                    placeholder="Masukkan nama depan"
                    maxLength={100}
                    required
                    disabled={busy}
                  />
                </Field>
                <Field label="Nama belakang" id="lastName">
                  <input
                    id="lastName"
                    name="lastName"
                    autoComplete="family-name"
                    placeholder="Masukkan nama belakang"
                    maxLength={100}
                    required
                    disabled={busy}
                  />
                </Field>
              </>
            )}
            <Field label="Email" id="username">
              <input
                id="username"
                name="username"
                type="email"
                maxLength={100}
                autoComplete="username"
                placeholder="Masukkan email"
                defaultValue={!register ? (location.state?.username ?? '') : ''}
                required
                disabled={busy}
              />
            </Field>
            <PasswordField
              id="password"
              label="Kata sandi"
              busy={busy}
              register={register}
            />
            {register && (
              <>
                <p id="password-help" className="auth-help">
                  Minimal 12 karakter, maksimal 72 byte.
                </p>
                <PasswordField
                  id="confirm-password"
                  label="Konfirmasi kata sandi"
                  busy={busy}
                  register
                />
              </>
            )}
            <ErrorNotice error={error} />
            <button
              className="btn primary auth-submit"
              type="submit"
              disabled={busy}
            >
              {busy ? 'Memproses…' : register ? 'Daftar' : 'Masuk'}
            </button>
          </form>
          <div className="auth-switch">
            <span>{register ? 'Sudah punya akun?' : 'Belum punya akun?'}</span>
            <Link to={register ? '/login' : '/register'}>
              {register ? 'Masuk' : 'Daftar'}
            </Link>
          </div>
        </div>
      </section>
    </main>
  )
}
