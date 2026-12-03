import { useCallback, useMemo, useState } from 'react'
import { Plus } from 'lucide-react'
import { CompanyLogoContext } from './company-logo-context.js'
import { DEFAULT_COMPANY } from './company-utils.js'
import { DEFAULT_THEME, THEME_OPTIONS } from './app-config.js'
import { shiftOptionsForCompany } from './shift-config.js'
import { buildMonthDays, keyFromEpoch } from './date-utils.js'
import { calculateMonthSummary, calculateVacationSummary, calculateYearlySummaries } from './summary-utils.js'
import { absenceHours } from './work-time-utils.js'
import { errorMessage } from './error-utils.js'
import AppFooter from './components/AppFooter.jsx'
import CalendarView from './components/CalendarView.jsx'
import DashboardHeader from './components/DashboardHeader.jsx'
import ExportDialog from './components/ExportDialog.jsx'
import NoticeBar from './components/NoticeBar.jsx'
import PartnerRequestBanner from './components/PartnerRequestBanner.jsx'
import ProfileDialog from './components/profile/ProfileDialog.jsx'
import ScheduleDrawer from './components/ScheduleDrawer.jsx'
import ShiftContextMenu from './components/ShiftContextMenu.jsx'
import useAccountActions from './hooks/useAccountActions.js'
import useColorScheme from './hooks/useColorScheme.js'
import useMinuteClock from './hooks/useMinuteClock.js'
import useNotice from './hooks/useNotice.js'
import usePartnerSync from './hooks/usePartnerSync.js'
import useScheduleData from './hooks/useScheduleData.js'
import useShiftEditor from './hooks/useShiftEditor.js'
import useUnloadGuard from './hooks/useUnloadGuard.js'

/** Composition Root des angemeldeten Bereichs: verbindet Daten, Hooks und Ansichten. */
export default function PlanSyncWorkspace({ authUser }) {
  const [month, setMonth] = useState(() => new Date())
  const [dialog, setDialog] = useState(null)
  const [editorOpen, setEditorOpen] = useState(false)
  const [preview, setPreview] = useState({ themeColor: null, isDarkMode: undefined })
  const [exportName, setExportName] = useState('')
  const nowEpoch = useMinuteClock()
  const [notice, notify] = useNotice()
  const { groupId, members, profile, profileLoaded, shifts, syncError } = useScheduleData(authUser)
  const incomingRequest = usePartnerSync(authUser.uid, notify)

  const displayName = profile?.name || profile?.displayName || authUser.email || 'Ich'
  const company = profile?.company || DEFAULT_COMPANY
  const themeKey = preview.themeColor || profile?.themeColor
  const theme = THEME_OPTIONS[themeKey] || THEME_OPTIONS[DEFAULT_THEME]
  useColorScheme(preview.isDarkMode !== undefined ? preview.isDarkMode : profile?.isDarkMode ?? null)

  const shiftOptions = useMemo(() => shiftOptionsForCompany(company, shifts, authUser.uid), [company, shifts, authUser.uid])
  const days = useMemo(() => buildMonthDays(month), [month])
  const shiftsByDate = useMemo(() => {
    const result = new Map()
    shifts.forEach((shift) => {
      const key = keyFromEpoch(shift.startTimeEpoch) || shift.docId
      if (!result.has(key)) result.set(key, [])
      result.get(key).push(shift)
    })
    return result
  }, [shifts])
  const monthSummary = useMemo(() => calculateMonthSummary({ authUid: authUser.uid, company, members, month, nowEpoch, profile, shifts }), [authUser.uid, company, members, month, nowEpoch, profile, shifts])
  const vacationSummary = useMemo(() => calculateVacationSummary(profile, shifts, authUser.uid), [authUser.uid, profile, shifts])

  const editor = useShiftEditor({ authUser, company, currentUserDisplayName: displayName, groupId, notify, profile, shiftOptions, shifts, vacationSummary })
  const account = useAccountActions({ authUser, company, displayName, groupId, notify, profile, profileLoaded, vacationSummary })

  useUnloadGuard(editor.busy || account.busy)

  const { cancelEditing } = editor
  const closeEditor = useCallback(() => {
    cancelEditing()
    setEditorOpen(false)
  }, [cancelEditing])

  const openDialog = (name) => {
    notify('')
    if (name === 'export') setExportName(profile?.name || displayName)
    setDialog(name)
  }
  const closeProfile = () => {
    setPreview({ themeColor: null, isDarkMode: undefined })
    setDialog(null)
  }

  // Nach erfolgreichem Speichern oder Löschen schließt der Editor.
  const drawerEditor = {
    ...editor,
    saveSelected: async () => { if (await editor.saveSelected()) setEditorOpen(false) },
    clearSelected: async () => { if (await editor.clearSelected()) setEditorOpen(false) },
  }

  // Beim Öffnen gehört eine ältere Rückmeldung nicht in den Editor.
  const openEditor = () => {
    if (!editorOpen) notify('')
    setEditorOpen(true)
  }
  const handleToggleDate = (key) => {
    if (!editorOpen) notify('')
    editor.toggleDate(key)
    if (!editor.editingShift) setEditorOpen(true)
  }
  const handleEditShift = (shift) => {
    if (editor.loadShift(shift)) setEditorOpen(true)
  }

  async function exportPdf(kind) {
    setDialog(null)
    try {
      await createPdf(kind)
    } catch (error) {
      notify(errorMessage(error, 'Das PDF konnte nicht erstellt werden. Bitte versuche es erneut.'), 'error')
    }
  }

  async function createPdf(kind) {
    const pdf = await import('./pdf-export.js')
    const name = exportName || displayName
    if (kind === 'month') {
      await pdf.exportMonthPdf({
        accent: theme.accent, authUid: authUser.uid, company, days, displayName: name, month, monthSummary,
        profileDailyHours: absenceHours(profile, month), profile, companyLogo: profile?.companyLogo, shiftsByDate, vacationSummary,
      })
    } else {
      const year = month.getFullYear()
      await pdf.exportYearPdf({
        accent: theme.accent, company, displayName: name, vacationSummary, year, companyLogo: profile?.companyLogo,
        yearlySummaries: calculateYearlySummaries({ authUid: authUser.uid, company, nowEpoch, profile, shifts, year }),
      })
    }
  }

  const selectedCount = editor.selectedDates.size
  const planLabel = selectedCount > 0 ? `${selectedCount} ${selectedCount === 1 ? 'Tag' : 'Tage'} planen` : 'Schicht planen'
  const syncCode = profile?.syncCode || profile?.mySyncCode || profile?.code || ''
  // Verbunden ist, wer in einer fremden Gruppe liegt oder in der eigenen Gruppe
  // einen weiteren Mitgliedseintrag hat (nach dem Annehmen einer Anfrage).
  const isLinked = Boolean(profile?.syncGroupId) && (profile.syncGroupId !== authUser.uid || members.some((member) => member.id !== authUser.uid))

  return (
    <CompanyLogoContext.Provider value={{ [company]: profile?.companyLogo }}>
      <main
        className={`app-shell ${editorOpen ? 'editor-open' : ''}`}
        style={{ '--accent': theme.accent, '--accent-strong': theme.accent2, '--accent-soft': theme.soft }}
      >
        <DashboardHeader
          company={company}
          companyLogo={profile?.companyLogo}
          displayName={displayName}
          monthSummary={monthSummary}
          onOpenProfile={() => openDialog('profile')}
          vacationSummary={vacationSummary}
        />

        {incomingRequest && (
          <PartnerRequestBanner
            busy={account.busy}
            onAccept={() => account.acceptPartner(incomingRequest)}
            onDecline={account.declinePartner}
            request={incomingRequest}
          />
        )}
        <NoticeBar error={syncError} notice={editorOpen || dialog ? null : notice} />

        <CalendarView
          authUid={authUser.uid}
          days={days}
          displayName={displayName}
          members={members}
          month={month}
          onEditShift={handleEditShift}
          onExport={() => openDialog('export')}
          onMonthChange={setMonth}
          onOpenEditor={openEditor}
          onOpenShiftMenu={editor.openShiftContextMenu}
          onToggleDate={handleToggleDate}
          planLabel={planLabel}
          selectedDates={editor.selectedDates}
          shiftsByDate={shiftsByDate}
        />

        {!editorOpen && (
          <button className="fab" onClick={openEditor} type="button">
            <Plus aria-hidden="true" size={22} />
            <span className="fab-label">{planLabel}</span>
          </button>
        )}

        {editorOpen && (
          <ScheduleDrawer
            company={company}
            editor={drawerEditor}
            notice={notice}
            onClose={closeEditor}
            onExport={() => openDialog('export')}
            onHide={() => setEditorOpen(false)}
            shiftOptions={shiftOptions}
          />
        )}

        <AppFooter />

        {editor.contextMenu && (
          <ShiftContextMenu
            menu={editor.contextMenu}
            onClose={editor.closeContextMenu}
            onDelete={editor.deleteShift}
            onEdit={handleEditShift}
            onOverwrite={editor.overwriteShift}
          />
        )}

        {dialog === 'profile' && (
          <ProfileDialog
            account={account}
            authEmail={authUser.email}
            incomingRequest={incomingRequest}
            isLinked={isLinked}
            notice={notice}
            onClose={closeProfile}
            onPreview={(patch) => setPreview((current) => ({ ...current, ...patch }))}
            onSaved={closeProfile}
            partnerLabel={monthSummary.partnerLabel}
            profile={profile}
            syncCode={syncCode}
            vacationSummary={vacationSummary}
          />
        )}

        {dialog === 'export' && (
          <ExportDialog
            monthLabel={month.toLocaleDateString('de-DE', { month: 'long', year: 'numeric' })}
            name={exportName}
            onClose={() => setDialog(null)}
            onExportMonth={() => exportPdf('month')}
            onExportYear={() => exportPdf('year')}
            onNameChange={setExportName}
            year={month.getFullYear()}
          />
        )}
      </main>
    </CompanyLogoContext.Provider>
  )
}
