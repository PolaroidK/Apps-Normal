import { PLANSYNC_ICON } from '../app-config.js'
import { LEGAL_CONTENT } from '../legal-content.js'

export default function LegalPage({ page }) {
  const content = LEGAL_CONTENT[page] || LEGAL_CONTENT['/impressum']
  return (
    <main className="legal-shell">
      <article className="legal-card">
        <header className="legal-header">
          <img alt="" src={PLANSYNC_ICON} />
          <span><small>{content.eyebrow}</small><h1>{content.title}</h1></span>
        </header>
        {content.sections.map(([title, text]) => (
          <section key={title}>
            <h2>{title}</h2>
            {text.split('\n').map((line) => <p key={line}>{line}</p>)}
          </section>
        ))}
        <a className="button button-primary" href="/">Zurück zu PlanSync</a>
      </article>
    </main>
  )
}
