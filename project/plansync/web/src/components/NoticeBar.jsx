import { AlertTriangle, CheckCircle2, Info } from 'lucide-react'

const ICONS = { error: AlertTriangle, success: CheckCircle2, info: Info }

function Notice({ text, tone }) {
  const Icon = ICONS[tone] || Info
  return (
    <div className={`notice notice-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon aria-hidden="true" size={18} />
      <span>{text}</span>
    </div>
  )
}

/** Verbindungsfehler und Rückmeldungen auf Aktionen, getrennt dargestellt. */
export default function NoticeBar({ error, notice }) {
  if (!error && !notice?.text) return null
  return (
    <div className="notice-bar">
      {error && <Notice text={error} tone="error" />}
      {notice?.text && <Notice text={notice.text} tone={notice.tone} />}
    </div>
  )
}

export { Notice }
