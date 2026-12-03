import { useMemo, useSyncExternalStore } from 'react'
import { createScheduleStore } from '../data/scheduleRepository.js'

/** Jede Anmeldung besitzt einen eigenen Speicher ohne Daten des vorherigen Kontos. */
export default function useScheduleData(authUser) {
  const uid = authUser?.uid
  const store = useMemo(() => createScheduleStore(uid), [uid])
  return useSyncExternalStore(store.subscribe, store.getSnapshot)
}
