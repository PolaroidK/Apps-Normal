import { UsersRound } from 'lucide-react'

/** Eingehende Partneranfrage mit denselben Entscheidungen wie in der Android-App. */
export default function PartnerRequestBanner({ busy, onAccept, onDecline, request }) {
  return (
    <section aria-label="Partneranfrage" className="partner-request" role="region">
      <UsersRound aria-hidden="true" size={22} />
      <p>
        <strong>{request.fromName}</strong> möchte die Dienstpläne mit dir verbinden.
        {request.fromCompany && <small>{request.fromCompany}</small>}
      </p>
      <div className="partner-request-actions">
        <button className="button button-secondary" disabled={busy} onClick={onDecline} type="button">Ablehnen</button>
        <button className="button button-primary" disabled={busy} onClick={onAccept} type="button">Anfrage annehmen</button>
      </div>
    </section>
  )
}
