import { useEffect, useState } from 'react'
import { ensureUserProfile, requestPartnerLink, requestWearCode, saveUserProfile, signOutUser, unlinkWear } from '../data/accountRepository.js'
import { acceptPartnerRequest, declinePartnerRequest, unlinkPartner } from '../data/partnerRepository.js'
import { errorMessage } from '../error-utils.js'

// Der Wear-Code verfällt serverseitig nach zehn Minuten und verschwindet hier
// zur selben Zeit, damit kein ungültiger Code angezeigt wird.
const WEAR_CODE_LIFETIME_MS = 10 * 60 * 1000

/** Konto-, Partner- und Geräteaktionen mit gemeinsamer Rückmeldung. */
export default function useAccountActions({ authUser, company, displayName, groupId, notify, profile, profileLoaded, vacationSummary }) {
  const [busy, setBusy] = useState(false)
  const [wearPairingCode, setWearPairingCode] = useState('')
  const uid = authUser.uid

  useEffect(() => {
    if (!wearPairingCode) return undefined
    const timer = window.setTimeout(() => setWearPairingCode(''), WEAR_CODE_LIFETIME_MS)
    return () => window.clearTimeout(timer)
  }, [wearPairingCode])

  // Fehlt das Profil nach dem Laden, wurde die Registrierung unterbrochen.
  // Ohne Profil ließe sich nichts speichern; es wird einmalig nachgeholt.
  useEffect(() => {
    if (!profileLoaded || profile) return
    ensureUserProfile({ uid, email: authUser.email || '', name: displayName, company })
      .catch((error) => notify(errorMessage(error, 'Dein Profil konnte nicht angelegt werden. Bitte lade die Seite neu.'), 'error'))
  }, [authUser.email, company, displayName, notify, profile, profileLoaded, uid])

  async function run(action, success) {
    setBusy(true)
    notify('')
    try {
      const result = await action()
      notify(typeof result === 'string' ? result : success, 'success')
      return true
    } catch (error) {
      notify(errorMessage(error), 'error')
      return false
    } finally {
      setBusy(false)
    }
  }

  return {
    busy,
    wearPairingCode,
    saveProfile: (formData) => run(
      () => saveUserProfile({ uid, groupId, displayName: formData.name.trim() || displayName, formData, untilDate: vacationSummary.prePlanSyncUntil }),
      'Profil gespeichert.',
    ),
    linkPartner: (partnerCode) => run(() => requestPartnerLink({ uid, displayName, company: profile?.company || company, partnerCode })),
    acceptPartner: (request) => run(() => acceptPartnerRequest({ uid, displayName, company, request })),
    declinePartner: () => run(() => declinePartnerRequest(uid), 'Anfrage abgelehnt.'),
    unlinkPartner: () => run(() => unlinkPartner(uid), 'Partner getrennt. Du planst wieder allein.'),
    createWearCode: () => run(async () => { setWearPairingCode(await requestWearCode(authUser)) }, 'Wear-Code erstellt.'),
    unlinkWear: () => run(() => unlinkWear(uid), 'Uhr entkoppelt.'),
    signOut: () => signOutUser().catch((error) => notify(errorMessage(error), 'error')),
  }
}
