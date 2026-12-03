import { useState } from 'react'
import { CalendarDays, CalendarRange, Clock3, Eraser, FileDown, NotebookPen, Save } from 'lucide-react'
import { companyRules, isFlexibleCompany } from '../company-utils.js'
import { SHIFT_OPTION_GROUPS } from '../shift-config.js'
import { isValidTimeValue } from '../schedule-utils.js'
import { dateFromKey } from '../date-utils.js'
import { Notice } from './NoticeBar.jsx'
import TimeField from './TimeField.jsx'

function optionGroups(company, shiftOptions) {
  const flexible = isFlexibleCompany(company)
  const base = flexible
    ? [{ kind: 'work', label: 'Arbeitszeit', ids: ['CUSTOM_TEXT'] }, { ...SHIFT_OPTION_GROUPS[1], ids: SHIFT_OPTION_GROUPS[1].ids.filter((id) => id !== 'CUSTOM_TEXT') }]
    : SHIFT_OPTION_GROUPS
  // Zuletzt verwendete eigene Schichten zuerst – sie werden am häufigsten gebraucht.
  const recent = { kind: 'work', label: 'Zuletzt verwendet', ids: shiftOptions.filter((option) => option.id.startsWith('TEMPLATE_')).map((option) => option.id) }
  return [recent, ...base]
    .map((group) => ({ ...group, options: group.ids.map((id) => shiftOptions.find((option) => option.id === id)).filter(Boolean) }))
    .filter((group) => group.options.length > 0)
}

function Section({ title, children, aside }) {
  return (
    <section className="editor-section">
      <header className="editor-section-head"><h3>{title}</h3>{aside}</header>
      {children}
    </section>
  )
}

const displayDate = (key) => (key ? dateFromKey(key).toLocaleDateString('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric' }) : 'Datum wählen')

function DateField({ label, min, onChange, value }) {
  return (
    <label className="field">
      <span>{label}</span>
      <span className="date-field">
        <input min={min} onChange={(event) => onChange(event.target.value)} required type="date" value={value} />
        <span aria-hidden="true" className="date-display">{displayDate(value)}</span>
      </span>
    </label>
  )
}

/** Tagesauswahl: Einzeltage im Dienstplan oder ein Zeitraum von–bis. */
function DaySelection({ editor, editing, onPickMoreDays }) {
  const { range, applyRange, selectedDates, selectedDateRange } = editor
  const [mode, setMode] = useState(range.from ? 'range' : 'single')
  const count = selectedDates.size
  if (editing) {
    return <p className="selection-line"><CalendarDays aria-hidden="true" size={18} /><span>Bestehende Schicht am {selectedDateRange}</span></p>
  }
  return (
    <>
      <div className="segmented segmented-small" role="group" aria-label="Art der Tagesauswahl">
        <button aria-pressed={mode === 'single'} onClick={() => setMode('single')} type="button">Einzelne Tage</button>
        <button aria-pressed={mode === 'range'} onClick={() => setMode('range')} type="button">Zeitraum</button>
      </div>
      {mode === 'range' ? (
        <div className="range-fields">
          <DateField label="Von" onChange={(from) => applyRange({ from, to: range.to && range.to >= from ? range.to : from })} value={range.from} />
          <DateField label="Bis" min={range.from || undefined} onChange={(to) => applyRange({ to })} value={range.to} />
          <label className="check-row"><input checked={range.skipWeekends} onChange={(event) => applyRange({ skipWeekends: event.target.checked })} type="checkbox" />Wochenende überspringen</label>
        </div>
      ) : (
        <p className="selection-line">
          <CalendarDays aria-hidden="true" size={18} />
          <span>{count === 0 ? 'Tippe im Dienstplan auf die gewünschten Tage.' : `${count} ${count === 1 ? 'Tag' : 'Tage'}: ${selectedDateRange}`}</span>
          <button className="button button-ghost pick-days" onClick={onPickMoreDays} type="button">{count === 0 ? 'Tage wählen' : 'Weitere Tage'}</button>
        </p>
      )}
      {mode === 'range' && count > 0 && <p className="hint"><CalendarRange aria-hidden="true" size={16} />{count} {count === 1 ? 'Tag' : 'Tage'}: {selectedDateRange}</p>}
    </>
  )
}

/** Fasst zusammen, was beim Speichern geschrieben wird. */
function Summary({ company, editor }) {
  const { form, selectedDates, selectedDateRange } = editor
  const option = form.selectedShiftOption
  if (!option || selectedDates.size === 0) return null
  const count = selectedDates.size
  const label = form.selectedType === 'CUSTOM' || isFlexibleCompany(company) ? form.customLabel.trim() || option.label : option.label
  const parts = [
    `${count} ${count === 1 ? 'Tag' : 'Tage'} (${selectedDateRange})`,
    form.absence ? `${label}, ganztägig` : `${label} ${form.startTime}–${form.endTime}`,
    form.showBreak ? `Pause ${form.breakMinutes} Min.` : '',
    form.homeOffice ? 'Homeoffice' : '',
    form.note.trim() ? 'mit Notiz' : '',
  ].filter(Boolean)
  return <p className="editor-summary" role="status">{parts.join(' · ')}</p>
}

/** Formular des Editors; Zustand und Aktionen kommen aus useShiftEditor. */
export default function ScheduleEditor({ company, editor, notice, onCancel, onExport, onPickMoreDays, shiftOptions }) {
  const { form, setForm, busy, editingShift, selectedDates, ownSelectedCount } = editor
  const editing = Boolean(editingShift)
  const count = selectedDates.size
  const rules = companyRules(company)
  const timesInvalid = (value) => Boolean(form.selectedShiftOption) && !form.absence && !isValidTimeValue(value)
  const canSave = !busy && count > 0 && form.selectedShiftOption && form.selectedTimesValid
  const canDelete = !busy && (editing || ownSelectedCount > 0)

  return (
    <div className="editor">
      <div className="editor-body">
        <Section title="Schicht">
          {optionGroups(company, shiftOptions).map((group) => (
            <div className="option-group" key={group.label}>
              <span className="option-group-label">{group.label}</span>
              <div className="option-grid">
                {group.options.map((option) => (
                  <button aria-pressed={form.selectedOption === option.id} className="chip" key={option.id} onClick={() => setForm.option(option.id)} type="button">
                    <span className="chip-label">{option.label}</span>
                    {group.kind === 'work' && <small className="chip-time">{option.start}–{option.end}</small>}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </Section>

        <Section title={editing ? 'Tag' : 'Tage'}>
          <DaySelection editing={editing} editor={editor} onPickMoreDays={onPickMoreDays} />
        </Section>

        {form.selectedShiftOption && !form.absence && (
          <Section title="Zeiten">
            <div className="field-row">
              <TimeField invalid={timesInvalid(form.startTime)} label="Start" onChange={setForm.startTime} value={form.startTime} />
              <TimeField invalid={timesInvalid(form.endTime)} label="Ende" onChange={setForm.endTime} placeholder="16:00" value={form.endTime} />
            </div>
            {form.startTime && form.endTime && isValidTimeValue(form.startTime) && isValidTimeValue(form.endTime) && form.endTime <= form.startTime && form.startTime !== form.endTime && (
              <p className="hint"><Clock3 aria-hidden="true" size={16} />Endet am Folgetag.</p>
            )}
            {form.showBreak && (
              <div className="break-field">
                <label className="field">
                  <span>Pause in Minuten</span>
                  <input inputMode="numeric" min="0" onChange={(event) => setForm.breakMinutes(event.target.value)} step="1" type="number" value={form.breakMinutes} />
                </label>
                <small>{form.breakManual ? 'Individuelle Pause.' : 'Automatisch: über 6 Std. 30 Min., über 9 Std. 45 Min.'}</small>
                {form.breakManual && <button className="button button-ghost" onClick={setForm.resetBreak} type="button">Automatisch berechnen</button>}
              </div>
            )}
          </Section>
        )}

        {form.selectedShiftOption && (
          <Section title="Zusatzangaben">
            {(form.selectedType === 'CUSTOM' || isFlexibleCompany(company)) && (
              <label className="field">
                <span>{form.absence ? 'Bezeichnung (optional)' : 'Bezeichnung im Dienstplan'}</span>
                <input maxLength="36" onChange={(event) => setForm.customLabel(event.target.value)} placeholder={rules.customLabelHint} type="text" value={form.customLabel} />
              </label>
            )}
            {rules.homeOffice && !form.absence && (
              <label className="check-row"><input checked={form.homeOffice} onChange={(event) => setForm.homeOffice(event.target.checked)} type="checkbox" />Homeoffice</label>
            )}
            <details className="note-field" open={Boolean(form.note.trim()) || undefined}>
              <summary><NotebookPen aria-hidden="true" size={18} />{form.note.trim() ? 'Notiz bearbeiten' : 'Notiz hinzufügen'}</summary>
              <label className="field">
                <span className="visually-hidden">Notiz</span>
                <textarea onChange={(event) => setForm.note(event.target.value)} placeholder="z. B. Einsatzort oder Übergabehinweis" rows="3" value={form.note} />
              </label>
              <small>Nicht im Dienstplan sichtbar, aber beim Bearbeiten und im Monats-PDF.</small>
            </details>
          </Section>
        )}
      </div>

      <footer className="editor-actions">
        <Summary company={company} editor={editor} />
        {notice?.text && <Notice text={notice.text} tone={notice.tone} />}
        <div className="editor-action-row">
          <button className="button button-primary" disabled={!canSave} onClick={editor.saveSelected} type="button">
            <Save aria-hidden="true" size={18} />{editing ? 'Änderungen speichern' : count > 1 ? `${count} Tage speichern` : 'Speichern'}
          </button>
          {editing && <button className="button button-secondary" disabled={busy} onClick={onCancel} type="button">Abbrechen</button>}
        </div>
        <div className="editor-action-row editor-secondary-row">
          <button className="button button-ghost is-danger" disabled={!canDelete} onClick={editor.clearSelected} title={editing ? 'Diese Schicht löschen' : 'Eigene Schichten der ausgewählten Tage löschen'} type="button">
            <Eraser aria-hidden="true" size={18} />{editing ? 'Schicht löschen' : ownSelectedCount > 1 ? `${ownSelectedCount} Schichten löschen` : 'Löschen'}
          </button>
          <button className="button button-ghost" onClick={onExport} type="button"><FileDown aria-hidden="true" size={18} />PDF exportieren</button>
        </div>
      </footer>
    </div>
  )
}
