import { useEffect, useState } from 'react'
import { subscribeAcceptedRequests, subscribeIncomingRequest } from '../data/partnerRepository.js'
import { errorMessage } from '../error-utils.js'

/**
 * Beobachtet eingehende Partneranfragen und übernimmt angenommene eigene
 * Anfragen in das Profil – dieselben zwei Abläufe wie in der Android-App.
 * Uhr-Sitzungen gibt es im Browser nicht; hier ist immer Schreiben erlaubt.
 */
export default function usePartnerSync(uid, notify) {
  const [incoming, setIncoming] = useState(null)
  useEffect(() => {
    if (!uid) return undefined
    const report = (error) => notify(errorMessage(error, 'Partneranfragen konnten nicht geladen werden.'), 'error')
    const stopIncoming = subscribeIncomingRequest(uid, setIncoming, report)
    const stopAccepted = subscribeAcceptedRequests(uid, report)
    return () => {
      stopIncoming()
      stopAccepted()
    }
  }, [notify, uid])
  return incoming
}
