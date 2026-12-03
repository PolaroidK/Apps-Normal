import { CalendarCheck2, Clock3, HandCoins, Settings2, Umbrella } from 'lucide-react'
import { companyRules } from '../company-utils.js'
import { formatHours, wholeVacationDays } from '../summary-utils.js'
import CompanyLogo from './CompanyLogo.jsx'
import Brand from './Brand.jsx'

function StatTile({ icon: Icon, label, value, detail }) {
  return (
    <div className="stat-tile">
      <Icon aria-hidden="true" className="stat-icon" size={20} />
      <span className="stat-label">{label}</span>
      <strong className="stat-value">{value}</strong>
      {detail && <small className="stat-detail">{detail}</small>}
    </div>
  )
}

/** Marke, Profilzugang und Kennzahlen des angezeigten Monats. */
export default function DashboardHeader({ company, companyLogo, displayName, monthSummary, onOpenProfile, vacationSummary }) {
  const showAdditional = companyRules(company).additionalShifts
  return (
    <header className="dashboard-header">
      <Brand />

      <section aria-label="Überblick" className={`stats ${showAdditional ? 'has-additional' : ''}`}>
        <button aria-label={`Profil und Einstellungen für ${displayName} öffnen`} className="profile-entry" onClick={onOpenProfile} type="button">
          <CompanyLogo className="profile-entry-logo" company={company} logoData={companyLogo} />
          <span className="profile-entry-text"><strong>{displayName}</strong><small>Profil &amp; Sync</small></span>
          <Settings2 aria-hidden="true" className="profile-entry-icon" size={18} />
        </button>
        <StatTile icon={CalendarCheck2} label="Dieser Monat" value={`${monthSummary.ownCount} ${monthSummary.ownCount === 1 ? 'Schicht' : 'Schichten'}`} />
        <StatTile
          detail={monthSummary.plannedHours > monthSummary.workedHours ? `Geplant: ${formatHours(monthSummary.plannedHours)} Std.` : ''}
          icon={Clock3}
          label="Stunden"
          value={`${formatHours(monthSummary.workedHours)} / ${formatHours(monthSummary.targetHours)}`}
        />
        {showAdditional && (
          <StatTile detail={`${formatHours(monthSummary.additionalHours)} Std. extra`} icon={HandCoins} label="Zusatz" value={`${monthSummary.additionalCount} ${monthSummary.additionalCount === 1 ? 'Schicht' : 'Schichten'}`} />
        )}
        <StatTile
          detail={`${wholeVacationDays(vacationSummary.used)} / ${wholeVacationDays(vacationSummary.totalAvailable)} genommen`}
          icon={Umbrella}
          label={`Urlaub ${vacationSummary.year}`}
          value={`${wholeVacationDays(vacationSummary.remaining)} Tage übrig`}
        />
      </section>
    </header>
  )
}
