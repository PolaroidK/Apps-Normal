export const DB_SECURITY = 'DB Sicherheit'
export const BO_SERVICE = 'B&O Service'
export const OTHER_COMPANY = 'Andere Firma'
export const DEFAULT_COMPANY = DB_SECURITY
export const COMPANIES = [DB_SECURITY, BO_SERVICE, OTHER_COMPANY]

/**
 * Fachliche Unterschiede der Unternehmen an genau einer Stelle.
 *
 * Die Werte beschreiben nur, welche Eingaben die Oberfläche anbietet und wie
 * Felder belegt werden. Das gespeicherte Datenformat ist für alle gleich und
 * in project/plansync/docs/DATENFORMAT.md festgelegt.
 */
const COMPANY_RULES = {
  [DB_SECURITY]: {
    breaks: false,
    homeOffice: false,
    emergencyDuty: false,
    additionalShifts: false,
    customLabelHint: 'z. B. Sonderdienst, Inventur',
  },
  [BO_SERVICE]: {
    breaks: true,
    homeOffice: true,
    emergencyDuty: true,
    additionalShifts: true,
    customLabelHint: 'z. B. Zusatz, Notdienst',
  },
}

const FLEXIBLE_RULES = {
  breaks: true,
  homeOffice: true,
  emergencyDuty: false,
  additionalShifts: false,
  customLabelHint: 'z. B. Sonderdienst, Inventur',
}

export const isFlexibleCompany = (company) => !Object.hasOwn(COMPANY_RULES, company)
export const companyRules = (company) => COMPANY_RULES[company] || FLEXIBLE_RULES
export const isValidCustomCompany = (name) => Boolean(name.trim()) && name.trim().length <= 60 && !COMPANIES.some((item) => item.toLowerCase() === name.trim().toLowerCase())
