import {
  createUserWithEmailAndPassword,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signOut,
} from 'firebase/auth'
import { collection, doc, getDocFromServer, getDocsFromServer, limit, query, runTransaction, serverTimestamp, setDoc } from 'firebase/firestore'
import { auth, db, firebaseProjectId } from '../firebase.js'
import { appendRule } from '../work-time-utils.js'
import { accruedVacationLimit, wholeVacationDays } from '../summary-utils.js'

/** Startwerte eines neuen Profils; identisch mit der bisherigen Registrierung. */
function newProfile(uid, email, name, company) {
  return {
    uid,
    email,
    name,
    displayName: name,
    company,
    weeklyHours: 40,
    workingDaysPerWeek: 5,
    vacationDaysAnnual: 30,
    vacationDaysCarryover: 0,
    vacationDaysTakenBeforePlanSync: 0,
    role: 'employee',
    status: 'active',
    themeColor: 'cyan',
    createdAt: new Date(),
    updatedAt: new Date(),
  }
}

export function signIn(email, password) {
  return signInWithEmailAndPassword(auth, email, password)
}

export async function register({ email, password, name, company }) {
  const result = await createUserWithEmailAndPassword(auth, email, password)
  await setDoc(doc(db, 'users', result.user.uid), newProfile(result.user.uid, email, name, company))
}

export function resetPassword(email) {
  return sendPasswordResetEmail(auth, email)
}

export function signOutUser() {
  return signOut(auth)
}

/**
 * Legt ein fehlendes Profil nachträglich an, etwa wenn die Verbindung direkt
 * nach dem Erstellen des Kontos abgebrochen ist. Ein vorhandenes Profil wird
 * nie überschrieben.
 */
export async function ensureUserProfile({ uid, email, name, company }) {
  await runTransaction(db, async (transaction) => {
    const ref = doc(db, 'users', uid)
    if ((await transaction.get(ref)).exists()) return
    transaction.set(ref, newProfile(uid, email, name, company))
  })
}

/** Bewahrt Profilhistorie und Gruppenmitgliedschaft in derselben Transaktion. */
export async function saveUserProfile({ uid, groupId, displayName, formData, untilDate }) {
  await runTransaction(db, async (transaction) => {
    const userRef = doc(db, 'users', uid)
    const existing = (await transaction.get(userRef)).data() || {}
    transaction.set(doc(db, 'groups', groupId, 'members', uid), { uid, displayName, company: formData.company, status: 'active', updatedAt: new Date() }, { merge: true })
    transaction.set(doc(db, 'groups', groupId), { id: groupId, updatedAt: new Date() }, { merge: true })
    const vacationDaysAnnual = wholeVacationDays(formData.vacationDaysAnnual ?? 30)
    const vacationDaysCarryover = wholeVacationDays(formData.vacationDaysCarryover ?? 0)
    transaction.set(userRef, {
      uid,
      name: displayName,
      displayName,
      company: formData.company,
      themeColor: formData.themeColor,
      // Gleiches Feld wie in der Android-App: null folgt dem System. Nur
      // schreiben, wenn der Dialog es tatsächlich angeboten hat.
      ...('isDarkMode' in formData ? { isDarkMode: formData.isDarkMode } : {}),
      ...(formData.workTimeRule ? { workTimeRules: appendRule(existing, formData.workTimeRule) } : {}),
      companyLogo: formData.companyLogo,
      state: formData.state,
      weeklyHours: formData.workTimeRule?.weeklyHours || Number(formData.weeklyHours) || 40,
      workingDaysPerWeek: formData.workTimeRule?.workingDays.length || Number(formData.workingDaysPerWeek) || 5,
      vacationDaysAnnual,
      vacationDaysCarryover,
      vacationDaysTakenBeforePlanSync: wholeVacationDays(formData.vacationDaysTakenBeforePlanSync ?? 0, 0, accruedVacationLimit(vacationDaysAnnual, vacationDaysCarryover, untilDate)),
      updatedAt: new Date(),
    }, { merge: true })
  })
}

export async function requestPartnerLink({ uid, displayName, company, partnerCode }) {
  const codeRef = doc(db, 'sync_codes', partnerCode)
  const codeSnapshot = await getDocFromServer(codeRef)
  if (!codeSnapshot.exists()) throw new Error('Code nicht gefunden.')
  const partner = codeSnapshot.data()
  const partnerUid = partner.uid
  if (!partnerUid || partnerUid === uid) throw new Error('Ungültiger oder eigener Code.')
  const userRef = doc(db, 'users', uid)
  const profile = await getDocFromServer(userRef)
  const fromGroupId = profile.data()?.syncGroupId || uid
  const shifts = await getDocsFromServer(query(collection(db, 'groups', fromGroupId, 'members', uid, 'schedule'), limit(1)))
  const requestId = crypto.randomUUID()
  await runTransaction(db, async transaction => {
    const freshCode = await transaction.get(codeRef)
    const freshProfile = await transaction.get(userRef)
    if (freshCode.data()?.uid !== partnerUid || (freshProfile.data()?.syncGroupId || uid) !== fromGroupId) {
      throw new Error('Die Verbindung hat sich geändert. Bitte sende eine neue Anfrage.')
    }
    transaction.set(doc(db, 'sync_requests', partnerUid), {
      fromUid: uid, fromName: displayName, fromCompany: company,
      toUid: partnerUid, toName: freshCode.data().displayName || freshCode.data().name || 'Jemand',
      toCompany: freshCode.data().company || '', status: 'pending',
      requestId, fromGroupId, fromHasSchedules: !shifts.empty,
      createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    })
  })
  return `Anfrage an ${partner.displayName || partner.name || 'Partner'} gesendet.`
}

// Region und Funktionsname stehen in project/plansync/firebase/functions; das Projekt
// kommt aus derselben Konfiguration wie Auth und Firestore.
const WEAR_PAIRING_URL = `https://europe-west1-${firebaseProjectId}.cloudfunctions.net/createWearPairingCode`

const WEAR_STATUS_MESSAGES = {
  401: 'Anmeldung abgelaufen. Bitte neu anmelden.',
  403: 'Anmeldung abgelaufen. Bitte neu anmelden.',
  404: 'Profil nicht gefunden.',
  429: 'Kopplungsdienst ist ausgelastet. Gleich erneut versuchen.',
}

export async function requestWearCode(user) {
  const idToken = await user.getIdToken()
  let response
  try {
    response = await fetch(WEAR_PAIRING_URL, {
      method: 'POST', headers: { Authorization: `Bearer ${idToken}`, 'Content-Type': 'application/json' },
      body: '{}', signal: AbortSignal.timeout(15_000),
    })
  } catch {
    throw new Error('Keine Verbindung zum Kopplungsdienst.')
  }
  if (!response.ok) {
    throw new Error(WEAR_STATUS_MESSAGES[response.status] || (response.status >= 500 ? 'Kopplungsdienst gerade nicht erreichbar.' : 'Wear-Code konnte nicht erstellt werden.'))
  }
  const result = await response.json()
  if (!/^[0-9]{6}$/.test(result.code)) throw new Error('Der Kopplungsdienst hat keinen gültigen Code geliefert.')
  return result.code
}

/** Wie in der Android-App: Der Vermerk im Profil gibt die Uhr frei. */
export function unlinkWear(uid) {
  return setDoc(doc(db, 'users', uid), { wearLinked: false }, { merge: true })
}
