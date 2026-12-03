import { useState } from 'react'
import { Eye, EyeOff, Link2Off, UserRound, Watch } from 'lucide-react'

function SecretCode({ code, label }) {
  const [visible, setVisible] = useState(false)
  return (
    <button aria-label={visible ? `${label} ausblenden` : `${label} anzeigen`} className={`secret-code ${visible ? 'is-visible' : ''}`} onClick={() => setVisible((value) => !value)} type="button">
      <span className="secret-code-value">{visible ? code : '••••••'}</span>
      <span className="secret-code-toggle">{visible ? <EyeOff aria-hidden="true" size={16} /> : <Eye aria-hidden="true" size={16} />}{visible ? 'Ausblenden' : 'Anzeigen'}</span>
    </button>
  )
}

function ConfirmButton({ busy, children, confirmLabel, onConfirm }) {
  const [armed, setArmed] = useState(false)
  if (!armed) return <button className="button button-ghost" disabled={busy} onClick={() => setArmed(true)} type="button"><Link2Off aria-hidden="true" size={18} />{children}</button>
  return (
    <span className="confirm-row">
      <button className="button button-ghost" onClick={() => setArmed(false)} type="button">Abbrechen</button>
      <button className="button button-danger" disabled={busy} onClick={onConfirm} type="button">{confirmLabel}</button>
    </span>
  )
}

export default function SyncSection({ account, incomingRequest, isLinked, onRequestSent, partnerLabel, syncCode, wearLinked }) {
  const [partnerCode, setPartnerCode] = useState('')
  const code = partnerCode.trim().toUpperCase()
  return (
    <section className="settings-page" aria-labelledby="sync-heading">
      <header className="settings-heading"><small>Verbindungen</small><h3 id="sync-heading">Sync & Geräte</h3><p>Verbinde einen Partner oder deine Wear-OS-Uhr.</p></header>

      <div className="settings-card">
        <div className="card-heading">
          <UserRound aria-hidden="true" size={18} />
          <span><strong>{isLinked ? partnerLabel : 'Einzelmodus'}</strong><small>{isLinked ? `Mit ${partnerLabel} synchronisiert.` : 'Noch mit keiner Person verbunden.'}</small></span>
        </div>
        {incomingRequest && (
          <div className="inline-request">
            <span><strong>{incomingRequest.fromName}</strong> möchte sich verbinden.</span>
            <span className="confirm-row">
              <button className="button button-ghost" disabled={account.busy} onClick={account.declinePartner} type="button">Ablehnen</button>
              <button className="button button-primary" disabled={account.busy} onClick={() => account.acceptPartner(incomingRequest)} type="button">Anfrage annehmen</button>
            </span>
          </div>
        )}
        {isLinked ? (
          <ConfirmButton busy={account.busy} confirmLabel="Wirklich trennen" onConfirm={account.unlinkPartner}>Partner trennen</ConfirmButton>
        ) : (
          <>
            <span className="field-label">Dein Sync-Code</span>
            {syncCode ? <SecretCode code={syncCode} label="Sync-Code" /> : <small>Deinen Sync-Code erzeugst du in der PlanSync-App auf dem Smartphone.</small>}
            <label className="field">
              <span>Partner-Code</span>
              <span className="input-with-action">
                <input autoComplete="off" maxLength="6" onChange={(event) => setPartnerCode(event.target.value.toUpperCase())} placeholder="Code eingeben" type="text" value={partnerCode} />
                <button className="button button-primary" disabled={account.busy || !code} onClick={async () => { if (await account.linkPartner(code)) onRequestSent() }} type="button">Anfragen</button>
              </span>
            </label>
          </>
        )}
      </div>

      <div className="settings-card">
        <div className="card-heading"><Watch aria-hidden="true" size={18} /><span><strong>Wear OS</strong><small>{wearLinked ? 'Eine Uhr ist gekoppelt.' : 'Der Kopplungscode ist zehn Minuten gültig.'}</small></span></div>
        {account.wearPairingCode && <SecretCode code={account.wearPairingCode} label="Wear-Code" />}
        <span className="confirm-row">
          <button className="button button-secondary" disabled={account.busy} onClick={account.createWearCode} type="button"><Watch aria-hidden="true" size={18} />Wear-Code erstellen</button>
          {wearLinked && <ConfirmButton busy={account.busy} confirmLabel="Uhr wirklich trennen" onConfirm={account.unlinkWear}>Uhr trennen</ConfirmButton>}
        </span>
      </div>
    </section>
  )
}
