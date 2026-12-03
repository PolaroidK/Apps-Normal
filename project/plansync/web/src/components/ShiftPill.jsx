import { useRef } from 'react'
import { House } from 'lucide-react'
import { DAY_STATUS_TYPES } from '../shift-config.js'
import { formatTime } from '../date-utils.js'
import { shiftKind } from '../schedule-utils.js'
import { shiftDisplayLabel } from '../summary-utils.js'

const LONG_PRESS_MS = 550

/**
 * Eine Schicht im Dienstplan. Name und Randfarbe zeigen die Person, die Fläche
 * die Art des Eintrags. `showOwner` blendet den Namen ein; `ownerName` ist der
 * aktuelle Name aus der Mitgliederliste.
 *
 * Eigene Schichten öffnen per Klick den Editor; das Menü mit Überschreiben und
 * Löschen erreicht man per Rechtsklick, langem Antippen oder der
 * Kontextmenü-Taste bzw. Umschalt+F10.
 */
export default function ShiftPill({ displayName, onEdit, onOpenMenu, own, ownerName = '', shift, showOwner = false }) {
  const pressTimer = useRef(0)
  const owner = ownerName || (own ? displayName : (shift.userName || 'Partner'))
  const label = shiftDisplayLabel(shift)
  const time = DAY_STATUS_TYPES.has(shift.type) ? '' : `${formatTime(shift.startTimeEpoch)}–${formatTime(shift.endTimeEpoch)}`
  const emergencyTag = shift.emergencyDuty && shift.type !== 'EMERGENCY'
  const homeOffice = Boolean(shift.homeOffice) && !DAY_STATUS_TYPES.has(shift.type)
  const description = [`${owner}: ${label}`, time && time.replace('–', ' bis '), emergencyTag && 'Notdienst', homeOffice && 'Homeoffice'].filter(Boolean).join(', ')

  const openMenuAt = (element) => {
    const rect = element.getBoundingClientRect()
    onOpenMenu(shift, rect.left, rect.bottom + 4)
  }
  const cancelPress = () => window.clearTimeout(pressTimer.current)

  const interactive = own ? {
    role: 'button',
    tabIndex: 0,
    onClick: (event) => {
      event.stopPropagation()
      onEdit(shift)
    },
    onContextMenu: (event) => {
      event.preventDefault()
      event.stopPropagation()
      onOpenMenu(shift, event.clientX, event.clientY)
    },
    onKeyDown: (event) => {
      if (event.key === 'ContextMenu' || (event.key === 'F10' && event.shiftKey)) {
        event.preventDefault()
        event.stopPropagation()
        openMenuAt(event.currentTarget)
      } else if (event.key === 'Enter' || event.key === ' ') {
        event.preventDefault()
        event.stopPropagation()
        onEdit(shift)
      }
    },
    onPointerDown: (event) => {
      if (event.pointerType !== 'touch') return
      const target = event.currentTarget
      pressTimer.current = window.setTimeout(() => openMenuAt(target), LONG_PRESS_MS)
    },
    onPointerUp: cancelPress,
    onPointerLeave: cancelPress,
    onPointerCancel: cancelPress,
    'aria-label': `${description}. Bearbeiten`,
    title: `${description} · Bearbeiten · Rechtsklick oder lang antippen für weitere Aktionen`,
  } : { 'aria-label': description, title: description, onClick: (event) => event.stopPropagation() }

  return (
    <span className={`shift-pill kind-${shiftKind(shift)} ${own ? 'is-own' : 'is-partner'}`} {...interactive}>
      <span aria-hidden="true" className="shift-text">
        {showOwner && <span className="shift-owner">{owner}</span>}
        <span className="shift-main">
          <span className="shift-label">{label}</span>
          {time && <span className="shift-time">{time}</span>}
        </span>
        {/* Mit Namen gibt es die rechte Spalte immer, damit die Mitte die Blockmitte ist. */}
        {(showOwner || emergencyTag || homeOffice) && (
          <span className="shift-tags">
            {emergencyTag && <span className="shift-tag">Notdienst</span>}
            {/* Ausgeschrieben, solange der Block breit genug ist; sonst „HO“. */}
            {homeOffice && <span className="shift-tag"><House size={11} strokeWidth={2.5} /><span className="tag-long">Homeoffice</span><span className="tag-short">HO</span></span>}
          </span>
        )}
      </span>
    </span>
  )
}
