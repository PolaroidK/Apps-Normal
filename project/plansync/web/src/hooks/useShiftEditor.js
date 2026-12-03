import { absenceHours, vacationDates } from '../work-time-utils.js'
import { isFlexibleCompany } from '../company-utils.js'
import { useEffect, useMemo, useState } from 'react'
import { deleteShifts, replaceShift, saveShifts } from '../data/scheduleRepository.js'
import { formatTime, keyFromEpoch, selectedDateRangeLabel } from '../date-utils.js'
import { errorMessage } from '../error-utils.js'
import { buildShiftRecord, dateKeysInRange, isValidTimeValue, newShiftDocumentId, shiftDurationMinutes, shiftInputError, shiftsReplacedBy, suggestedBreakMinutes, supportsBreak } from '../schedule-utils.js'
import { isAbsenceType } from '../shift-config.js'
import { shiftDisplayLabel } from '../summary-utils.js'

/**
 * Zustand und Aktionen des Schicht-Editors. Gespeichert wird ausschließlich
 * über die Datenschicht; Rückmeldungen gehen über `notify(text, tone)`.
 */
export default function useShiftEditor({
  authUser,
  company,
  currentUserDisplayName,
  groupId,
  notify,
  profile,
  shiftOptions,
  shifts,
  vacationSummary,
}) {
  const [selectedDates, setSelectedDates] = useState(() => new Set())
  const [selectedOption, setSelectedOption] = useState('')
  const [startTime, setStartTime] = useState('')
  const [endTime, setEndTime] = useState('')
  const [customLabel, setCustomLabel] = useState('')
  const [emergencyDuty, setEmergencyDuty] = useState(false)
  const [homeOffice, setHomeOffice] = useState(false)
  const [note, setNote] = useState('')
  const [breakInput, setBreakInput] = useState('0')
  const [breakManual, setBreakManual] = useState(false)
  const [contextMenu, setContextMenu] = useState(null)
  const [busy, setBusy] = useState(false)
  const [editingShift, setEditingShift] = useState(null)
  const [range, setRange] = useState({ from: '', to: '', skipWeekends: false })
  const flexible = isFlexibleCompany(company)

  const selectedShiftOption = shiftOptions.find((option) => option.id === selectedOption) || null
  const selectedType = selectedShiftOption?.type || null
  const absence = isAbsenceType(selectedType)
  const selectedTimesValid = Boolean(selectedShiftOption) && (absence || (isValidTimeValue(startTime) && isValidTimeValue(endTime)))
  const durationMinutes = selectedTimesValid ? shiftDurationMinutes(startTime, endTime) : 0
  const breakMinutes = breakManual ? breakInput : String(suggestedBreakMinutes(company, durationMinutes))
  const selectedDateRange = useMemo(() => selectedDateRangeLabel(selectedDates), [selectedDates])

  useEffect(() => {
    if (!contextMenu) return undefined
    const close = () => setContextMenu(null)
    const closeOnEscape = (event) => { if (event.key === 'Escape') close() }
    window.addEventListener('click', close)
    window.addEventListener('scroll', close, true)
    window.addEventListener('keydown', closeOnEscape)
    return () => {
      window.removeEventListener('click', close)
      window.removeEventListener('scroll', close, true)
      window.removeEventListener('keydown', closeOnEscape)
    }
  }, [contextMenu])

  const ownShift = (shift) => Boolean(shift?.path) && shift.userId === authUser.uid

  function setBreakMinutes(value) {
    setBreakInput(value)
    setBreakManual(true)
  }

  /** Setzt alle Eingaben zurück; nach dem Speichern beginnt jeder Eintrag leer. */
  function resetForm() {
    setSelectedOption('')
    setStartTime('')
    setEndTime('')
    setCustomLabel('')
    setEmergencyDuty(false)
    setHomeOffice(false)
    setNote('')
    setBreakInput('0')
    setBreakManual(false)
  }

  function clearSelection() {
    setSelectedDates(new Set())
    setRange({ from: '', to: '', skipWeekends: false })
  }

  /** Übernimmt einen Zeitraum von–bis in die Auswahl (ersetzt die Einzelauswahl). */
  function applyRange(next) {
    const merged = { ...range, ...next }
    setRange(merged)
    const keys = dateKeysInRange(merged.from, merged.to, merged.skipWeekends)
    if (keys.length > 0) setSelectedDates(new Set(keys))
  }

  function toggleDate(key) {
    if (editingShift) {
      notify('Bitte die Änderung zuerst speichern oder abbrechen.')
      return
    }
    setRange((current) => ({ ...current, from: '', to: '' }))
    setSelectedDates((current) => {
      const next = new Set(current)
      if (next.has(key)) next.delete(key)
      else next.add(key)
      return next
    })
  }

  function openShiftContextMenu(shift, x, y) {
    if (!ownShift(shift)) return
    // Das Menü wächst mit der Grundschrift (14 × 8,25 rem).
    const rem = parseFloat(getComputedStyle(document.documentElement).fontSize) || 16
    const menuWidth = 14 * rem
    const menuHeight = 8.25 * rem
    const safeX = Math.max(8, Math.min(x, window.innerWidth - menuWidth - 8))
    const safeY = Math.max(8, Math.min(y, window.innerHeight - menuHeight - 8))
    setContextMenu({ shift, x: safeX, y: safeY })
  }

  function selectOption(id) {
    const option = shiftOptions.find((item) => item.id === id)
    setSelectedOption(id)
    if (!option) return
    // Abwesenheiten tragen weder Pause noch Homeoffice.
    if (isAbsenceType(option.type)) {
      setHomeOffice(false)
      setBreakManual(false)
    }
    if (option.breakMinutes != null) {
      setBreakInput(String(option.breakMinutes))
      setBreakManual(option.breakManual ?? true)
    }
    setStartTime(option.start)
    setEndTime(option.end)
    setCustomLabel(option.defaultLabel)
    setEmergencyDuty(option.type === 'EMERGENCY')
  }

  function loadShift(shift) {
    if (!ownShift(shift) || busy) return false
    setEditingShift(shift)
    const matchingOption = shift.type === 'CUSTOM'
      ? (shift.additionalShift === true ? shiftOptions.find((option) => option.id === 'ADDITIONAL') : null)
        || shiftOptions.find((option) => option.type === 'CUSTOM' && option.defaultLabel === shift.customLabel)
        || shiftOptions.find((option) => option.type === 'CUSTOM')
      : shiftOptions.find((option) => option.type === shift.type)
    setSelectedOption(matchingOption?.id || '')
    setStartTime(formatTime(shift.startTimeEpoch))
    setEndTime(formatTime(shift.endTimeEpoch))
    setBreakInput(String(shift.breakMinutes ?? 0))
    setBreakManual(shift.breakManual ?? (shift.breakMinutes != null))
    setCustomLabel(shift.type === 'CUSTOM' || flexible ? shift.customLabel || matchingOption?.defaultLabel || '' : '')
    setEmergencyDuty(Boolean(shift.emergencyDuty))
    setHomeOffice(Boolean(shift.homeOffice))
    setNote(shift.note || '')
    setSelectedDates(new Set([keyFromEpoch(shift.startTimeEpoch)]))
    setContextMenu(null)
    notify('')
    return true
  }

  function cancelEditing() {
    setEditingShift(null)
    clearSelection()
    resetForm()
  }

  const recordFor = (dateKey, id, notificationBatchId) => buildShiftRecord({
    breakManual, breakMinutes, company, customLabel, dateKey, displayName: currentUserDisplayName, emergencyDuty, endTime,
    groupId, homeOffice, id, note, notificationBatchId, optionId: selectedOption, startTime, type: selectedType, uid: authUser.uid,
  })
  const inputError = () => shiftInputError({ company, customLabel, breakMinutes, endTime, startTime, type: selectedType })

  async function run(action, success) {
    setBusy(true)
    notify('')
    try {
      await action()
      if (success) notify(success, 'success')
      return true
    } catch (error) {
      notify(errorMessage(error), 'error')
      return false
    } finally {
      setBusy(false)
      setContextMenu(null)
    }
  }

  async function deleteShift(shift) {
    if (!ownShift(shift)) {
      setContextMenu(null)
      return false
    }
    if (!window.confirm(`Schicht „${shiftDisplayLabel(shift)}“ wirklich löschen?`)) {
      setContextMenu(null)
      return false
    }
    const deleted = await run(() => deleteShifts([shift.path]), 'Schicht gelöscht.')
    if (deleted && editingShift?.path === shift.path) cancelEditing()
    return deleted
  }

  async function overwriteShift(shift) {
    if (!ownShift(shift) || !profile || !groupId) {
      setContextMenu(null)
      return false
    }
    const problem = inputError()
    if (problem) {
      notify(problem, 'error')
      setContextMenu(null)
      return false
    }
    const record = recordFor(keyFromEpoch(shift.startTimeEpoch), shift.id ?? shift.docId, crypto.randomUUID())
    return run(() => replaceShift(shift.path, record), 'Schicht überschrieben.')
  }

  function vacationExceeded() {
    if (selectedType !== 'VACATION') return false
    const selectedKeys = Array.from(selectedDates)
    for (const year of new Set(selectedKeys.map((key) => Number(key.slice(0, 4))))) {
      const existing = vacationDates(shifts, authUser.uid, year, profile)
      selectedKeys.filter((key) => Number(key.slice(0, 4)) === year && absenceHours(profile, new Date(`${key}T12:00:00`)) > 0).forEach((key) => existing.add(key))
      const taken = year === new Date().getFullYear() ? vacationSummary.takenBeforePlanSync : 0
      if (taken + existing.size > vacationSummary.totalAvailable) return true
    }
    return false
  }

  async function saveSelected() {
    if (!profile || !groupId || selectedDates.size === 0 || !selectedShiftOption) return false
    if (editingShift && !ownShift(editingShift)) return false
    const problem = inputError()
    if (problem) {
      notify(problem, 'error')
      return false
    }
    if (vacationExceeded()) {
      notify('Urlaub überschreitet dein verfügbares Kontingent.', 'error')
      return false
    }
    const notificationBatchId = crypto.randomUUID()
    const entries = Array.from(selectedDates).map((key) => {
      const id = editingShift?.id || crypto.randomUUID()
      const record = recordFor(key, id, notificationBatchId)
      return editingShift
        ? { existingPath: editingShift.path, record }
        : { documentId: newShiftDocumentId(key, selectedType, id), record }
    })
    const wasEditing = Boolean(editingShift)
    // Vorhandene Tageseinträge würden still ersetzt; das wird vorher bestätigt.
    if (!wasEditing) {
      const replaced = shiftsReplacedBy(shifts, authUser.uid, selectedDates, selectedType)
      if (replaced.length > 0) {
        const days = replaced.map((shift) => shift.docId.slice(8, 10).replace(/^0/, '') + '.').join(', ')
        const text = replaced.length === 1
          ? `Am ${days} gibt es bereits „${shiftDisplayLabel(replaced[0])}“. Durch „${shiftDisplayLabel({ ...replaced[0], type: selectedType, customLabel })}“ ersetzen?`
          : `An ${replaced.length} Tagen (${days}) gibt es bereits Schichten. Alle durch die neue Eingabe ersetzen?`
        if (!window.confirm(text)) return false
      }
    }
    const saved = await run(() => saveShifts({ uid: authUser.uid, groupId, displayName: currentUserDisplayName, company, entries }), wasEditing ? 'Schicht geändert.' : `${entries.length === 1 ? 'Schicht' : `${entries.length} Schichten`} gespeichert.`)
    if (saved) {
      setEditingShift(null)
      clearSelection()
      resetForm()
    }
    return saved
  }

  async function clearSelected() {
    if (editingShift) return deleteShift(editingShift)
    if (!groupId || selectedDates.size === 0) return false
    const selectedKeys = new Set(selectedDates)
    const ownSelectedShifts = shifts.filter((shift) => ownShift(shift) && selectedKeys.has(keyFromEpoch(shift.startTimeEpoch)))
    // Ohne eigene Einträge gibt es nichts zu löschen; die Regeln würden das
    // Löschen nicht vorhandener Dokumente ohnehin ablehnen.
    if (ownSelectedShifts.length === 0) {
      notify('An den ausgewählten Tagen gibt es keine eigenen Schichten.')
      return false
    }
    const count = ownSelectedShifts.length
    if (!window.confirm(`${count} ${count === 1 ? 'Schicht' : 'Schichten'} wirklich löschen?`)) return false
    const cleared = await run(() => deleteShifts(ownSelectedShifts.map((shift) => shift.path)), `${count === 1 ? 'Schicht' : `${count} Schichten`} gelöscht.`)
    if (cleared) clearSelection()
    return cleared
  }

  const ownSelectedCount = shifts.filter((shift) => ownShift(shift) && selectedDates.has(keyFromEpoch(shift.startTimeEpoch))).length

  return {
    form: {
      absence,
      breakManual,
      breakMinutes,
      customLabel,
      endTime,
      homeOffice,
      note,
      selectedOption,
      selectedShiftOption,
      selectedTimesValid,
      selectedType,
      showBreak: supportsBreak(company, selectedType),
      startTime,
    },
    range,
    applyRange,
    ownSelectedCount,
    setForm: {
      breakMinutes: setBreakMinutes,
      resetBreak: () => setBreakManual(false),
      customLabel: setCustomLabel,
      endTime: setEndTime,
      homeOffice: setHomeOffice,
      note: setNote,
      option: selectOption,
      startTime: setStartTime,
    },
    busy,
    cancelEditing,
    clearSelected,
    closeContextMenu: () => setContextMenu(null),
    contextMenu,
    deleteShift,
    editingShift,
    loadShift,
    openShiftContextMenu,
    overwriteShift,
    saveSelected,
    selectedDateRange,
    selectedDates,
    toggleDate,
  }
}
