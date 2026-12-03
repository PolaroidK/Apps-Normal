import { X } from 'lucide-react'
import Dialog from './Dialog.jsx'
import ShiftPill from './ShiftPill.jsx'

/** Vollständige Tagesliste, ohne die feste PC-Kalenderhöhe zu verändern. */
export default function DayShiftsDialog({ authUid, date, displayName, nameOf, onClose, onEdit, onOpenMenu, shifts }) {
  return (
    <Dialog labelledBy="day-shifts-title" onClose={onClose}>
      <header className="dialog-header">
        <span className="dialog-title">
          <h2 id="day-shifts-title">{date.toLocaleDateString('de-DE', { day: 'numeric', month: 'long', year: 'numeric' })}</h2>
          <small>{shifts.length} {shifts.length === 1 ? 'Eintrag' : 'Einträge'}</small>
        </span>
        <button aria-label="Tagesliste schließen" className="icon-button" onClick={onClose} type="button"><X aria-hidden="true" size={20} /></button>
      </header>
      <div className="dialog-body">
        {shifts.map((shift) => (
          <ShiftPill displayName={displayName} key={`${shift.userId}-${shift.path || shift.id}`} onEdit={onEdit} onOpenMenu={onOpenMenu} own={shift.userId === authUid} ownerName={nameOf(shift)} shift={shift} showOwner />
        ))}
      </div>
    </Dialog>
  )
}
