import { useEffect, useRef } from 'react'
import { PencilLine, Replace, Trash2 } from 'lucide-react'

/** Aktionen für eine eigene Schicht; per Pfeiltasten bedienbar, Escape schließt. */
export default function ShiftContextMenu({ menu, onClose, onDelete, onEdit, onOverwrite }) {
  const menuRef = useRef(null)
  useEffect(() => {
    const previous = document.activeElement
    menuRef.current?.querySelector('[role="menuitem"]')?.focus()
    return () => { if (previous instanceof HTMLElement && previous.isConnected) previous.focus() }
  }, [])

  const onKeyDown = (event) => {
    const items = Array.from(menuRef.current.querySelectorAll('[role="menuitem"]'))
    const index = items.indexOf(document.activeElement)
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      items[(index + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length].focus()
    } else if (event.key === 'Escape' || event.key === 'Tab') {
      event.preventDefault()
      onClose()
    }
  }

  return (
    <div
      aria-label="Schichtaktionen"
      className="context-menu"
      onClick={(event) => event.stopPropagation()}
      onKeyDown={onKeyDown}
      ref={menuRef}
      role="menu"
      style={{ left: menu.x, top: menu.y }}
    >
      <button onClick={() => onEdit(menu.shift)} role="menuitem" type="button"><PencilLine aria-hidden="true" size={16} />Schicht bearbeiten</button>
      <button onClick={() => onOverwrite(menu.shift)} role="menuitem" type="button"><Replace aria-hidden="true" size={16} />Mit Eingabe überschreiben</button>
      <button className="is-danger" onClick={() => onDelete(menu.shift)} role="menuitem" type="button"><Trash2 aria-hidden="true" size={16} />Einzelne Schicht löschen</button>
    </div>
  )
}
