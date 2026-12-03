import { collection, doc, onSnapshot, setDoc, writeBatch } from 'firebase/firestore'
import { db } from '../firebase.js'
import { subscribeSchedule } from './scheduleSubscription.js'

const source = {
  profile: (uid, next, error) => onSnapshot(doc(db, 'users', uid), (snapshot) => next(snapshot.exists() ? { ...snapshot.data(), id: snapshot.id } : null), error),
  members: (groupId, next, error) => onSnapshot(collection(db, 'groups', groupId, 'members'), { includeMetadataChanges: true }, (snapshot) => next(snapshot.docs.map((item) => ({ ...item.data(), id: item.id }))), error),
  schedule: (groupId, uid, next, error) => onSnapshot(collection(db, 'groups', groupId, 'members', uid, 'schedule'), { includeMetadataChanges: true }, (snapshot) => next(snapshot.docs.map((item) => ({ ...item.data(), path: item.ref.path, docId: item.id })), snapshot.metadata.fromCache), error),
}

export function createScheduleStore(uid) {
  let state = { groupId: uid, profile: null, profileLoaded: false, members: [], shifts: [], liveState: 'idle', syncError: '' }
  const listeners = new Set()
  let stop
  const update = (next) => {
    state = next
    listeners.forEach((listener) => listener())
  }
  return {
    getSnapshot: () => state,
    subscribe: (listener) => {
      listeners.add(listener)
      if (!stop && uid) stop = subscribeSchedule(source, uid, update)
      return () => {
        listeners.delete(listener)
        if (listeners.size === 0) {
          stop?.()
          stop = undefined
        }
      }
    },
  }
}

const memberRef = (groupId, uid) => doc(db, 'groups', groupId, 'members', uid)

/**
 * Speichert neue oder geänderte Schichten in einem Schritt.
 *
 * Mitgliedseintrag, Gruppe und alle Schichten landen gemeinsam oder gar nicht.
 * Ein Abbruch hinterlässt dadurch keinen halben Stand. Neue Schichten werden
 * gesetzt; eine bearbeitete Schicht wird nur aktualisiert, damit ein
 * inzwischen auf einem anderen Gerät gelöschter Eintrag nicht neu entsteht.
 */
export async function saveShifts({ uid, groupId, displayName, company, entries }) {
  const batch = writeBatch(db)
  batch.set(memberRef(groupId, uid), { uid, displayName, company, status: 'active', updatedAt: new Date() }, { merge: true })
  batch.set(doc(db, 'groups', groupId), { id: groupId, updatedAt: new Date() }, { merge: true })
  for (const entry of entries) {
    if (entry.existingPath) batch.update(doc(db, entry.existingPath), entry.record)
    else batch.set(doc(db, 'groups', groupId, 'members', uid, 'schedule', entry.documentId), entry.record)
  }
  await batch.commit()
}

/** Ersetzt eine bestehende Schicht vollständig an ihrem bisherigen Pfad. */
export function replaceShift(path, record) {
  return setDoc(doc(db, path), record)
}

/** Löscht mehrere eigene Schichten gemeinsam. */
export async function deleteShifts(paths) {
  const batch = writeBatch(db)
  paths.forEach((path) => batch.delete(doc(db, path)))
  await batch.commit()
}
