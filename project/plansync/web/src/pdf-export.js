import logoBo from './assets/logo-bo.jpg'
import logoDb from './assets/logo-db.jpg'
import planSyncIcon from './assets/plansync-logo.png'
import { DAY_STATUS_TYPES } from './shift-config.js'
import { BO_SERVICE, DB_SECURITY, companyRules, isFlexibleCompany } from './company-utils.js'
import { formatTime, monthTitle } from './date-utils.js'
import { hexToRgb, loadPdfTools } from './pdf-tools.js'
import { profileShiftHours } from './work-time-utils.js'
import { formatHours, shiftDisplayLabel } from './summary-utils.js'

// Logos und Maße der beiden fest hinterlegten Unternehmen im PDF-Kopf.
const PDF_LOGOS = {
  [DB_SECURITY]: { image: logoDb, width: 15.13, height: 10.58 },
  [BO_SERVICE]: { image: logoBo, width: 29.94, height: 11.99 },
}

function addPdfHeader(doc, accentRgb, title) {
  doc.setFillColor(accentRgb[0], accentRgb[1], accentRgb[2])
  doc.rect(0, 0, 210, 28, 'F')
  doc.addImage(planSyncIcon, 'PNG', 184, 3, 22, 22, undefined, 'SLOW')
  doc.setFontSize(22)
  doc.setTextColor(255, 255, 255)
  doc.setFont('helvetica', 'bold')
  doc.text('PlanSync', 181, 14, { align: 'right' })
  doc.setFontSize(9)
  doc.setFont('helvetica', 'normal')
  doc.text('Smart geplant. Echt synchron.', 181, 20, { align: 'right' })
  doc.setFontSize(18)
  doc.setFont('helvetica', 'normal')
  doc.text(title, 14, 18)
}

function addCompanyIdentity(doc, company, name, centerText, y, centerFontSize = 16, logoY = y - 8, customLogo = '') {
  const centerX = doc.internal.pageSize.getWidth() / 2
  doc.setFontSize(16)
  doc.setTextColor(58, 51, 43)
  doc.setFont('helvetica', 'bold')
  doc.text(name, 14, y)
  doc.setFontSize(centerFontSize)
  doc.text(centerText, centerX, y, { align: 'center' })
  doc.setFontSize(16)
  if (isFlexibleCompany(company)) {
    if(customLogo.startsWith('data:image/png;base64,')) {
      const image=doc.getImageProperties(customLogo); const scale=Math.min(25/image.width,12/image.height)
      doc.addImage(customLogo,'PNG',196-image.width*scale,y-18,image.width*scale,image.height*scale)
    }
    doc.setFontSize(10)
    doc.text(doc.splitTextToSize(company, 55), 196, y, { align: 'right' })
    return
  }
  const logo = PDF_LOGOS[company]
  const spacing = 4
  const groupStartX = 196 - (logo.width + spacing + doc.getTextWidth(company))
  doc.addImage(logo.image, 'JPEG', groupStartX, logoY, logo.width, logo.height, undefined, 'SLOW')
  doc.text(company, groupStartX + logo.width + spacing, y)
}

export async function exportMonthPdf({
  accent,
  authUid,
  company,
  days,
  displayName,
  month,
  monthSummary,
  profile,
  companyLogo,
  shiftsByDate,
  vacationSummary,
}) {
  const { autoTable, jsPDF } = await loadPdfTools()
  const doc = new jsPDF()
  const accentRgb = hexToRgb(accent)
  addPdfHeader(doc, accentRgb, 'PlanSync - Arbeitszeitnachweis')
  addCompanyIdentity(doc, company, displayName, monthTitle(month), 45, 20, 37, companyLogo)

  const tableData = days
    .filter((day) => day.inMonth)
    .map((day) => {
      const shift = (shiftsByDate.get(day.key) || []).find((item) => item.userId === authUid)
      return [
        day.date.toLocaleDateString('de-DE', { day: '2-digit', month: '2-digit', year: 'numeric' }),
        day.date.toLocaleDateString('de-DE', { weekday: 'short' }),
        shift ? shiftDisplayLabel(shift) : '-',
        shift && !DAY_STATUS_TYPES.has(shift.type) ? formatTime(shift.startTimeEpoch) : '-',
        shift && !DAY_STATUS_TYPES.has(shift.type) ? formatTime(shift.endTimeEpoch) : '-',
        shift ? profileShiftHours(shift, profile).toFixed(1).replace('.', ',') : '-',
        shift?.note || '',
      ]
    })

  autoTable(doc, {
    startY: 55,
    head: [['Datum', 'Tag', 'Schicht', 'Beginn', 'Ende', 'Std.', 'Notiz']],
    body: tableData,
    theme: 'grid',
    styles: { fontSize: 9 },
    headStyles: { fillColor: accentRgb, textColor: [255, 255, 255] },
  })

  const finalY = doc.lastAutoTable.finalY + 12
  doc.setFontSize(12)
  doc.text('Zusammenfassung', 14, finalY)
  doc.setFontSize(10)
  doc.text(`Soll-Stunden: ${formatHours(monthSummary.targetHours)}`, 14, finalY + 8)
  doc.text(`Geleistet (Ist): ${formatHours(monthSummary.workedHours)}`, 70, finalY + 8)
  doc.text(`Gesamt geplant: ${formatHours(monthSummary.plannedHours)}`, 125, finalY + 8)
  let nextY = finalY + 16
  if (companyRules(company).additionalShifts && monthSummary.additionalCount > 0) {
    doc.text(`Zusatzschichten: ${monthSummary.additionalCount} (${formatHours(monthSummary.additionalHours)} Std.)`, 14, nextY)
    nextY += 8
  }
  doc.text(`Resturlaub ${vacationSummary.year}: ${Math.floor(vacationSummary.remaining)} Tage`, 14, nextY)
  doc.save(`PlanSync_Nachweis_${month.getFullYear()}_${month.getMonth() + 1}.pdf`)
}

export async function exportYearPdf({ accent, companyLogo, company, displayName, vacationSummary, year, yearlySummaries }) {
  const { autoTable, jsPDF } = await loadPdfTools()
  const doc = new jsPDF()
  const accentRgb = hexToRgb(accent)
  addPdfHeader(doc, accentRgb, `PlanSync - Jahresauswertung ${year}`)
  addCompanyIdentity(doc, company, displayName, String(year), 42, 16, 35, companyLogo)

  const tableData = yearlySummaries.map((summary) => {
    const difference = summary.workedHours - summary.targetHours
    return [
      new Intl.DateTimeFormat('de-DE', { month: 'long' }).format(summary.month),
      formatHours(summary.targetHours),
      formatHours(summary.workedHours),
      formatHours(summary.plannedHours),
      `${difference >= 0 ? '+' : ''}${formatHours(difference)}`,
    ]
  })

  autoTable(doc, {
    startY: 50,
    head: [['Monat', 'Soll (h)', 'Ist (h)', 'Geplant (h)', 'Differenz']],
    body: tableData,
    theme: 'grid',
    styles: { fontSize: 9 },
    headStyles: { fillColor: accentRgb, textColor: [255, 255, 255] },
  })

  const finalY = doc.lastAutoTable.finalY + 12
  const totalTarget = yearlySummaries.reduce((sum, summary) => sum + summary.targetHours, 0)
  const totalWorked = yearlySummaries.reduce((sum, summary) => sum + summary.workedHours, 0)
  const totalPlanned = yearlySummaries.reduce((sum, summary) => sum + summary.plannedHours, 0)
  const totalDifference = totalWorked - totalTarget
  doc.setFontSize(12)
  doc.text('Gesamt', 14, finalY)
  doc.setFontSize(10)
  doc.text(`Soll: ${formatHours(totalTarget)} h`, 14, finalY + 8)
  doc.text(`Ist: ${formatHours(totalWorked)} h`, 60, finalY + 8)
  doc.text(`Geplant: ${formatHours(totalPlanned)} h`, 110, finalY + 8)
  doc.text(`Differenz: ${totalDifference >= 0 ? '+' : ''}${formatHours(totalDifference)} h`, 160, finalY + 8)
  const vacationY = finalY + 24
  doc.setFontSize(12)
  doc.text(`Urlaubsübersicht ${year}`, 14, vacationY)
  doc.setFontSize(10)
  doc.text(`Jahresurlaub: ${vacationSummary.annual} Tage`, 14, vacationY + 8)
  doc.text(`Übertrag: ${vacationSummary.carryover} Tage`, 70, vacationY + 8)
  doc.text(`Anspruch: ${vacationSummary.totalAvailable} Tage`, 125, vacationY + 8)
  doc.text(`Genommen/Geplant: ${vacationSummary.used} Tage`, 14, vacationY + 16)
  doc.text(`Resturlaub: ${vacationSummary.remaining} Tage`, 70, vacationY + 16)
  doc.save(`PlanSync_Jahresauswertung_${year}.pdf`)
}
