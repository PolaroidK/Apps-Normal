import { Building2 } from 'lucide-react'
import { COMPANIES, OTHER_COMPANY } from '../../company-utils.js'
import CompanyLogo from '../CompanyLogo.jsx'

export default function ProfileSection({ authEmail, form, logoBusy, onChooseLogo, update }) {
  return (
    <section className="settings-page" aria-labelledby="profil-heading">
      <header className="settings-heading"><small>Persönliche Angaben</small><h3 id="profil-heading">Profil & Unternehmen</h3><p>Diese Angaben erscheinen in eurem gemeinsamen Dienstplan.</p></header>
      <div className="settings-card">
        <label className="field"><span>Dein Name</span><input autoComplete="name" onChange={(event) => update({ name: event.target.value })} type="text" value={form.name} /></label>
        <small>Angemeldet als {authEmail}</small>
      </div>
      <div className="settings-card">
        <div className="card-heading"><Building2 aria-hidden="true" size={18} /><span><strong>Unternehmen</strong><small>Legt die verfügbaren Schichtarten fest.</small></span></div>
        <div className="choice-row" role="group" aria-label="Unternehmen">
          {COMPANIES.map((item) => (
            <button aria-pressed={form.company === item} className="chip" key={item} onClick={() => update({ company: item })} type="button">
              <CompanyLogo className="chip-logo" company={item} />{item}
            </button>
          ))}
        </div>
        {form.company === OTHER_COMPANY && (
          <label className="field"><span>Firmenname</span><input maxLength="60" onChange={(event) => update({ customCompany: event.target.value })} required value={form.customCompany} /></label>
        )}
      </div>
      {form.company === OTHER_COMPANY && (
        <div className="settings-card">
          <div className="card-heading"><CompanyLogo company={form.customCompany} logoData={form.logo} /><span><strong>Firmenlogo</strong><small>Optional im Plankopf und im PDF.</small></span></div>
          <label className="file-field">{form.logo ? 'Logo ersetzen' : 'Logo hochladen'}<input accept="image/png,image/jpeg,image/webp" disabled={logoBusy} onChange={onChooseLogo} type="file" /></label>
          {form.logo && <button className="button button-ghost" onClick={() => update({ logo: '' })} type="button">Logo entfernen</button>}
          <small>{logoBusy ? 'Bild wird vorbereitet …' : 'Ohne Logo erscheint das Firmensymbol.'}</small>
        </div>
      )}
    </section>
  )
}
