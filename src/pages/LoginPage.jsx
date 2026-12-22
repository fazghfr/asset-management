import { useState } from 'react'
import { Brand } from '../components/Brand'
import { ErrorNotice, Field } from '../components/ui'
import { useAuth } from '../auth/context'

export function LoginPage() {
  const { login } = useAuth()
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  async function handleSubmit(event) {
    event.preventDefault()
    if (busy) return
    const values = new FormData(event.currentTarget)
    const username = values.get('username').trim()
    const password = values.get('password')
    setError(null)
    if (
      !username ||
      [...username].length > 100 ||
      !password.trim() ||
      new TextEncoder().encode(password).length > 72
    ) {
      setError(
        new Error(
          'Isi username (maksimal 100 karakter) dan kata sandi (maksimal 72 byte).',
        ),
      )
      return
    }
    setBusy(true)
    try {
      await login({ username, password })
    } catch (failure) {
      setError(
        failure.status === 401
          ? new Error('Username atau kata sandi salah.')
          : failure,
      )
    } finally {
      setBusy(false)
    }
  }
  return (
    <main id="main" className="login">
      <section className="loginbox" aria-labelledby="login-title">
        <Brand />
        <h1 id="login-title">Masuk</h1>
        <p className="muted">Masukkan username dan kata sandi Anda.</p>
        <form onSubmit={handleSubmit} aria-busy={busy}>
          <Field label="Username" id="username">
            <input
              id="username"
              name="username"
              autoComplete="username"
              placeholder="Masukkan username"
              required
              disabled={busy}
            />
          </Field>
          <Field label="Kata sandi" id="password">
            <div className="password">
              <input
                id="password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                placeholder="Masukkan kata sandi"
                required
                disabled={busy}
              />
              <button
                className="btn"
                type="button"
                aria-controls="password"
                aria-pressed={showPassword}
                onClick={() => setShowPassword(!showPassword)}
              >
                {showPassword ? 'Sembunyi' : 'Lihat'}
              </button>
            </div>
          </Field>
          <ErrorNotice error={error} />
          <button className="btn primary" type="submit" disabled={busy}>
            {busy ? 'Memproses…' : 'Masuk'}
          </button>
        </form>
        <p className="notice">Gunakan akun yang diberikan oleh admin.</p>
      </section>
    </main>
  )
}
