import { STATES, monthKey, monthlyTarget } from '../work-time-utils.js'

export default function WorkTimeSettings({ rule, onChange, enabled, onEnabledChange, history }) {
  const update = (fields) => onChange({...rule,...fields})
  const regional = rule.state==='Bayern' ? [['ASSUMPTION','Mariä Himmelfahrt in meiner Gemeinde'],['AUGSBURG','Augsburger Friedensfest']] : ['Sachsen','Thüringen'].includes(rule.state) ? [['CORPUS','Fronleichnam in meiner Gemeinde']] : []
  return <section className="panel-block work-time-settings">
    <h3>Meine Firma & Arbeitszeit</h3>
    {history.length===0 && <small>Bisheriges Modell: Wochenstunden im Monatsdurchschnitt. Ein neues Modell wird erst beim Speichern aktiviert.</small>}
    {history.filter(r=>r.mode!=='LEGACY').map(r=><small key={r.effectiveFrom}>Ab {r.effectiveFrom}: {r.mode==='WEEKLY'?`${r.weeklyHours} Std./Woche`:`${r.monthlyHours} Std./Monat`}</small>)}
    <label className="check-row"><input type="checkbox" checked={enabled} onChange={e=>onEnabledChange(e.target.checked)}/>Arbeitszeitmodell ändern</label>
    {enabled && <>
      <label>Arbeitszeitmodell<select value={rule.mode} onChange={e=>update({mode:e.target.value})}><option value="WEEKLY">Feste Wochenarbeitszeit</option><option value="MONTHLY">Festes Monatssoll</option></select></label>
      <label>Gültig ab<input type="month" required min={monthKey(new Date())} value={rule.effectiveFrom} onChange={e=>update({effectiveFrom:e.target.value})}/></label>
      <small>Frühere Monate behalten ihr Modell. Ein geplantes Modell für denselben Monat wird ersetzt.</small>
      {rule.mode==='WEEKLY' ? <>
        <label>Wochenstunden<input required type="number" min="0.5" max="168" step="0.5" value={rule.weeklyHours} onChange={e=>update({weeklyHours:Number(e.target.value)})}/></label>
        <span>Regelmäßige Arbeitstage · gleich lange Tage</span>
        <div className="weekday-choice">{['Mo','Di','Mi','Do','Fr','Sa','So'].map((label,i)=><button key={label} type="button" aria-pressed={rule.workingDays.includes(i+1)} className={rule.workingDays.includes(i+1)?'chip active':'chip'} onClick={()=>update({workingDays:rule.workingDays.includes(i+1)?rule.workingDays.filter(d=>d!==i+1):[...rule.workingDays,i+1].sort()})}>{label}</button>)}</div>
        <label>Bundesland<select value={rule.state} onChange={e=>update({state:e.target.value,regionalHolidays:[]})}>{STATES.map(s=><option key={s}>{s}</option>)}</select></label>
        <label className="check-row"><input type="checkbox" checked={rule.holidaysReduceTarget} onChange={e=>update({holidaysReduceTarget:e.target.checked})}/>Feiertage zählen nicht als Arbeitstage</label>
        {rule.holidaysReduceTarget && regional.map(([id,label])=><label className="check-row" key={id}><input type="checkbox" checked={rule.regionalHolidays.includes(id)} onChange={e=>update({regionalHolidays:e.target.checked?[...rule.regionalHolidays,id]:rule.regionalHolidays.filter(h=>h!==id)})}/>{label}</label>)}
      </> : <>
        <label>Monatssoll in Stunden<input required type="number" min="0.5" max="744" step="0.5" value={rule.monthlyHours} onChange={e=>update({monthlyHours:Number(e.target.value)})}/></label>
        <label>Stunden je Urlaubs-/Kranktag<input required type="number" min="0.5" max="24" step="0.5" value={rule.absenceHours} onChange={e=>update({absenceHours:Number(e.target.value)})}/></label>
        <small>Bei wechselnden Dienstplänen Abwesenheiten nur für vorgesehene Arbeitstage eintragen. Feiertage verändern das feste Monatssoll nicht.</small>
      </>}
      {rule.workingDays.length>0 && /^\d{4}-\d{2}$/.test(rule.effectiveFrom) && <strong>Vorschau {rule.effectiveFrom}: {monthlyTarget({workTimeRules:[rule]},new Date(`${rule.effectiveFrom}-01T12:00:00`)).toLocaleString('de-DE')} Sollstunden</strong>}
    </>}
  </section>
}
