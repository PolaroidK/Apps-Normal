import { Monitor, Moon, Sun } from 'lucide-react'
import { THEME_OPTIONS } from '../../app-config.js'

const MODES = [
  [null, Monitor, 'Wie System'],
  [false, Sun, 'Hell'],
  [true, Moon, 'Dunkel'],
]

export default function AppearanceSection({ form, onPreview, update }) {
  return (
    <section className="settings-page" aria-labelledby="darstellung-heading">
      <header className="settings-heading"><small>Persönliche Ansicht</small><h3 id="darstellung-heading">Darstellung</h3><p>Gilt auch für die PlanSync-App auf deinem Smartphone.</p></header>
      <div className="settings-card">
        <strong>Helligkeit</strong>
        <div className="choice-row" role="group" aria-label="Helligkeit">
          {MODES.map(([value, Icon, label]) => (
            <button aria-pressed={form.isDarkMode === value} className="chip" key={label} onClick={() => { update({ isDarkMode: value }); onPreview({ isDarkMode: value }) }} type="button">
              <Icon aria-hidden="true" size={16} />{label}
            </button>
          ))}
        </div>
      </div>
      <div className="settings-card">
        <strong>Farbschema</strong>
        <div className="theme-choice" role="group" aria-label="Farbschema">
          {Object.entries(THEME_OPTIONS).map(([key, option]) => (
            <button aria-pressed={form.themeColor === key} className="theme-swatch" key={key} onClick={() => { update({ themeColor: key }); onPreview({ themeColor: key }) }} style={{ '--swatch': option.accent }} type="button">
              <span aria-hidden="true" className="swatch-dot" /><strong>{option.label}</strong>
            </button>
          ))}
        </div>
        <p className="hint" role="status">Vorschau: {THEME_OPTIONS[form.themeColor]?.label}. Mit „Speichern“ dauerhaft übernehmen.</p>
      </div>
    </section>
  )
}
