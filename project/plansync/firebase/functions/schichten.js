// Beschriftung von Schichten für Benachrichtigungen. Bewusst frei von Firestore
// und HTTP, damit sie ohne Emulator prüfbar ist.
//
// Die Bezeichnungen sind Teil des gemeinsamen Vertrags aus project/plansync/docs/DATENFORMAT.md
// und müssen zu project/plansync/contracts/schichtarten.json passen; der Test prüft das.

const SCHICHT_BEZEICHNUNGEN = {
  MORNING: 'Früh',
  MORNING_3: 'Früh 3',
  MORNING_4: 'Früh 4',
  MORNING_2: 'Früh 2',
  MIDDLE_2: 'Mittel 2',
  MIDDLE: 'Mittel',
  LATE: 'Spät',
  LATE_3: 'Spät 3',
  LATE_2: 'Spät 2',
  NIGHT: 'Nacht',
  DISPO: 'Dispo',
  EMERGENCY: 'Notdienst',
  SCHOOL: 'Berufsschule',
  FREE: 'Frei',
  VACATION: 'Urlaub',
  SICK: 'Krank',
  CUSTOM: 'Eigener Text',
}

const BO_FRUEHSCHICHTEN = { MORNING_4: 'Früh', MORNING_3: 'Früh 2', MORNING: 'Früh 3', MORNING_2: 'Früh 4' }

const UNBEKANNTE_SCHICHT = 'Dienstplan'

function shiftLabel(type, customLabel = '', company = '') {
  if ((type === 'CUSTOM' || (company && !['DB Sicherheit', 'B&O Service'].includes(company))) && customLabel) return customLabel
  // B&O nummeriert die Frühschichten nach Beginn (06:00, 06:30, 07:00, 08:00); siehe schichtarten.json.
  if (company === 'B&O Service' && BO_FRUEHSCHICHTEN[type]) return BO_FRUEHSCHICHTEN[type]
  return SCHICHT_BEZEICHNUNGEN[type] || UNBEKANNTE_SCHICHT
}

function shiftNotificationLabel(shift = {}) {
  const label = shiftLabel(shift.type, shift.customLabel, shift.company)
  return shift.emergencyDuty && shift.type !== 'EMERGENCY' ? `${label} + Notdienst` : label
}

function monthTitle(dateKey) {
  const [year, month] = String(dateKey || '').split('-').map(Number)
  if (!year || !month) return 'den gewählten Monat'
  return new Intl.DateTimeFormat('de-DE', { month: 'long', year: 'numeric' }).format(new Date(year, month - 1, 1))
}

module.exports = {
  BO_FRUEHSCHICHTEN,
  SCHICHT_BEZEICHNUNGEN,
  UNBEKANNTE_SCHICHT,
  monthTitle,
  shiftLabel,
  shiftNotificationLabel,
}
