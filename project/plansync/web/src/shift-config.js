import { formatTime } from './date-utils.js'
import { BO_SERVICE, DB_SECURITY, OTHER_COMPANY, isFlexibleCompany } from './company-utils.js'

/**
 * Eine Auswahl im Editor. `id` ist die Auswahlkennung, `type` die gespeicherte
 * Schichtart aus project/plansync/contracts/schichtarten.json. `defaultLabel` belegt die
 * Bezeichnung im Dienstplan vor; `breakMinutes` und `breakManual` stammen nur aus
 * zuletzt verwendeten eigenen Schichten.
 */
const option = (id, label, start, end, { type = id, defaultLabel = '', breakMinutes = null, breakManual = null } = {}) =>
  ({ id, label, start, end, type, defaultLabel, breakMinutes, breakManual })

export const SHIFT_OPTIONS = {
  [DB_SECURITY]: [
    option('SCHOOL', 'Berufsschule', '08:00', '15:20'),
    option('DISPO', 'Dispo', '09:00', '17:00'),
    option('CUSTOM_TEXT', 'Eigene Schicht', '08:00', '16:00', { type: 'CUSTOM' }),
    option('FREE', 'Frei', '00:00', '00:00'),
    option('MORNING', 'Früh', '06:00', '14:00'),
    option('SICK', 'Krank', '00:00', '00:00'),
    option('NIGHT', 'Nacht', '20:30', '06:30'),
    option('LATE', 'Spät', '13:30', '21:30'),
    option('VACATION', 'Urlaub', '00:00', '00:00'),
  ],
  [OTHER_COMPANY]: [
    option('CUSTOM_TEXT', 'Eigene Schicht', '08:00', '16:00', { type: 'CUSTOM' }),
    option('VACATION', 'Urlaub', '00:00', '00:00'),
    option('SICK', 'Krank', '00:00', '00:00'),
    option('FREE', 'Frei', '00:00', '00:00'),
    option('SCHOOL', 'Berufsschule', '08:00', '16:00'),
  ],
  [BO_SERVICE]: [
    option('CUSTOM_TEXT', 'Eigene Schicht', '08:00', '16:00', { type: 'CUSTOM' }),
    option('FREE', 'Frei', '00:00', '00:00'),
    option('MORNING_4', 'Früh', '06:00', '14:30'),
    option('MORNING_3', 'Früh 2', '06:30', '15:00'),
    option('MORNING', 'Früh 3', '07:00', '15:30'),
    option('MORNING_2', 'Früh 4', '08:00', '16:30'),
    option('SICK', 'Krank', '00:00', '00:00'),
    option('MIDDLE', 'Mittel', '09:30', '18:00'),
    option('MIDDLE_2', 'Mittel 2', '10:30', '19:00'),
    option('LATE', 'Spät', '11:30', '20:00'),
    option('LATE_2', 'Spät 2', '14:00', '22:30'),
    option('LATE_3', 'Spät 3', '14:30', '23:00'),
    option('EMERGENCY', 'Notdienst', '08:00', '20:00'),
    option('VACATION', 'Urlaub', '00:00', '00:00'),
    option('ADDITIONAL', 'Zusatz', '16:00', '20:00', { type: 'CUSTOM', defaultLabel: 'Zusatz' }),
  ],
}

export const SHIFT_META = {
  MORNING: { label: 'Früh', tone: 'blue' },
  MORNING_3: { label: 'Früh 3', tone: 'blue' },
  MORNING_4: { label: 'Früh 4', tone: 'blue' },
  MORNING_2: { label: 'Früh 2', tone: 'blue' },
  MIDDLE_2: { label: 'Mittel 2', tone: 'cyan' },
  MIDDLE: { label: 'Mittel', tone: 'cyan' },
  LATE: { label: 'Spät', tone: 'amber' },
  LATE_3: { label: 'Spät 3', tone: 'orange' },
  LATE_2: { label: 'Spät 2', tone: 'orange' },
  NIGHT: { label: 'Nacht', tone: 'indigo' },
  DISPO: { label: 'Dispo', tone: 'gray' },
  EMERGENCY: { label: 'Notdienst', tone: 'red' },
  SCHOOL: { label: 'Berufsschule', tone: 'violet' },
  FREE: { label: 'Frei', tone: 'green' },
  VACATION: { label: 'Urlaub', tone: 'teal' },
  SICK: { label: 'Krank', tone: 'red' },
  CUSTOM: { label: 'Eigener Text', tone: 'gray' },
}

/** B&O nummeriert die Frühschichten nach Beginn; Tabelle aus project/plansync/contracts/schichtarten.json. */
export const BO_MORNING_LABELS = { MORNING_4: 'Früh', MORNING_3: 'Früh 2', MORNING: 'Früh 3', MORNING_2: 'Früh 4' }

export const SHIFT_OPTION_GROUPS = [
  { kind: 'work', label: 'Arbeitszeit', ids: ['MORNING_4', 'MORNING_3', 'MORNING', 'MORNING_2', 'MIDDLE', 'MIDDLE_2', 'LATE', 'LATE_2', 'LATE_3', 'NIGHT', 'DISPO'] },
  { kind: 'other', label: 'Abwesenheit & Sonderfälle', ids: ['FREE', 'VACATION', 'SICK', 'SCHOOL', 'EMERGENCY', 'ADDITIONAL', 'CUSTOM_TEXT'] },
]

/**
 * Ganztägige Abwesenheiten: ohne Uhrzeit, Pause und Homeoffice; gespeichert
 * wird wie in der Android-App 00:00 bis 00:00 desselben Tages.
 */
export const DAY_STATUS_TYPES = new Set(['FREE', 'VACATION', 'SICK'])
export const isAbsenceType = (type) => DAY_STATUS_TYPES.has(type)
export const WEEKDAYS = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So']

export function shiftOptionsForCompany(company, shifts = [], uid) {
  if (!isFlexibleCompany(company)) return SHIFT_OPTIONS[company]
  const unique = new Map()
  shifts.filter((shift) => shift.userId === uid && shift.company === company && shift.customLabel).sort((a, b) => b.startTimeEpoch - a.startTimeEpoch).forEach((shift) => {
    const value = [shift.type, shift.customLabel, formatTime(shift.startTimeEpoch), formatTime(shift.endTimeEpoch), shift.breakMinutes ?? 0, shift.breakManual ?? (shift.breakMinutes != null)]
    unique.set(JSON.stringify(value), value)
  })
  const templates = Array.from(unique.values()).slice(0, 12).map(([type, label, start, end, breakMinutes, breakManual], index) =>
    option(`TEMPLATE_${index}`, label, start, end, { type, defaultLabel: label, breakMinutes, breakManual }))
  return [...SHIFT_OPTIONS[OTHER_COMPANY], ...templates]
}
