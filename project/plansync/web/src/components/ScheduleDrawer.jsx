import { useEffect, useRef } from 'react'
import { X } from 'lucide-react'
import ScheduleEditor from './ScheduleEditor.jsx'

/**
 * Seitenleiste zum Planen. Auf breiten Bildschirmen rückt der Dienstplan zur
 * Seite und bleibt bedienbar; auf schmalen Bildschirmen füllt sie die Ansicht
 * und lässt sich für weitere Tage kurz ausblenden, ohne die Auswahl zu verlieren.
 */
export default function ScheduleDrawer({ company, editor, notice, onClose, onExport, onHide, shiftOptions }) {
  const headingRef = useRef(null)
  useEffect(() => {
    headingRef.current?.focus()
    const closeOnEscape = (event) => {
      if (event.key !== 'Escape' || event.defaultPrevented || document.querySelector('[aria-modal="true"]')) return
      onClose()
    }
    window.addEventListener('keydown', closeOnEscape)
    return () => window.removeEventListener('keydown', closeOnEscape)
  }, [onClose])

  const editing = Boolean(editor.editingShift)
  return (
    <aside aria-labelledby="schedule-drawer-title" className="schedule-drawer" role="dialog">
      <header className="drawer-header">
        <span>
          <small>Dienstplanung</small>
          <h2 id="schedule-drawer-title" ref={headingRef} tabIndex={-1}>{editing ? 'Schicht bearbeiten' : 'Schicht planen'}</h2>
        </span>
        <button aria-label="Editor schließen" className="icon-button" onClick={onClose} type="button"><X size={20} /></button>
      </header>
      <ScheduleEditor company={company} editor={editor} notice={notice} onCancel={onClose} onExport={onExport} onPickMoreDays={onHide} shiftOptions={shiftOptions} />
    </aside>
  )
}
