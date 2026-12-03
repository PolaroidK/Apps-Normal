import { useState } from 'react'
import { CalendarDays, LogOut, Palette, Save, UserRound, Watch, X } from 'lucide-react'
import { DEFAULT_THEME } from '../../app-config.js'
import { prepareCompanyLogo } from '../../company-logo-utils.js'
import { DEFAULT_COMPANY, OTHER_COMPANY, isFlexibleCompany, isValidCustomCompany } from '../../company-utils.js'
import { errorMessage } from '../../error-utils.js'
import { accruedVacationLimit, wholeVacationDays } from '../../summary-utils.js'
import { monthKey, ruleForDate, validateRule } from '../../work-time-utils.js'
import Dialog from '../Dialog.jsx'
import { Notice } from '../NoticeBar.jsx'
import AppearanceSection from './AppearanceSection.jsx'
import ProfileSection from './ProfileSection.jsx'
import SyncSection from './SyncSection.jsx'
import WorkSection from './WorkSection.jsx'

const SECTIONS = [
  ['profile', UserRound, 'Profil', 'Name und Unternehmen'],
  ['work', CalendarDays, 'Arbeitszeit', 'Sollzeit und Urlaub'],
  ['appearance', Palette, 'Darstellung', 'Hell, Dunkel und Farbe'],
  ['sync', Watch, 'Sync & Geräte', 'Partner und Wear OS'],
]

function initialForm(profile) {
  const savedCompany = profile?.company || DEFAULT_COMPANY
  const currentRule = ruleForDate(profile, new Date())
  return {
    name: profile?.name || '',
    company: isFlexibleCompany(savedCompany) ? OTHER_COMPANY : savedCompany,
    customCompany: isFlexibleCompany(savedCompany) ? savedCompany : '',
    themeColor: profile?.themeColor || DEFAULT_THEME,
    isDarkMode: profile?.isDarkMode ?? null,
    weeklyHours: String(profile?.weeklyHours ?? 40),
    workingDaysPerWeek: String(profile?.workingDaysPerWeek ?? 5),
    vacationDaysAnnual: String(wholeVacationDays(profile?.vacationDaysAnnual ?? 30)),
    vacationDaysCarryover: String(wholeVacationDays(profile?.vacationDaysCarryover ?? 0)),
    vacationDaysTakenBeforePlanSync: String(wholeVacationDays(profile?.vacationDaysTakenBeforePlanSync ?? 0)),
    modelEnabled: false,
    rule: { ...currentRule, effectiveFrom: monthKey(new Date()), mode: currentRule.mode === 'MONTHLY' ? 'MONTHLY' : 'WEEKLY' },
    logo: profile?.companyLogo || '',
  }
}

export default function ProfileDialog({ account, authEmail, incomingRequest, isLinked, notice, onClose, onPreview, onSaved, partnerLabel, profile, syncCode, vacationSummary }) {
  const [form, setForm] = useState(() => initialForm(profile))
  const [section, setSection] = useState('profile')
  const [logoBusy, setLogoBusy] = useState(false)
  const [formError, setFormError] = useState('')
  const update = (patch) => setForm((current) => ({ ...current, ...patch }))
  const maxPreTaken = Math.min(
    vacationSummary.maxPreTaken,
    accruedVacationLimit(wholeVacationDays(form.vacationDaysAnnual), wholeVacationDays(form.vacationDaysCarryover), vacationSummary.prePlanSyncUntil),
  )

  async function chooseLogo(event) {
    const file = event.target.files?.[0]
    if (!file) return
    setLogoBusy(true)
    setFormError('')
    try {
      update({ logo: await prepareCompanyLogo(file) })
    } catch (error) {
      setFormError(errorMessage(error, 'Das Bild konnte nicht verwendet werden.'))
    } finally {
      setLogoBusy(false)
      event.target.value = ''
    }
  }

  async function submit(event) {
    event.preventDefault()
    const custom = form.company === OTHER_COMPANY
    if (custom && !isValidCustomCompany(form.customCompany)) {
      setSection('profile')
      setFormError('Bitte im Bereich Profil einen gültigen Firmennamen eingeben.')
      return
    }
    const workTimeRule = custom && form.modelEnabled ? { ...form.rule, company: form.customCompany.trim() } : null
    if (workTimeRule && !validateRule(workTimeRule)) {
      setSection('work')
      setFormError('Bitte das Arbeitszeitmodell vollständig und gültig ausfüllen.')
      return
    }
    setFormError('')
    const saved = await account.saveProfile({
      workTimeRule,
      companyLogo: form.logo,
      state: form.rule.state,
      company: custom ? form.customCompany.trim() : form.company,
      name: form.name,
      themeColor: form.themeColor,
      // Nur bei einer Änderung schreiben; das Feld teilt sich die Web-App mit Android.
      ...(form.isDarkMode !== (profile?.isDarkMode ?? null) ? { isDarkMode: form.isDarkMode } : {}),
      vacationDaysAnnual: form.vacationDaysAnnual,
      vacationDaysCarryover: form.vacationDaysCarryover,
      vacationDaysTakenBeforePlanSync: form.vacationDaysTakenBeforePlanSync,
      weeklyHours: form.weeklyHours,
      workingDaysPerWeek: form.workingDaysPerWeek,
    })
    if (saved) onSaved()
  }

  return (
    <Dialog as="form" className="profile-dialog" labelledBy="profile-dialog-title" onClose={onClose} onSubmit={submit}>
      <header className="dialog-header">
        <span className="dialog-avatar" aria-hidden="true"><UserRound size={22} /></span>
        <span className="dialog-title"><small>Profil & Sync</small><h2 id="profile-dialog-title">{profile?.name || authEmail}</h2></span>
        <button aria-label="Profil schließen" className="icon-button" onClick={onClose} type="button"><X size={20} /></button>
      </header>

      <div className="profile-layout">
        <nav aria-label="Profilbereiche" className="profile-nav">
          {SECTIONS.map(([id, Icon, label, description]) => (
            <button aria-current={section === id ? 'true' : undefined} key={id} onClick={() => setSection(id)} type="button">
              <Icon aria-hidden="true" size={18} />
              <span><strong>{label}</strong><small>{description}</small></span>
            </button>
          ))}
        </nav>
        <div className="profile-content">
          {section === 'profile' && <ProfileSection authEmail={authEmail} form={form} logoBusy={logoBusy} onChooseLogo={chooseLogo} update={update} />}
          {section === 'work' && <WorkSection form={form} history={profile?.workTimeRules || []} maxPreTaken={maxPreTaken} update={update} />}
          {section === 'appearance' && <AppearanceSection form={form} onPreview={onPreview} update={update} />}
          {section === 'sync' && <SyncSection account={account} incomingRequest={incomingRequest} isLinked={isLinked} onRequestSent={onSaved} partnerLabel={partnerLabel} syncCode={syncCode} wearLinked={profile?.wearLinked === true} />}
        </div>
      </div>

      {formError ? <Notice text={formError} tone="error" /> : notice?.text && <Notice text={notice.text} tone={notice.tone} />}
      <footer className="dialog-footer">
        <button className="button button-ghost" onClick={account.signOut} type="button"><LogOut aria-hidden="true" size={17} />Abmelden</button>
        <span className="dialog-footer-actions">
          <button className="button button-secondary" onClick={onClose} type="button">Abbrechen</button>
          <button className="button button-primary" disabled={account.busy || logoBusy} type="submit"><Save aria-hidden="true" size={17} />{account.busy ? 'Speichert …' : 'Speichern'}</button>
        </span>
      </footer>
    </Dialog>
  )
}
