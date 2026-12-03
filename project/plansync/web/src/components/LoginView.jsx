import { useState } from 'react'
import { ArrowRight, Building2, CalendarDays, LockKeyhole, Mail, RefreshCw, UserRound, UsersRound } from 'lucide-react'
import { COMPANIES, DEFAULT_COMPANY, OTHER_COMPANY, isValidCustomCompany } from '../company-utils.js'
import { register, resetPassword, signIn } from '../data/accountRepository.js'
import { authErrorMessage } from '../error-utils.js'
import { Notice } from './NoticeBar.jsx'
import Brand from './Brand.jsx'

const MIN_PASSWORD_LENGTH = 12

const TEXT = {
  login: { eyebrow: 'Willkommen zurück', title: 'Anmelden', intro: 'Nutze die Zugangsdaten deines PlanSync-Kontos – dieselben wie in der App.', submit: 'Anmelden' },
  register: { eyebrow: 'Neues Konto', title: 'Konto erstellen', intro: 'Ein Konto verbindet die Web-App mit PlanSync auf deinen Geräten.', submit: 'Konto erstellen' },
  reset: { eyebrow: 'Kontozugang', title: 'Passwort zurücksetzen', intro: 'Wir senden dir einen Link zum Zurücksetzen an deine E-Mail-Adresse.', submit: 'Link senden' },
}

function IconField({ icon: Icon, label, children }) {
  return (
    <label className="field">
      <span>{label}</span>
      <span className="icon-field"><Icon aria-hidden="true" size={18} />{children}</span>
    </label>
  )
}

export default function LoginView() {
  const [mode, setMode] = useState('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [name, setName] = useState('')
  const [company, setCompany] = useState(DEFAULT_COMPANY)
  const [customCompany, setCustomCompany] = useState('')
  const [feedback, setFeedback] = useState({ text: '', tone: 'info' })
  const [loading, setLoading] = useState(false)
  const text = TEXT[mode]

  const switchMode = (next) => {
    setMode(next)
    setFeedback({ text: '', tone: 'info' })
  }

  function validationError() {
    if (!email.trim()) return 'Bitte gib deine E-Mail-Adresse ein.'
    if (mode !== 'reset' && !password) return 'Bitte gib dein Passwort ein.'
    if (mode !== 'register') return ''
    if (!name.trim()) return 'Bitte gib deinen Namen ein.'
    if (password.length < MIN_PASSWORD_LENGTH) return `Bitte wähle ein Passwort mit mindestens ${MIN_PASSWORD_LENGTH} Zeichen.`
    if (company === OTHER_COMPANY && !isValidCustomCompany(customCompany)) return 'Bitte gib einen eigenen Firmennamen ein.'
    return ''
  }

  async function submit(event) {
    event.preventDefault()
    const problem = validationError()
    if (problem) {
      setFeedback({ text: problem, tone: 'error' })
      return
    }
    setFeedback({ text: '', tone: 'info' })
    setLoading(true)
    try {
      if (mode === 'login') await signIn(email.trim(), password)
      else if (mode === 'register') await register({ email: email.trim(), password, name: name.trim(), company: company === OTHER_COMPANY ? customCompany.trim() : company })
      else {
        await resetPassword(email.trim())
        setFeedback({ text: 'Falls ein Konto existiert, ist die E-Mail zum Zurücksetzen unterwegs.', tone: 'success' })
      }
    } catch (error) {
      setFeedback({ text: authErrorMessage(error), tone: 'error' })
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="login-shell">
      <section className="login-layout">
        <aside aria-label="PlanSync im Überblick" className="login-intro">
          <Brand showTagline />
          <div className="login-claim">
            <small>Dienstplan für zwei</small>
            <h1>Gemeinsam planen.<br />Jederzeit im Blick.</h1>
            <p>Schichten, Arbeitszeiten und Abwesenheiten übersichtlich an einem Ort – im Web und in der App.</p>
          </div>
          <ul className="login-benefits">
            <li><CalendarDays aria-hidden="true" /><span><strong>Monatsplan im Fokus</strong><small>Alle Schichten schnell erfassen und überblicken.</small></span></li>
            <li><UsersRound aria-hidden="true" /><span><strong>Für zwei Personen</strong><small>Beide Dienstpläne klar voneinander unterschieden.</small></span></li>
            <li><RefreshCw aria-hidden="true" /><span><strong>Synchron verbunden</strong><small>Änderungen stehen auf allen Geräten bereit.</small></span></li>
          </ul>
        </aside>

        <form className="login-panel" noValidate onSubmit={submit}>
          <header>
            <small className="eyebrow">{text.eyebrow}</small>
            <h2>{text.title}</h2>
            <p>{text.intro}</p>
          </header>

          {mode !== 'reset' && (
            <div className="segmented" role="group" aria-label="Zugangsart">
              <button aria-pressed={mode === 'login'} onClick={() => switchMode('login')} type="button">Anmelden</button>
              <button aria-pressed={mode === 'register'} onClick={() => switchMode('register')} type="button">Registrieren</button>
            </div>
          )}

          {mode === 'register' && (
            <>
              <IconField icon={UserRound} label="Name">
                <input autoComplete="name" onChange={(event) => setName(event.target.value)} placeholder="Vor- und Nachname" type="text" value={name} />
              </IconField>
              <IconField icon={Building2} label="Arbeitgeber">
                <select onChange={(event) => setCompany(event.target.value)} value={company}>
                  {COMPANIES.map((item) => <option key={item}>{item}</option>)}
                </select>
              </IconField>
              {company === OTHER_COMPANY && (
                <label className="field"><span>Firmenname</span><input maxLength="60" onChange={(event) => setCustomCompany(event.target.value)} required value={customCompany} /></label>
              )}
            </>
          )}
          <IconField icon={Mail} label="E-Mail-Adresse">
            <input autoComplete="email" onChange={(event) => setEmail(event.target.value)} placeholder="name@beispiel.de" type="email" value={email} />
          </IconField>
          {mode !== 'reset' && (
            <IconField icon={LockKeyhole} label="Passwort">
              <input
                autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
                minLength={mode === 'register' ? MIN_PASSWORD_LENGTH : undefined}
                onChange={(event) => setPassword(event.target.value)}
                placeholder={mode === 'register' ? `Mindestens ${MIN_PASSWORD_LENGTH} Zeichen` : 'Dein Passwort'}
                type="password"
                value={password}
              />
            </IconField>
          )}

          {mode === 'login' && <button className="link-button" onClick={() => switchMode('reset')} type="button">Passwort vergessen?</button>}
          {feedback.text && <Notice text={feedback.text} tone={feedback.tone} />}
          <button className="button button-primary button-large" disabled={loading} type="submit">
            {loading ? 'Bitte warten …' : text.submit}
            {!loading && <ArrowRight aria-hidden="true" size={18} />}
          </button>
          {mode === 'reset' && <button className="link-button" onClick={() => switchMode('login')} type="button">Zurück zur Anmeldung</button>}

          <footer className="login-footer">
            <a href="/impressum">Impressum</a>
            <a href="/datenschutz">Datenschutz</a>
          </footer>
        </form>
      </section>
    </main>
  )
}
