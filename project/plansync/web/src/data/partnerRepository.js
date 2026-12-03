import { collection, deleteDoc, doc, getDocFromServer, getDocsFromServer, limit, onSnapshot, query, runTransaction, serverTimestamp, setDoc, where } from 'firebase/firestore'
import { auth, db } from '../firebase.js'
import { profileGroup, requireCurrentRequest, requireIdentifier, requireVisiblePlan, selectPartnerGroup } from '../partner-link-utils.js'

/*
 * Partnerkopplung im Browser. Ablauf, Prüfungen und geschriebene Felder
 * entsprechen PartnerLinkRepository.kt und ShiftViewModel.kt der Android-App:
 * Vorhandene gemeinsame Gruppen werden wiederverwendet, und eine Kopplung, die
 * bestehende Dienstpläne ausblenden würde, wird abgebrochen. Die Anfrage selbst
 * sendet requestPartnerLink in accountRepository.js.
 */

const profileRef = (uid) => doc(db, 'users', uid)
const groupRef = (id) => doc(db, 'groups', id)
const memberRef = (id, uid) => doc(db, 'groups', id, 'members', uid)
const firstShift = (id, uid) => query(collection(db, 'groups', id, 'members', uid, 'schedule'), limit(1))
const requestRef = (uid) => doc(db, 'sync_requests', uid)

function requireSession(uid) {
  if (auth.currentUser?.uid !== uid) throw new Error('Bitte melde dich erneut an.')
}

const sourceGroup = (uid, snapshot) => requireIdentifier(profileGroup(uid, snapshot.get('syncGroupId')))

/** Vergleicht Dokumentinhalte einschließlich Zeitstempeln. */
function sameData(first, second) {
  if (first === second) return true
  if (first == null || second == null || typeof first !== 'object' || typeof second !== 'object') return false
  if (typeof first.isEqual === 'function') return first.isEqual(second)
  const keys = Object.keys(first)
  return keys.length === Object.keys(second).length && keys.every((key) => sameData(first[key], second[key]))
}

async function requireVisibleSource(uid, source, target) {
  if (source === target) return
  requireVisiblePlan(source, target, !(await getDocsFromServer(firstShift(source, uid))).empty)
}

function requirePending(snapshot, partner, requestId) {
  if (snapshot.get('status') !== 'pending' || snapshot.get('fromUid') !== partner || (requestId && snapshot.get('requestId') !== requestId)) {
    throw new Error('Diese Anfrage ist nicht mehr aktuell. Bitte sende eine neue Anfrage.')
  }
}

async function knownGroups(uid, candidates, partner) {
  return Promise.all([...candidates].map(async (id) => {
    if (!(await getDocFromServer(memberRef(id, uid))).exists()) return { id, members: new Set(), hasSchedules: false }
    const [members, own, partners] = await Promise.all([
      getDocsFromServer(collection(db, 'groups', id, 'members')),
      getDocsFromServer(firstShift(id, uid)),
      getDocsFromServer(firstShift(id, partner)),
    ])
    return { id, members: new Set(members.docs.map((item) => item.id)), hasSchedules: !own.empty || !partners.empty }
  }))
}

/** Nur eigene Mitgliedspfade sind auch ohne Mitgliedschaft lesbar. */
async function freshGroups(transaction, uid, partner, known) {
  const result = []
  for (const candidate of known) {
    let members = new Set()
    if ((await transaction.get(memberRef(candidate.id, uid))).exists()) {
      members = new Set([uid])
      for (const id of new Set([...candidate.members, partner])) {
        if (id !== uid && (await transaction.get(memberRef(candidate.id, id))).exists()) members.add(id)
      }
    }
    result.push({ id: candidate.id, members, hasSchedules: candidate.hasSchedules })
  }
  return result
}

/** Meldet eine offene eingehende Anfrage oder null. */
export function subscribeIncomingRequest(uid, next, error) {
  return onSnapshot(requestRef(uid), (snapshot) => {
    const data = snapshot.data()
    next(data?.status === 'pending'
      ? { fromUid: data.fromUid || '', fromName: data.fromName || 'Jemand', fromCompany: data.fromCompany || '', requestId: data.requestId || '' }
      : null)
  }, error)
}

/**
 * Nimmt eine Anfrage an. Ziel ist eine bestehende gemeinsame Gruppe oder der
 * aktuelle Pfad der annehmenden Person; der Wechsel selbst ist atomar.
 */
export async function acceptPartnerRequest({ uid, displayName, company, request: expected }) {
  const partner = expected?.fromUid
  if (!partner || partner === uid || partner.includes('/')) throw new Error('Ungültige Verbindungsanfrage.')
  const requestId = expected.requestId || null
  const [profile, pending] = await Promise.all([getDocFromServer(profileRef(uid)), getDocFromServer(requestRef(uid))])
  requireSession(uid)
  requirePending(pending, partner, requestId)
  const source = sourceGroup(uid, profile)
  const fromGroup = pending.get('fromGroupId') != null ? requireIdentifier(pending.get('fromGroupId')) : null
  const candidates = new Set([source, uid, partner, fromGroup].filter(Boolean))
  const known = await knownGroups(uid, candidates, partner)
  const target = selectPartnerGroup(uid, partner, source, fromGroup, known)
  if (pending.get('fromHasSchedules') === true) requireVisiblePlan(requireIdentifier(fromGroup), target, true)
  await requireVisibleSource(uid, source, target)

  await runTransaction(db, async (transaction) => {
    requireSession(uid)
    const freshProfile = await transaction.get(profileRef(uid))
    const freshRequest = await transaction.get(requestRef(uid))
    requirePending(freshRequest, partner, requestId)
    if (!sameData(freshRequest.data(), pending.data()) || sourceGroup(uid, freshProfile) !== source) {
      throw new Error('Die Verbindung hat sich geändert. Bitte sende eine neue Anfrage.')
    }
    const fresh = await freshGroups(transaction, uid, partner, known)
    if (selectPartnerGroup(uid, partner, source, fromGroup, fresh) !== target) {
      throw new Error('Die Verbindung hat sich geändert. Bitte versuche es erneut.')
    }
    const members = fresh.find((candidate) => candidate.id === target).members
    const existingGroup = members.has(uid) ? await transaction.get(groupRef(target)) : null
    // Vorhandene Gruppen und fremde Mitgliedsdokumente bleiben unverändert.
    if (!existingGroup?.exists()) {
      transaction.set(groupRef(target), { createdBy: uid, createdAt: serverTimestamp(), status: 'active', uid: target }, { merge: true })
    }
    const ownValues = { uid, displayName, company, role: 'employee', status: 'active', syncGroupId: target }
    if (!members.has(uid)) ownValues.joinedAt = serverTimestamp()
    transaction.set(memberRef(target, uid), ownValues, { merge: true })
    if (!members.has(partner)) {
      transaction.set(memberRef(target, partner), {
        uid: partner, displayName: freshRequest.get('fromName') || 'Partner', company: freshRequest.get('fromCompany') || '',
        role: 'employee', status: 'active', syncGroupId: target, joinedAt: serverTimestamp(),
      }, { merge: true })
    }
    transaction.set(profileRef(uid), { syncGroupId: target, uid }, { merge: true })
    transaction.update(requestRef(uid), { status: 'accepted', groupId: target })
  })
  return 'Anfrage angenommen. Die Verbindung wird abgeglichen.'
}

export function declinePartnerRequest(uid) {
  return deleteDoc(requestRef(uid))
}

/** Übernimmt eine angenommene eigene Anfrage, sofern sie noch aktuell ist. */
async function completeAccepted(uid, accepted, isActive) {
  const own = await getDocFromServer(profileRef(uid))
  requireSession(uid)
  const target = requireIdentifier(accepted.get('groupId'))
  const previous = sourceGroup(uid, own)
  const origin = accepted.get('fromGroupId') != null ? requireIdentifier(accepted.get('fromGroupId')) : null
  requireCurrentRequest(origin, previous, target)
  await requireVisibleSource(uid, previous, target)
  await runTransaction(db, async (transaction) => {
    requireSession(uid)
    if (!isActive()) throw new Error('Die Verbindung wurde beendet.')
    const freshProfile = await transaction.get(profileRef(uid))
    const freshRequest = await transaction.get(accepted.ref)
    const ownMember = await transaction.get(memberRef(target, uid))
    const partnerMember = ownMember.exists() ? await transaction.get(memberRef(target, accepted.id)) : null
    if (!sameData(freshRequest.data(), accepted.data()) || freshRequest.get('status') !== 'accepted'
      || freshRequest.get('fromUid') !== uid || sourceGroup(uid, freshProfile) !== previous
      || !ownMember.exists() || !partnerMember?.exists()) {
      throw new Error('Diese Anfrage ist nicht mehr aktuell. Dein Dienstplan bleibt unverändert.')
    }
    requireCurrentRequest(origin, sourceGroup(uid, freshProfile), target)
    transaction.set(profileRef(uid), { syncGroupId: target, uid }, { merge: true })
    transaction.delete(accepted.ref)
  })
}

/** Beobachtet eigene Anfragen und übernimmt angenommene in das Profil. */
export function subscribeAcceptedRequests(uid, error) {
  let active = true
  const inFlight = new Set()
  const isActive = () => active && auth.currentUser?.uid === uid
  const stop = onSnapshot(query(collection(db, 'sync_requests'), where('fromUid', '==', uid)), (snapshot) => {
    if (!isActive()) return
    snapshot.docs.filter((request) => request.get('status') === 'accepted').forEach((request) => {
      if (inFlight.has(request.ref.path)) return
      inFlight.add(request.ref.path)
      completeAccepted(uid, request, isActive)
        .catch((failure) => { if (isActive()) error(failure) })
        .finally(() => inFlight.delete(request.ref.path))
    })
  }, (failure) => { if (isActive()) error(failure) })
  return () => {
    active = false
    stop()
  }
}

/** Trennt die Partnerverbindung; danach gilt wieder die eigene uid als Gruppe. */
export function unlinkPartner(uid) {
  return setDoc(profileRef(uid), { syncGroupId: null }, { merge: true })
}
