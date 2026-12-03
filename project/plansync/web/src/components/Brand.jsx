import '../styles/brand.css'

/** Gemeinsame Web-Marke; der Slogan gehört nur zum öffentlichen Einstieg. */
export default function Brand({ showTagline = false }) {
  return (
    <div className="brand">
      <svg aria-hidden="true" className="brand-symbol" fill="none" focusable="false" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" viewBox="0 0 32 32">
        <rect height="22" rx="5" width="24" x="4" y="7" />
        <path d="M10 3.5v7M22 3.5v7M4 13h24" />
        <path d="M10 18.5h12l-2.5-2.5M22 18.5 19.5 21M22 24H10l2.5-2.5M10 24l2.5 2.5" />
      </svg>
      <span className="brand-text">
        <span className="brand-name">Plan<span>Sync</span></span>
        {showTagline && <small className="brand-tagline">Smart geplant. Echt synchron.</small>}
      </span>
    </div>
  )
}
