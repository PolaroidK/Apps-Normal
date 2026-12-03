import { DEFAULT_COMPANY, isFlexibleCompany, isValidCustomCompany } from './company-utils.js'
import { keyFromEpoch } from './date-utils.js'
import { calculateShiftHours } from './schedule-utils.js'

export const STATES = ['Baden-Württemberg','Bayern','Berlin','Brandenburg','Bremen','Hamburg','Hessen','Mecklenburg-Vorpommern','Niedersachsen','Nordrhein-Westfalen','Rheinland-Pfalz','Saarland','Sachsen','Sachsen-Anhalt','Schleswig-Holstein','Thüringen']
export const monthKey = (date) => `${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}`
const dayKey = (date) => `${monthKey(date)}-${String(date.getDate()).padStart(2,'0')}`
export function holidays(year, state, regional = []) {
  const a=year%19, b=Math.floor(year/100), c=year%100, d=Math.floor(b/4), e=b%4, f=Math.floor((b+8)/25), g=Math.floor((b-f+1)/3)
  const h=(19*a+b-d-g+15)%30, i=Math.floor(c/4), k=c%4, l=(32+2*e+2*i-h-k)%7, m=Math.floor((a+11*h+22*l)/451)
  const easter = new Date(year,Math.floor((h+l-7*m+114)/31)-1,(h+l-7*m+114)%31+1)
  const result = new Set()
  const fixed = (month,day) => result.add(dayKey(new Date(year,month-1,day)))
  const offset = (days) => { const date=new Date(easter); date.setDate(date.getDate()+days); result.add(dayKey(date)) }
  fixed(1,1); offset(-2); offset(1); fixed(5,1); offset(39); offset(50); fixed(10,3); fixed(12,25); fixed(12,26)
  if (['Baden-Württemberg','Bayern','Sachsen-Anhalt'].includes(state)) fixed(1,6)
  if ((state==='Berlin' && year>=2019) || (state==='Mecklenburg-Vorpommern' && year>=2023)) fixed(3,8)
  if (['Baden-Württemberg','Bayern','Hessen','Nordrhein-Westfalen','Rheinland-Pfalz','Saarland'].includes(state) || regional.includes('CORPUS')) offset(60)
  if (state==='Saarland' || regional.includes('ASSUMPTION')) fixed(8,15)
  if (regional.includes('AUGSBURG')) fixed(8,8)
  if (state==='Thüringen' && year>=2019) fixed(9,20)
  if (['Brandenburg','Bremen','Hamburg','Mecklenburg-Vorpommern','Niedersachsen','Sachsen','Sachsen-Anhalt','Schleswig-Holstein','Thüringen'].includes(state)) fixed(10,31)
  if (['Baden-Württemberg','Bayern','Nordrhein-Westfalen','Rheinland-Pfalz','Saarland'].includes(state)) fixed(11,1)
  if (state==='Sachsen') { const date = new Date(year,10,22); while(date.getDay()!==3) date.setDate(date.getDate()-1); result.add(dayKey(date)) }
  if (state==='Brandenburg') { offset(0); offset(49) }
  if (state==='Berlin' && year===2025) fixed(5,8)
  return result
}
export function legacyRule(profile = {}) {
  const safeProfile = profile || {}
  return { effectiveFrom:'0001-01', company:safeProfile.company || DEFAULT_COMPANY, mode:'LEGACY', weeklyHours:Number(safeProfile.weeklyHours)||40,
    workingDays:Array.from({length:Math.max(1,Math.min(7,Number(safeProfile.workingDaysPerWeek)||5))},(_,i)=>i+1),
    monthlyHours:160, absenceHours:8, state:STATES.includes(safeProfile.state)?safeProfile.state:'Berlin', holidaysReduceTarget:true, regionalHolidays:[] }
}
export function ruleForDate(profile, date) {
  if(profile?.company && !isFlexibleCompany(profile.company)) return legacyRule(profile)
  return [...(profile?.workTimeRules || [])].filter(r=>r.effectiveFrom<=monthKey(date)).sort((a,b)=>b.effectiveFrom.localeCompare(a.effectiveFrom))[0] || legacyRule(profile)
}
export function validateRule(rule, today = new Date()) {
  return Boolean(rule && /^\d{4}-(0[1-9]|1[0-2])$/.test(rule.effectiveFrom) && rule.effectiveFrom>=monthKey(today) && isValidCustomCompany(rule.company) &&
    ['WEEKLY','MONTHLY'].includes(rule.mode) && Number.isFinite(rule.weeklyHours) && rule.weeklyHours>0 && rule.weeklyHours<=168 &&
    Number.isFinite(rule.monthlyHours) && rule.monthlyHours>0 && rule.monthlyHours<=744 && Number.isFinite(rule.absenceHours) && rule.absenceHours>0 && rule.absenceHours<=24 &&
    rule.workingDays.length>0 && new Set(rule.workingDays).size===rule.workingDays.length && rule.workingDays.every(d=>Number.isInteger(d)&&d>=1&&d<=7) &&
    STATES.includes(rule.state) && rule.regionalHolidays.every(h=>['CORPUS','ASSUMPTION','AUGSBURG'].includes(h)))
}
export function appendRule(profile, rule, today = new Date()) {
  if ((profile.workTimeRules?.length || 0)>=120 && !profile.workTimeRules.some(r=>r.effectiveFrom===rule.effectiveFrom)) throw new Error('Zu viele geplante Arbeitszeitmodelle.')
  if (!validateRule(rule,today)) throw new Error('Arbeitszeitmodell vollständig ausfüllen; Gültigkeit frühestens ab dem aktuellen Monat.')
  return [...(profile.workTimeRules?.length ? profile.workTimeRules : [legacyRule(profile)]).filter(r=>r.effectiveFrom!==rule.effectiveFrom),rule].sort((a,b)=>a.effectiveFrom.localeCompare(b.effectiveFrom))
}
function scheduledDay(rule, date) { return rule.workingDays.includes(date.getDay()||7) && !(rule.holidaysReduceTarget && holidays(date.getFullYear(),rule.state,rule.regionalHolidays).has(dayKey(date))) }
export function absenceHours(profile, date) {
  const rule=ruleForDate(profile,date)
  if (rule.mode==='MONTHLY') return rule.absenceHours
  return rule.mode==='WEEKLY' && !scheduledDay(rule,date) ? 0 : rule.weeklyHours / rule.workingDays.length
}
export function monthlyHoursFromWeeklyHours(weeklyHours, year) {
  const daysInYear = year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0) ? 366 : 365
  return weeklyHours * daysInYear / 7 / 12
}
export function monthlyTarget(profile, month) {
  const rule=ruleForDate(profile,month)
  if(rule.mode==='MONTHLY') return rule.monthlyHours
  return monthlyHoursFromWeeklyHours(rule.weeklyHours, month.getFullYear())
}
export function profileShiftHours(shift, profile) {
  return calculateShiftHours(shift,ruleForDate(profile,new Date(shift.startTimeEpoch*1000)).company,absenceHours(profile,new Date(shift.startTimeEpoch*1000)))
}
export function vacationDates(shifts, uid, year, profile) {
  return new Set(shifts.filter(s=>s.userId===uid && s.type==='VACATION' && new Date(s.startTimeEpoch*1000).getFullYear()===year && absenceHours(profile,new Date(s.startTimeEpoch*1000))>0).map(s=>keyFromEpoch(s.startTimeEpoch)))
}

export function uniqueVacationDays(shifts) {
  const seen=new Set()
  return shifts.filter(shift=>{
    if(shift.type!=='VACATION') return true
    const key=`${shift.userId}/${keyFromEpoch(shift.startTimeEpoch)}`
    if(seen.has(key)) return false
    seen.add(key);return true
  })
}
