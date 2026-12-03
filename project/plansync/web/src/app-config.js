import { BO_SERVICE, DB_SECURITY } from './company-utils.js'
import logoBo from './assets/logo-bo.jpg'
import logoDb from './assets/logo-db.jpg'
import planSyncIcon from './assets/plansync-logo.png'

export const COMPANY_LOGOS = {
  [DB_SECURITY]: logoDb,
  [BO_SERVICE]: logoBo,
}

export const PLANSYNC_ICON = planSyncIcon

/** Farbschemata; die Schlüssel sind die in `themeColor` gespeicherten Werte der Android-App. */
export const THEME_OPTIONS = {
  cyan: { label: 'Puderblau', accent: '#A7C7E7', accent2: '#7DAED5', soft: '#EEF6FB' },
  orange: { label: 'Pfirsich', accent: '#F4B183', accent2: '#E59A68', soft: '#FFF1E7' },
  slate: { label: 'Nebelblau', accent: '#B8C7D9', accent2: '#8FA6C0', soft: '#F0F4F8' },
  onyx: { label: 'Soft Mocha', accent: '#8B7D73', accent2: '#6E625A', soft: '#F4EEE9' },
  darkGreen: { label: 'Salbei', accent: '#A8C3A0', accent2: '#7FA276', soft: '#F1F8EE' },
  anthracite: { label: 'Pastell Mauve', accent: '#C8A2C8', accent2: '#A97EAA', soft: '#F8EEF8' },
  taupe: { label: 'Warm Taupe', accent: '#B8A394', accent2: '#927D6F', soft: '#F6F0EA' },
}

export const DEFAULT_THEME = 'cyan'
