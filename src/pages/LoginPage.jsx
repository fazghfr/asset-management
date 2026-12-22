import { useState } from 'react'
import { Brand } from '../components/Brand'
import { Field } from '../components/ui'

export function LoginPage() {
  const [showPassword, setShowPassword] = useState(false)
  const [notice, setNotice] = useState('')
  function handleSubmit(event) {
    event.preventDefault()
    setNotice(
      'Login belum terhubung API. Gunakan navigasi preview untuk melihat halaman Admin atau User.',
    )
  }
  return (
    <main id="main" className="login">
      <section className="loginbox" aria-labelledby="login-title">
        <Brand />
        <h1 id="login-title">Masuk</h1>
        <p className="muted">Masukkan username dan kata sandi Anda.</p>
        <form onSubmit={handleSubmit}>
          <Field label="Username" id="username">
            <input
              id="username"
              name="username"
              autoComplete="username"
              placeholder="Masukkan username"
              maxLength={100}
              required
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
          {notice && (
            <p className="notice-message" role="status">
              {notice}
            </p>
          )}
          <button className="btn primary" type="submit">
            Masuk
          </button>
        </form>
        <p className="notice">Gunakan akun yang diberikan oleh admin.</p>
      </section>
    </main>
  )
}
