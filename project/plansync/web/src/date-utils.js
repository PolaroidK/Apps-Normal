export function pad(value) {
  return String(value).padStart(2, '0')
}

export function dateKey(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function monthTitle(date) {
  return new Intl.DateTimeFormat('de-DE', { month: 'long', year: 'numeric' }).format(date)
}

export function dateFromKey(key) {
  const [year, month, day] = key.split('-').map(Number)
  return new Date(year, month - 1, day, 12, 0, 0)
}

export function selectedDateRangeLabel(dateKeys) {
  const sortedKeys = Array.from(dateKeys).sort()
  if (sortedKeys.length === 0) return ''
  const first = dateFromKey(sortedKeys[0])
  const last = dateFromKey(sortedKeys[sortedKeys.length - 1])
  if (sortedKeys.length === 1) {
    return first.toLocaleDateString('de-DE', { weekday: 'short', day: 'numeric', month: 'long', year: 'numeric' })
  }
  if (first.getFullYear() === last.getFullYear() && first.getMonth() === last.getMonth()) {
    return `${first.getDate()}. – ${last.toLocaleDateString('de-DE', { day: 'numeric', month: 'long', year: 'numeric' })}`
  }
  if (first.getFullYear() === last.getFullYear()) {
    return `${first.toLocaleDateString('de-DE', { day: 'numeric', month: 'long' })} – ${last.toLocaleDateString('de-DE', { day: 'numeric', month: 'long', year: 'numeric' })}`
  }
  return `${first.toLocaleDateString('de-DE', { day: 'numeric', month: 'long', year: 'numeric' })} – ${last.toLocaleDateString('de-DE', { day: 'numeric', month: 'long', year: 'numeric' })}`
}

export function toEpoch(dateString, timeString, addDay = false) {
  const [year, month, day] = dateString.split('-').map(Number)
  const [hour, minute] = timeString.split(':').map(Number)
  const localDate = new Date(year, month - 1, day + (addDay ? 1 : 0), hour, minute, 0)
  return Math.floor(localDate.getTime() / 1000)
}

export function timeToMinutes(value) {
  const [hour, minute] = value.split(':').map(Number)
  return hour * 60 + minute
}

export function formatTime(epoch) {
  if (!epoch) return ''
  return new Intl.DateTimeFormat('de-DE', { hour: '2-digit', minute: '2-digit' }).format(new Date(epoch * 1000))
}

export function keyFromEpoch(epoch) {
  if (!epoch) return ''
  return dateKey(new Date(epoch * 1000))
}

function easterSunday(year) {
  const a = year % 19
  const b = Math.floor(year / 100)
  const c = year % 100
  const d = Math.floor(b / 4)
  const e = b % 4
  const f = Math.floor((b + 8) / 25)
  const g = Math.floor((b - f + 1) / 3)
  const h = (19 * a + b - d - g + 15) % 30
  const i = Math.floor(c / 4)
  const k = c % 4
  const l = (32 + 2 * e + 2 * i - h - k) % 7
  const m = Math.floor((a + 11 * h + 22 * l) / 451)
  const month = Math.floor((h + l - 7 * m + 114) / 31) - 1
  const day = ((h + l - 7 * m + 114) % 31) + 1
  return new Date(year, month, day)
}

function addDays(date, days) {
  const result = new Date(date)
  result.setDate(result.getDate() + days)
  return result
}

function berlinHolidays(year) {
  const easter = easterSunday(year)
  return new Map([
    [dateKey(new Date(year, 0, 1)), 'Neujahr'],
    [dateKey(new Date(year, 2, 8)), 'Internationaler Frauentag'],
    [dateKey(addDays(easter, -2)), 'Karfreitag'],
    [dateKey(addDays(easter, 1)), 'Ostermontag'],
    [dateKey(new Date(year, 4, 1)), 'Tag der Arbeit'],
    [dateKey(addDays(easter, 39)), 'Christi Himmelfahrt'],
    [dateKey(addDays(easter, 50)), 'Pfingstmontag'],
    [dateKey(new Date(year, 9, 3)), 'Tag der Deutschen Einheit'],
    [dateKey(new Date(year, 11, 25)), '1. Weihnachtstag'],
    [dateKey(new Date(year, 11, 26)), '2. Weihnachtstag'],
  ])
}

export function buildMonthDays(monthDate) {
  const year = monthDate.getFullYear()
  const month = monthDate.getMonth()
  const holidays = berlinHolidays(year)
  const daysInMonth = new Date(year, month + 1, 0).getDate()
  const firstWeekdayColumn = ((new Date(year, month, 1).getDay() + 6) % 7) + 1
  const firstRowDayCount = 8 - firstWeekdayColumn
  return Array.from({ length: daysInMonth }, (_, index) => {
    const date = new Date(year, month, index + 1)
    return {
      date,
      key: dateKey(date),
      inMonth: true,
      isWeekEnd: date.getDay() === 0,
      isToday: dateKey(date) === dateKey(new Date()),
      needsTopBorder: index >= firstRowDayCount && index < 7,
      weekdayColumn: ((date.getDay() + 6) % 7) + 1,
      holidayName: holidays.get(dateKey(date)) || '',
    }
  })
}
