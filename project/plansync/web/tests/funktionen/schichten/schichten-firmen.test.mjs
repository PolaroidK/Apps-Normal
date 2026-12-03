import test from 'node:test'
import assert from 'node:assert/strict'
import { SHIFT_OPTIONS, shiftOptionsForCompany } from '../../../src/shift-config.js'
import { shiftDisplayLabel } from '../../../src/summary-utils.js'
import { calculateShiftHours, suggestedBreakMinutes } from '../../../src/schedule-utils.js'
import { isValidCustomCompany } from '../../../src/company-utils.js'

test('B&O-Frühschichten sind nach Beginn benannt, DB bleibt unverändert', () => {
  const shifts = SHIFT_OPTIONS['B&O Service'].filter((option) => option.id.startsWith('MORNING'))
  assert.deepEqual(shifts.map((option) => [option.label, option.start]), [['Früh', '06:00'], ['Früh 2', '06:30'], ['Früh 3', '07:00'], ['Früh 4', '08:00']])
  assert.equal(shiftDisplayLabel({company:'B&O Service', type:'MORNING'}), 'Früh 3')
  assert.equal(shiftDisplayLabel({company:'B&O Service', type:'MORNING_4'}), 'Früh')
  assert.equal(shiftDisplayLabel({company:'DB Sicherheit', type:'MORNING'}), 'Früh')
})
test('Eigene Firmen behalten Bezeichnung und Pause ohne B&O-Zusatzregel', () => {
  const shift = {company:'Musterteam', type:'CUSTOM', customLabel:'Werkstatt', startTimeEpoch:3600, endTimeEpoch:34200, breakMinutes:60}
  assert.equal(calculateShiftHours(shift, 'DB Sicherheit'), 7.5)
  assert.equal(shiftDisplayLabel({...shift,type:'VACATION',customLabel:'Auszeit'}), 'Auszeit')
  assert.equal(calculateShiftHours({...shift,breakMinutes:null}, 'Musterteam'), 8.5)
  assert.ok(isValidCustomCompany('Musterteam'))
  assert.ok(!isValidCustomCompany('DB Sicherheit'))
})
test('Vorlagen stammen nur aus eigenen Schichten der jeweiligen Firma', () => {
  const own = {userId:'a',company:'Musterteam',type:'CUSTOM',customLabel:'Werkstatt',startTimeEpoch:3600,endTimeEpoch:34200,breakMinutes:60}
  const options = shiftOptionsForCompany('Musterteam',[own,own,{...own,userId:'b',customLabel:'Fremd'}],'a')
  assert.equal(options.filter((option)=>option.id.startsWith('TEMPLATE_')).length,1)
  assert.equal(options.at(-1).defaultLabel,'Werkstatt')
  assert.equal(options.at(-1).breakMinutes,60)
  assert.ok(!options.some((option)=>option.id==='MORNING'))
})

test('Individuelle B&O-Pausen werden berücksichtigt; DB bleibt unverändert', () => {
  const shift = {company:'B&O Service', type:'MORNING', startTimeEpoch:0, endTimeEpoch:36000, breakMinutes:60}
  assert.equal(calculateShiftHours(shift, shift.company), 9)
  assert.equal(calculateShiftHours({...shift, breakMinutes:0}, shift.company), 10)
  assert.equal(calculateShiftHours({...shift, breakMinutes:null}, shift.company), 9.25)
  assert.equal(calculateShiftHours({...shift, company:'DB Sicherheit'}, 'DB Sicherheit'), 10)
})

test('Pausengrenzen sind bei B&O und eigenen Firmen identisch, DB bleibt ohne Pause', () => {
  for (const company of ['B&O Service', 'Musterteam']) {
    for (const [minutes, expected] of [[360,0],[361,30],[540,30],[541,45]]) {
      assert.equal(suggestedBreakMinutes(company, minutes), expected)
    }
  }
  assert.equal(suggestedBreakMinutes('DB Sicherheit', 600), 0)
})
