import { test } from 'node:test'
import assert from 'node:assert/strict'
import { legacyRule, appendRule, ruleForDate, monthlyTarget, absenceHours, holidays, profileShiftHours, vacationDates, uniqueVacationDays } from '../../../src/work-time-utils.js'
import { calculateVacationSummary } from '../../../src/summary-utils.js'
const base={company:'Musterteam',weeklyHours:40,workingDaysPerWeek:5}
const weekly={...legacyRule(base),effectiveFrom:'2026-09',mode:'WEEKLY',weeklyHours:30}
const profile={...base,workTimeRules:[weekly]}
test('Noch nicht geladenes Profil verwendet sichere Standardwerte',()=>{
  assert.equal(legacyRule(null).company,'DB Sicherheit')
  assert.equal(absenceHours(null,new Date(2026,8,7)),8)
  assert.equal(monthlyTarget(null,new Date(2026,8,1)),40*365/7/12)
})
test('Wochenstunden werden gleichmäßig auf Kalenderjahre verteilt',()=>{
  assert.equal(monthlyTarget(profile,new Date(2026,8,1)),30*365/7/12)
  assert.equal(monthlyTarget(profile,new Date(2026,11,1)),30*365/7/12)
  assert.equal(monthlyTarget({...base,workTimeRules:[{...weekly,holidaysReduceTarget:false}]},new Date(2026,11,1)),30*365/7/12)
  assert.equal(monthlyTarget(profile,new Date(2028,1,1)),30*366/7/12)
  assert.equal(absenceHours(profile,new Date(2026,8,7)),6)
  assert.equal(absenceHours(profile,new Date(2026,8,6)),0)
  assert.equal(absenceHours(profile,new Date(2026,11,25)),0)
  assert.equal(monthlyTarget({...base,workTimeRules:[{...weekly,weeklyHours:18,workingDays:[1,3,5]}]},new Date(2027,1,1)),18*365/7/12)
})
test('Festes Monatssoll und explizite Abwesenheitsstunden',()=>{
  const p={...base,workTimeRules:[{...weekly,mode:'MONTHLY',monthlyHours:150,absenceHours:6.5}]}
  assert.equal(monthlyTarget(p,new Date(2027,1,1)),150)
  assert.equal(monthlyTarget(p,new Date(2027,2,1)),150)
  assert.equal(absenceHours(p,new Date(2027,1,7)),6.5)
})
test('Modellwechsel schützt frühere und bereits geplante Monate',()=>{
  const today=new Date(2026,8,6)
  const first={...base,workTimeRules:appendRule(base,weekly,today)}
  const next={...first,workTimeRules:appendRule(first,{...weekly,effectiveFrom:'2027-01',weeklyHours:20},today)}
  assert.equal(monthlyTarget(next,new Date(2026,7,1)),40*365/7/12)
  assert.equal(ruleForDate(next,new Date(2026,11,1)).weeklyHours,30)
  assert.equal(ruleForDate(next,new Date(2027,0,1)).weeklyHours,20)
  assert.throws(()=>appendRule(first,{...weekly,effectiveFrom:'2026-08'},today))
})
test('Bundesland und lokale Feiertage bleiben unterscheidbar',()=>{
  assert.ok(holidays(2026,'Sachsen').has('2026-11-18'))
  assert.ok(!holidays(2026,'Bayern').has('2026-08-15'))
  assert.ok(holidays(2026,'Bayern',['ASSUMPTION']).has('2026-08-15'))
  assert.ok(holidays(2026,'Brandenburg').has('2026-04-05'))
})
test('Urlaub zählt pro Datum einmal, Namen ändern den Typ nicht',()=>{
  const start=new Date(new Date().getFullYear(),8,7,8).getTime()/1000
  const p={...base,vacationDaysAnnual:30,vacationDaysTakenBeforePlanSync:0}
  const shift={userId:'a',type:'VACATION',customLabel:'Auszeit',company:'Musterteam',startTimeEpoch:start,endTimeEpoch:start+28800}
  assert.equal(uniqueVacationDays([shift,shift,{...shift,type:'CUSTOM'}]).length,2)
  assert.equal(vacationDates([shift,shift,{...shift,type:'CUSTOM'}],'a',new Date().getFullYear(),p).size,1)
  assert.equal(calculateVacationSummary(p,[shift,shift],'a').remaining,29)
  assert.equal(profileShiftHours({...shift,type:'CUSTOM',breakMinutes:30},p),7.5)
  assert.equal(profileShiftHours({...shift,type:'SICK',startTimeEpoch:new Date(2026,8,7,8).getTime()/1000},profile),6)
})
test('DB und B&O verwenden ebenfalls den Jahresdurchschnitt',()=>{
  assert.equal(monthlyTarget({company:'DB Sicherheit',weeklyHours:38},new Date(2026,11,1)),38*365/7/12)
  assert.equal(monthlyTarget({company:'B&O Service'},new Date(2026,11,1)),40*365/7/12)
  assert.equal(monthlyTarget({company:'B&O Service'},new Date(2028,8,1)),40*366/7/12)
})
