import { useMemo, useState, useSyncExternalStore } from 'react'
import { ChevronLeft, ChevronRight, FileDown, Plus } from 'lucide-react'
import { WEEKDAYS } from '../shift-config.js'
import { monthTitle } from '../date-utils.js'
import { dayLanes, schedulePeople } from '../schedule-utils.js'
import ShiftPill from './ShiftPill.jsx'
import DayShiftsDialog from './DayShiftsDialog.jsx'

/** Auf dem PC haben höchstens zwei Personen eine feste Spur; weitere öffnen die Tagesliste. */
const DESKTOP_LANES = 2
const DESKTOP_QUERY = '(min-width: 1100px)'
const COMPACT_QUERY = '(max-height: 700px)'
const layoutSnapshot = () => !window.matchMedia(DESKTOP_QUERY).matches ? 'flow' : window.matchMedia(COMPACT_QUERY).matches ? 'compact' : 'desktop'
const subscribeToLayout = (listener) => {
  const queries = [DESKTOP_QUERY, COMPACT_QUERY].map((query) => window.matchMedia(query))
  queries.forEach((query) => query.addEventListener('change', listener))
  return () => queries.forEach((query) => query.removeEventListener('change', listener))
}

/** Ordnet die Tage eines Monats in Wochenzeilen mit leeren Feldern davor und danach. */
function weeksOf(days) {
  const cells = [...Array(days[0].weekdayColumn - 1).fill(null), ...days]
  while (cells.length % 7) cells.push(null)
  return Array.from({ length: cells.length / 7 }, (_, index) => cells.slice(index * 7, index * 7 + 7))
}

function moveFocus(event) {
  const offsets = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }
  if (!(event.key in offsets) || event.target !== event.currentTarget) return
  const cells = Array.from(event.currentTarget.closest('[role="grid"]').querySelectorAll('.day-cell'))
  const target = cells[cells.indexOf(event.currentTarget) + offsets[event.key]]
  if (!target) return
  event.preventDefault()
  target.focus()
}

function sortShifts(shifts, authUid) {
  return [...shifts].sort((first, second) => {
    if (first.userId === authUid && second.userId !== authUid) return -1
    if (first.userId !== authUid && second.userId === authUid) return 1
    return (first.startTimeEpoch || 0) - (second.startTimeEpoch || 0)
  })
}

export default function CalendarView({
  authUid,
  days,
  displayName,
  members,
  month,
  onEditShift,
  onExport,
  onMonthChange,
  onOpenEditor,
  onOpenShiftMenu,
  onToggleDate,
  planLabel,
  selectedDates,
  shiftsByDate,
}) {
  const [expandedDay, setExpandedDay] = useState('')
  const layout = useSyncExternalStore(subscribeToLayout, layoutSnapshot, () => 'flow')
  const desktop = layout !== 'flow'
  const expandedDate = days.find((day) => day.key === expandedDay)
  const people = useMemo(() => schedulePeople([...shiftsByDate.values()].flat(), authUid, displayName, members), [authUid, displayName, members, shiftsByDate])
  const nameOf = (shift) => people.find((person) => person.id === shift.userId)?.name || ''
  // Die Namensspalte ist so breit wie der längste Name, höchstens zwölf Zeichen.
  const ownerWidth = Math.min(12, Math.max(...people.map((person) => person.name.length))) + 1
  const renderPill = (shift) => (
    <ShiftPill
      displayName={displayName}
      key={`${shift.userId}-${shift.path || shift.id}`}
      onEdit={onEditShift}
      onOpenMenu={onOpenShiftMenu}
      own={shift.userId === authUid}
      ownerName={nameOf(shift)}
      shift={shift}
      showOwner
    />
  )
  const changeMonth = (offset) => onMonthChange(new Date(month.getFullYear(), month.getMonth() + offset, 1))

  return (
    <section aria-label="Dienstplan" className={`calendar layout-${layout}`} style={{ '--owner-width': `${ownerWidth}ch` }}>
      <div className="calendar-toolbar">
        <div className="month-navigation">
          <h2 aria-live="polite">{monthTitle(month)}</h2>
          <div aria-label="Monat wechseln" className="month-stepper" role="group">
            <button aria-label="Vorheriger Monat" onClick={() => changeMonth(-1)} type="button"><ChevronLeft aria-hidden="true" size={20} /></button>
            <button className="stepper-today" onClick={() => onMonthChange(new Date())} type="button">Heute</button>
            <button aria-label="Nächster Monat" onClick={() => changeMonth(1)} type="button"><ChevronRight aria-hidden="true" size={20} /></button>
          </div>
          {people.length > 1 && (
            <ul aria-label="Personen im Dienstplan" className="person-legend">
              {people.map((person) => <li className={person.own ? 'is-own' : 'is-partner'} key={person.id}>{person.name}</li>)}
            </ul>
          )}
        </div>
        <div className="toolbar-actions">
          <button className="button button-secondary" onClick={onExport} type="button"><FileDown aria-hidden="true" size={18} />PDF exportieren</button>
          {/* Auf großen Bildschirmen statt des schwebenden Knopfs sichtbar. */}
          <button className="button button-primary toolbar-plan" onClick={onOpenEditor} type="button"><Plus aria-hidden="true" size={18} />{planLabel}</button>
        </div>
      </div>

      <div aria-label={`Dienstplan ${monthTitle(month)}`} className="month-grid" role="grid">
        <div className="weekday-row" role="row">
          {WEEKDAYS.map((day) => <span className="weekday" key={day} role="columnheader">{day}</span>)}
        </div>
        {weeksOf(days).map((week) => (
          <div className="week-row" key={week.find(Boolean).key} role="row">
            {week.map((day, index) => {
              if (!day) return <span aria-hidden="true" className="day-cell is-empty" key={`leer-${index}`} role="gridcell" />
              const dayShifts = sortShifts(shiftsByDate.get(day.key) || [], authUid)
              const selected = selectedDates.has(day.key)
              const expanded = expandedDay === day.key
              // Jede Person behält ihre Zeile. Auf dem PC bleibt der Monat im
              // Fenster; zusätzliche Einträge öffnen eine Tagesliste.
              const { lanes, hidden } = dayLanes(dayShifts, people, desktop ? DESKTOP_LANES : people.length)
              const showAll = expanded && !desktop
              const dateLabel = day.date.toLocaleDateString('de-DE', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
              return (
                <div
                  aria-label={`${dateLabel}${day.holidayName ? `, ${day.holidayName}` : ''}, ${dayShifts.length ? `${dayShifts.length} ${dayShifts.length === 1 ? 'Eintrag' : 'Einträge'}` : 'kein Eintrag'}`}
                  aria-selected={selected}
                  className={['day-cell', day.isToday ? 'is-today' : '', selected ? 'is-selected' : '', day.holidayName ? 'is-holiday' : '', index >= 5 ? 'is-weekend' : ''].filter(Boolean).join(' ')}
                  key={day.key}
                  onClick={() => onToggleDate(day.key)}
                  onKeyDown={(event) => {
                    moveFocus(event)
                    if (event.target !== event.currentTarget || (event.key !== 'Enter' && event.key !== ' ')) return
                    event.preventDefault()
                    onToggleDate(day.key)
                  }}
                  role="gridcell"
                  tabIndex={0}
                >
                  <span className="day-heading">
                    <span className="day-number">{day.date.getDate()}</span>
                    {day.holidayName && <span className="holiday-name">{day.holidayName}</span>}
                    {(hidden > 0 || showAll) && (
                      <button
                        aria-expanded={desktop ? undefined : expanded}
                        aria-label={showAll ? 'Weniger anzeigen' : (hidden === 1 ? '1 weiteren Eintrag anzeigen' : `${hidden} weitere Einträge anzeigen`)}
                        className="more-shifts"
                        onClick={(event) => {
                          event.stopPropagation()
                          setExpandedDay(expanded ? '' : day.key)
                        }}
                        type="button"
                      >
                        {showAll ? <>−<span className="more-label"> Weniger</span></> : <>+{hidden}<span className="more-label"> weitere</span></>}
                      </button>
                    )}
                  </span>
                  {lanes.length > 0 && (
                    <div className="shift-stack">
                      {showAll
                        ? dayShifts.map(renderPill)
                        : lanes.map(({ person, shift }) => (shift
                          ? renderPill(shift)
                          : <span aria-hidden="true" className="shift-lane-empty" key={`leer-${person.id}`} />))}
                    </div>
                  )}
                </div>
              )
            })}
          </div>
        ))}
      </div>
      {desktop && expandedDate && (
        <DayShiftsDialog
          authUid={authUid}
          date={expandedDate.date}
          displayName={displayName}
          nameOf={nameOf}
          onClose={() => setExpandedDay('')}
          onEdit={(shift) => { setExpandedDay(''); onEditShift(shift) }}
          onOpenMenu={(shift, x, y) => { setExpandedDay(''); onOpenShiftMenu(shift, x, y) }}
          shifts={sortShifts(shiftsByDate.get(expandedDay) || [], authUid)}
        />
      )}
    </section>
  )
}
