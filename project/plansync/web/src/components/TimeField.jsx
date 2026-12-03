import { useState } from 'react'

const normalize = (raw) => {
  const digits = raw.replace(/\D/g, '').slice(0, 4)
  if (digits.length < 3) return ''
  const hours = digits.length === 3 ? digits.slice(0, 1) : digits.slice(0, 2)
  const minutes = digits.slice(-2)
  const h = Number(hours)
  const m = Number(minutes)
  if (h > 23 || m > 59) return ''
  return `${String(h).padStart(2, '0')}:${minutes}`
}

/**
 * Uhrzeit im 24-Stunden-Format als Textfeld. Browser-Zeitfelder zeigen je nach
 * System „08:00 AM“; hier gilt immer „08:00“, und „800“ oder „8:00“ werden
 * beim Verlassen des Felds vervollständigt.
 */
export default function TimeField({ disabled, invalid, label, onChange, placeholder = '08:00', value }) {
  // Während des Tippens gilt der lokale Text; sobald der Wert von außen
  // wechselt (Schichtwahl, Bearbeiten), zeigt das Feld wieder den Wert.
  const [draft, setDraft] = useState({ text: value, base: value })
  const text = draft.base === value ? draft.text : value
  const commit = () => {
    const next = normalize(text)
    setDraft({ text: next || text, base: next || text })
    onChange(next || text)
  }
  return (
    <label className="field">
      <span>{label}</span>
      <input
        aria-invalid={invalid}
        autoComplete="off"
        className="time-field"
        disabled={disabled}
        inputMode="numeric"
        maxLength={5}
        onBlur={commit}
        onChange={(event) => setDraft({ text: event.target.value, base: value })}
        onKeyDown={(event) => { if (event.key === 'Enter') commit() }}
        pattern="[0-9]{1,2}:[0-9]{2}"
        placeholder={placeholder}
        type="text"
        value={text}
      />
    </label>
  )
}
