import { CalendarDays } from 'lucide-react'
import { OTHER_COMPANY } from '../../company-utils.js'
import { wholeVacationDays } from '../../summary-utils.js'
import WorkTimeSettings from '../WorkTimeSettings.jsx'

export default function WorkSection({ form, history, maxPreTaken, update }) {
  return (
    <section className="settings-page" aria-labelledby="arbeitszeit-heading">
      <header className="settings-heading"><small>Planungsgrundlage</small><h3 id="arbeitszeit-heading">Arbeitszeit & Urlaub</h3><p>PlanSync berechnet daraus Sollstunden und Urlaubsstand.</p></header>
      {form.company === OTHER_COMPANY ? (
        <div className="settings-card">
          <WorkTimeSettings enabled={form.modelEnabled} history={history} onChange={(rule) => update({ rule })} onEnabledChange={(modelEnabled) => update({ modelEnabled })} rule={form.rule} />
        </div>
      ) : (
        <div className="settings-card field-row">
          <label className="field"><span>Wochenstunden</span><input min="1" onChange={(event) => update({ weeklyHours: event.target.value })} step="0.5" type="number" value={form.weeklyHours} /></label>
          <label className="field"><span>Arbeitstage</span><input max="6" min="1" onChange={(event) => update({ workingDaysPerWeek: event.target.value })} step="1" type="number" value={form.workingDaysPerWeek} /></label>
        </div>
      )}
      <div className="settings-card">
        <div className="card-heading"><CalendarDays aria-hidden="true" size={18} /><span><strong>Urlaub</strong><small>Anspruch und bereits verwendete Tage.</small></span></div>
        <div className="field-row">
          <label className="field"><span>Jahresanspruch</span><input min="0" onChange={(event) => update({ vacationDaysAnnual: event.target.value })} step="1" type="number" value={form.vacationDaysAnnual} /></label>
          <label className="field"><span>Rest aus Vorjahr</span><input min="0" onChange={(event) => update({ vacationDaysCarryover: event.target.value })} step="1" type="number" value={form.vacationDaysCarryover} /></label>
        </div>
        <label className="field">
          <span>Bereits vor PlanSync genommen</span>
          <input max={maxPreTaken} min="0" onChange={(event) => update({ vacationDaysTakenBeforePlanSync: String(wholeVacationDays(event.target.value, 0, maxPreTaken)) })} step="1" type="number" value={form.vacationDaysTakenBeforePlanSync} />
        </label>
        <small>Nur vor dem ersten gespeicherten Dienstplan: maximal {wholeVacationDays(maxPreTaken)} Tage. Urlaub aus dem Dienstplan wird automatisch addiert.</small>
      </div>
    </section>
  )
}
