import { BO_SERVICE, DB_SECURITY, companyRules, isFlexibleCompany } from './company-utils.js'
import { dateFromKey, dateKey as keyOfDate, timeToMinutes, toEpoch } from './date-utils.js'
import { DAY_STATUS_TYPES } from './shift-config.js'

export function isValidTimeValue(value) {
  if (!/^\d{2}:\d{2}$/.test(value || '')) return false
  const [hour, minute] = value.split(':').map(Number)
  return hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59
}

export function calculateShiftHours(shift, targetCompany, dailyHours = 8) {
  if (shift.type === 'SCHOOL' || shift.type === 'VACATION' || shift.type === 'SICK') return dailyHours
  if (shift.type === 'FREE') return 0
  const totalMinutes = Math.max(0, (shift.endTimeEpoch - shift.startTimeEpoch) / 60)
  if (shift.company && isFlexibleCompany(shift.company)) return Math.max(0, totalMinutes - Math.max(0, Number(shift.breakMinutes) || 0)) / 60
  if (shift.company === BO_SERVICE && shift.breakMinutes != null) return Math.max(0, totalMinutes - Math.max(0, Number(shift.breakMinutes) || 0)) / 60
  if (targetCompany === DB_SECURITY || shift.type === 'SCHOOL') return totalMinutes / 60
  const breakMinutes = totalMinutes > 540 ? 45 : totalMinutes > 360 ? 30 : 0
  return (totalMinutes - breakMinutes) / 60
}

export function isAdditionalShift(shift, company) {
  return companyRules(company).additionalShifts
    && shift.company === company
    && shift.type === 'CUSTOM'
    && shift.additionalShift !== false
}

export function suggestedBreakMinutes(company, durationMinutes) {
  if (!companyRules(company).breaks) return 0
  return durationMinutes > 540 ? 45 : durationMinutes > 360 ? 30 : 0
}

/** Dauer zwischen zwei Uhrzeiten; gleiche Zeiten bedeuten 24 Stunden. */
export function shiftDurationMinutes(startTime, endTime) {
  return ((timeToMinutes(endTime) - timeToMinutes(startTime) + 1440) % 1440) || 1440
}

/** Ob für diese Schichtart bei diesem Unternehmen eine Pause erfasst wird. */
export function supportsBreak(company, type) {
  return Boolean(companyRules(company).breaks && type && !DAY_STATUS_TYPES.has(type))
}

/** Prüft die Editor-Eingaben und liefert eine Meldung oder einen leeren Text. */
export function shiftInputError({ company, customLabel, breakMinutes, endTime, startTime, type }) {
  if (!type) return 'Bitte zuerst eine Schicht auswählen.'
  if (DAY_STATUS_TYPES.has(type)) return ''
  if (!isValidTimeValue(startTime) || !isValidTimeValue(endTime)) return 'Bitte gib eine gültige Start- und Endzeit ein.'
  // Wie in der Android-App: gleiche Zeiten sind fast immer ein Tippfehler;
  // eine 24-Stunden-Schicht ist nur beim Notdienst gemeint.
  if (startTime === endTime && type !== 'EMERGENCY') return 'Start und Ende sind gleich. Bitte prüfe die Zeiten.'
  if (supportsBreak(company, type) && (!/^\d+$/.test(String(breakMinutes)) || Number(breakMinutes) > shiftDurationMinutes(startTime, endTime))) {
    return 'Bitte eine Pause zwischen 0 und der Schichtdauer eingeben.'
  }
  if (type === 'CUSTOM' && !customLabel.trim()) return 'Bitte gib eine Bezeichnung für den Dienstplan ein.'
  return ''
}

/** Alle Tagesschlüssel von–bis, auf Wunsch ohne Samstag und Sonntag. */
export function dateKeysInRange(fromKey, toKey, skipWeekends = false) {
  if (!fromKey || !toKey || toKey < fromKey) return []
  const keys = []
  const cursor = dateFromKey(fromKey)
  const last = dateFromKey(toKey)
  while (cursor <= last && keys.length < 500) {
    const weekday = cursor.getDay()
    if (!skipWeekends || (weekday !== 0 && weekday !== 6)) keys.push(keyOfDate(cursor))
    cursor.setDate(cursor.getDate() + 1)
  }
  return keys
}

/**
 * Eigene Schichten, die das Speichern an den gewählten Tagen ersetzen würde.
 * Nur Einträge mit Tagesschlüssel als Dokument-ID werden ersetzt; eigene
 * Schichten (CUSTOM) bekommen eine eigene ID und bestehen nebeneinander.
 */
export function shiftsReplacedBy(shifts, uid, dateKeys, type) {
  if (type === 'CUSTOM') return []
  const keys = new Set(dateKeys)
  return shifts.filter((shift) => shift.userId === uid && shift.docId && keys.has(shift.docId))
}

/**
 * Baut das gespeicherte Schichtdokument. Feldnamen und Belegung sind Teil des
 * gemeinsamen Vertrags mit Android, Wear und Cloud Functions
 * (project/plansync/docs/DATENFORMAT.md) und dürfen nur gemeinsam geändert werden.
 */
export function buildShiftRecord({
  breakManual, breakMinutes, company, customLabel, dateKey, displayName, emergencyDuty, endTime, groupId, homeOffice,
  id, note, notificationBatchId, optionId, startTime, type, uid,
}) {
  const absence = DAY_STATUS_TYPES.has(type)
  const withBreak = supportsBreak(company, type)
  // Abwesenheiten sind ganztägig: 00:00 bis 00:00 desselben Tages, wie in der App.
  const start = absence ? '00:00' : startTime
  const end = absence ? '00:00' : endTime
  const endNextDay = !absence && timeToMinutes(end) <= timeToMinutes(start)
  return {
    id,
    userId: uid,
    userName: displayName,
    company,
    syncGroupId: groupId,
    type,
    customLabel: type === 'CUSTOM' || isFlexibleCompany(company) ? customLabel.trim() : '',
    breakMinutes: withBreak ? Number(breakMinutes) : null,
    breakManual: withBreak ? breakManual : null,
    additionalShift: type === 'CUSTOM' && optionId === 'ADDITIONAL',
    startTimeEpoch: toEpoch(dateKey, start),
    endTimeEpoch: toEpoch(dateKey, end, endNextDay),
    note,
    emergencyDuty: companyRules(company).emergencyDuty && (type === 'EMERGENCY' || Boolean(emergencyDuty)),
    homeOffice: absence ? false : homeOffice,
    notificationBatchId,
  }
}

/** Dokument-ID neuer Schichten: ein Eintrag je Tag, eigene Texte zusätzlich. */
export function newShiftDocumentId(dateKey, type, id) {
  return type === 'CUSTOM' ? `${dateKey}-${id}` : dateKey
}

/**
 * Art eines Eintrags für die Farbgebung im Dienstplan. Notdienst geht vor, weil
 * er auch als Zusatz an einer normalen Schicht hängen kann.
 */
export function shiftKind(shift) {
  if (shift.emergencyDuty || shift.type === 'EMERGENCY') return 'emergency'
  if (shift.type === 'SICK') return 'sick'
  if (shift.type === 'VACATION') return 'vacation'
  if (shift.type === 'FREE') return 'free'
  return 'work'
}

/**
 * Personen mit fester Spur im Dienstplan: die angemeldete Person zuerst, danach
 * alle anderen Gruppenmitglieder und Personen mit Einträgen, alphabetisch. Die
 * Reihenfolge hängt nicht vom Monat ab, damit eine Person beim Blättern ihre
 * Zeile behält. Der Name kommt aus der Mitgliederliste, weil der in einer
 * Schicht gespeicherte Name nach einer Umbenennung veraltet; er dient nur als
 * Rückfall.
 */
export function schedulePeople(shifts, authUid, ownName, members = []) {
  const others = new Map()
  for (const member of members) {
    const id = member.uid || member.id
    const name = member.displayName || member.name
    if (id && id !== authUid && name) others.set(id, name)
  }
  for (const shift of shifts) {
    if (shift.userId === authUid || !shift.userId || others.has(shift.userId)) continue
    others.set(shift.userId, shift.userName || 'Partner')
  }
  const partners = [...others].map(([id, name]) => ({ id, name, own: false }))
    .sort((first, second) => first.name.localeCompare(second.name, 'de') || first.id.localeCompare(second.id))
  return [{ id: authUid, name: ownName, own: true }, ...partners]
}

/**
 * Verteilt die Einträge eines Tages auf die festen Personenspuren. Jede Spur
 * zeigt den frühesten Eintrag ihrer Person oder bleibt leer; alles Weitere
 * zählt `hidden` für „+ weitere“. Ein Tag ohne Einträge hat keine Spuren.
 */
export function dayLanes(dayShifts, people, maxLanes = people.length) {
  if (!dayShifts.length) return { lanes: [], hidden: 0 }
  const earliest = (first, second) => (first.startTimeEpoch || 0) - (second.startTimeEpoch || 0)
  const lanes = people.slice(0, maxLanes).map((person) => ({
    person,
    shift: dayShifts.filter((shift) => shift.userId === person.id).sort(earliest)[0] || null,
  }))
  return { lanes, hidden: dayShifts.length - lanes.filter((lane) => lane.shift).length }
}
