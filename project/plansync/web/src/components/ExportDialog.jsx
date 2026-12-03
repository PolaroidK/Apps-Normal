import { CalendarDays, CalendarRange, FileText, X } from 'lucide-react'
import Dialog from './Dialog.jsx'

export default function ExportDialog({ monthLabel, name, onClose, onExportMonth, onExportYear, onNameChange, year }) {
  return (
    <Dialog className="export-dialog" labelledBy="export-dialog-title" onClose={onClose}>
      <header className="dialog-header">
        <span className="dialog-avatar" aria-hidden="true"><FileText size={20} /></span>
        <span className="dialog-title"><small>PDF-Export</small><h2 id="export-dialog-title">Nachweis erstellen</h2></span>
        <button aria-label="PDF-Export schließen" className="icon-button" onClick={onClose} type="button"><X size={18} /></button>
      </header>
      <div className="dialog-body">
        <label className="field">
          <span>Name im PDF</span>
          <input autoComplete="name" onChange={(event) => onNameChange(event.target.value)} type="text" value={name} />
        </label>
        <small>Dieser Name erscheint in der Überschrift des Nachweises.</small>
        <div className="export-options" role="group" aria-label="Zeitraum wählen">
          <button className="export-option" onClick={onExportMonth} type="button">
            <CalendarDays aria-hidden="true" size={20} />
            <span><strong>Monatsnachweis</strong><small>{monthLabel}</small></span>
            <span className="export-format">PDF</span>
          </button>
          <button className="export-option" onClick={onExportYear} type="button">
            <CalendarRange aria-hidden="true" size={20} />
            <span><strong>Jahresarbeitszeit</strong><small>Gesamtübersicht {year}</small></span>
            <span className="export-format">PDF</span>
          </button>
        </div>
      </div>
      <footer className="dialog-footer">
        <span />
        <button className="button button-secondary" onClick={onClose} type="button">Abbrechen</button>
      </footer>
    </Dialog>
  )
}
