import { absenceHours, monthlyHoursFromWeeklyHours, monthlyTarget, profileShiftHours, vacationDates, uniqueVacationDays } from './work-time-utils.js'
import { BO_SERVICE, isFlexibleCompany } from './company-utils.js'
import { BO_MORNING_LABELS, SHIFT_META } from './shift-config.js'
import { keyFromEpoch, pad } from './date-utils.js'
import { calculateShiftHours, isAdditionalShift } from './schedule-utils.js'
export function shiftDisplayLabel(shift) {
  return (shift.type === 'CUSTOM' || isFlexibleCompany(shift.company)) && shift.customLabel ? shift.customLabel : ((shift.company === BO_SERVICE ? BO_MORNING_LABELS[shift.type] : null) || SHIFT_META[shift.type]?.label || shift.type)
}
export function calculateWorkedHoursSoFar(shift, targetCompany, dailyHours, nowEpoch) {
  if (shift.type === 'SCHOOL' || shift.type === 'VACATION' || shift.type === 'SICK') {
    const shiftDay = new Date(shift.startTimeEpoch * 1000)
    const tomorrow = new Date()
    tomorrow.setDate(tomorrow.getDate() + 1)
    tomorrow.setHours(0, 0, 0, 0)
    return shiftDay < tomorrow ? dailyHours : 0
  }
  if (shift.endTimeEpoch <= nowEpoch) return calculateShiftHours(shift, targetCompany, dailyHours)
  if (shift.startTimeEpoch < nowEpoch && shift.endTimeEpoch > nowEpoch) {
    const totalSeconds = shift.endTimeEpoch - shift.startTimeEpoch
    if (totalSeconds <= 0) return 0
    const secondsWorked = nowEpoch - shift.startTimeEpoch
    return (secondsWorked / totalSeconds) * calculateShiftHours(shift, targetCompany, dailyHours)
  }
  return 0
}
function clampNumber(value, min = 0, max = Number.POSITIVE_INFINITY) {
  const number = Number(value)
  if (!Number.isFinite(number)) return min
  return Math.min(max, Math.max(min, number))
}
export function wholeVacationDays(value, min = 0, max = Number.POSITIVE_INFINITY) {
  return Math.floor(clampNumber(value, min, max))
}
export function accruedVacationLimit(annual, carryover, atDate = new Date()) {
  const currentYear = new Date().getFullYear()
  const cappedDate = atDate.getFullYear() === currentYear ? atDate : new Date(currentYear, 11, 31)
  const startOfYear = new Date(currentYear, 0, 1)
  const startOfNextYear = new Date(currentYear + 1, 0, 1)
  const elapsedDays = Math.max(0, Math.floor((cappedDate - startOfYear) / 86_400_000) + 1)
  const yearDays = Math.round((startOfNextYear - startOfYear) / 86_400_000)
  return Math.floor(Math.min(annual + carryover, carryover + (annual * elapsedDays) / yearDays))
}
export function calculateVacationSummary(profile, shifts, uid) {
  const currentYear = new Date().getFullYear()
  const annual = wholeVacationDays(profile?.vacationDaysAnnual ?? 30)
  const carryover = wholeVacationDays(profile?.vacationDaysCarryover ?? 0)
  const ownCurrentYearShifts = shifts
    .filter((shift) => shift.userId === uid && new Date((shift.startTimeEpoch || 0) * 1000).getFullYear() === currentYear)
    .sort((a, b) => (a.startTimeEpoch || 0) - (b.startTimeEpoch || 0))
  const firstTrackedDate = ownCurrentYearShifts[0]?.startTimeEpoch
    ? new Date(ownCurrentYearShifts[0].startTimeEpoch * 1000)
    : null
  const prePlanSyncUntil = firstTrackedDate
    ? new Date(firstTrackedDate.getFullYear(), firstTrackedDate.getMonth(), firstTrackedDate.getDate() - 1)
    : new Date()
  const maxPreTaken = accruedVacationLimit(annual, carryover, prePlanSyncUntil)
  const takenBeforePlanSync = wholeVacationDays(profile?.vacationDaysTakenBeforePlanSync ?? 0, 0, maxPreTaken)
  const plannedVacationDays = vacationDates(shifts, uid, currentYear, profile).size
  const totalAvailable = wholeVacationDays(annual + carryover)
  const used = Math.min(totalAvailable, takenBeforePlanSync + plannedVacationDays)
  return {
    annual,
    carryover,
    plannedVacationDays,
    remaining: Math.max(0, totalAvailable - used),
    takenBeforePlanSync,
    totalAvailable,
    used,
    year: currentYear,
    maxPreTaken,
    prePlanSyncUntil,
  }
}
export function calculateMonthlyTargetHours(monthDate, weeklyHours) {
  const safeWeeklyHours = Number(weeklyHours) || 40
  return monthlyHoursFromWeeklyHours(safeWeeklyHours, monthDate.getFullYear())
}
export function formatHours(value) {
  return value.toFixed(1).replace('.', ',')
}
export function calculateMonthSummary({ authUid, company, members, month, nowEpoch, profile, shifts }) {
  profile = { ...profile, company }
  const monthPrefix = `${month.getFullYear()}-${pad(month.getMonth() + 1)}`
  const ownShifts = shifts.filter((shift) => shift.userId === authUid && keyFromEpoch(shift.startTimeEpoch).startsWith(monthPrefix))
  const partnerNames = new Set(
    members
      .filter((member) => member.id !== authUid && member.uid !== authUid)
      .map((member) => member.displayName || member.name)
      .filter(Boolean),
  )
  shifts.filter((shift) => shift.userId !== authUid).map((shift) => shift.userName).filter(Boolean).forEach((name) => partnerNames.add(name))
  const normalShifts = uniqueVacationDays(ownShifts.filter((shift) => !isAdditionalShift(shift, company)))
  const additionalShifts = ownShifts.filter((shift) => isAdditionalShift(shift, company))
  return {
    additionalCount: additionalShifts.length,
    additionalHours: additionalShifts.reduce((sum, shift) => sum + profileShiftHours(shift, profile), 0),
    ownCount: ownShifts.length,
    partnerCount: partnerNames.size,
    partnerLabel: partnerNames.size > 0 ? Array.from(partnerNames).join(', ') : 'Partner verbunden',
    plannedHours: normalShifts.reduce((sum, shift) => sum + profileShiftHours(shift, profile), 0),
    targetHours: monthlyTarget({ ...profile, company }, month),
    workedHours: normalShifts.reduce((sum, shift) => sum + calculateWorkedHoursSoFar(shift, company, absenceHours(profile, new Date(shift.startTimeEpoch * 1000)), nowEpoch), 0),
  }
}
export function calculateYearlySummaries({ authUid, company, nowEpoch, profile, shifts, year }) {
  return Array.from({ length: 12 }, (_, monthIndex) => calculateMonthSummary({
    authUid,
    company,
    members: [],
    month: new Date(year, monthIndex, 1),
    nowEpoch,
    profile,
    shifts,
  }))
    .map((summary, monthIndex) => ({ month: new Date(year, monthIndex, 1), ...summary }))
}
