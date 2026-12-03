import { readFileSync } from 'node:fs'
import assert from 'node:assert/strict'
import { fileURLToPath } from 'node:url'
import { after, before, describe, it } from 'node:test'
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing'
import { collection, collectionGroup, doc, getDoc, getDocs, orderBy, query, setDoc, deleteDoc, updateDoc, where } from 'firebase/firestore'

// Prüft firebase/firestore.rules gegen den Firestore-Emulator.
//
// Anlass: Eine Regel griff direkt auf request.auth.token.wear zu. Bei einem
// Konto ohne diesen Anspruch scheitert der Zugriff, und weil die Bedingung
// negiert benutzt wird, war jeder Schreibzugriff gesperrt – auch vom Handy.
// Diese Tests halten beide Seiten fest: Das Handy darf schreiben, die Uhr nicht.

const HANDY = 'nutzer-handy'
const PARTNER = 'nutzer-partner'
const GRUPPE = 'gruppe-1'
const FREMD = 'nutzer-fremd'

let umgebung

before(async () => {
  umgebung = await initializeTestEnvironment({
    projectId: 'demo-plansync-rules-test',
    firestore: {
      rules: readFileSync(fileURLToPath(new URL('../../../../firestore.rules', import.meta.url)), 'utf8'),
      host: '127.0.0.1',
      port: 8080,
    },
  })

  // Ausgangsbestand ohne Regelprüfung anlegen.
  await umgebung.withSecurityRulesDisabled(async (kontext) => {
    const db = kontext.firestore()
    await setDoc(doc(db, 'users', HANDY), { name: 'Alex', syncGroupId: GRUPPE })
    await setDoc(doc(db, 'users', PARTNER), { name: 'Yves', syncGroupId: GRUPPE })
    await setDoc(doc(db, 'groups', GRUPPE), { createdBy: HANDY })
    await setDoc(doc(db, 'groups', GRUPPE, 'members', HANDY), { name: 'Alex' })
    await setDoc(doc(db, 'groups', GRUPPE, 'members', PARTNER), { name: 'Yves' })
    await setDoc(doc(db, 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-03'), schicht())
    await setDoc(doc(db, 'notification_batches', 'batch-1'), { groupId: GRUPPE, actorUid: HANDY })
    await setDoc(doc(db, 'groups', GRUPPE, 'notification_state', HANDY), { lastSentAtMillis: 0 })
  })
})

after(async () => {
  await umgebung?.cleanup()
})

function schicht(felder = {}) {
  return {
    id: 'schicht-1',
    userId: HANDY,
    userName: 'Alex',
    company: 'DB Sicherheit',
    syncGroupId: GRUPPE,
    type: 'MORNING',
    customLabel: '',
    startTimeEpoch: 1_754_200_800,
    endTimeEpoch: 1_754_229_600,
    note: '',
    emergencyDuty: false,
    homeOffice: false,
    notificationBatchId: '',
    ...felder,
  }
}

/** Sitzung wie in App und WebApp: angemeldet, ohne Wear-Anspruch. */
function handy() {
  return umgebung.authenticatedContext(HANDY).firestore()
}

/** Sitzung wie auf der Uhr: Token aus der Kopplung mit dem Anspruch `wear`. */
function uhr() {
  return umgebung.authenticatedContext(HANDY, { wear: true, groupId: GRUPPE }).firestore()
}

describe('Persönlicher Dienstplan ohne Partner-Verknüpfung', () => {
  const neu = 'neues-einzelkonto'
  const plan = (db, groupId = neu, memberId = neu) =>
    collection(db, 'groups', groupId, 'members', memberId, 'schedule')

  it('lädt beim ersten Start eine leere Liste ohne Gruppen- oder Mitgliedsdokument', async () => {
    const db = umgebung.authenticatedContext(neu).firestore()
    // Die Registrierung legt nur users/{uid} an, genau wie dieser Test.
    await assertSucceeds(setDoc(doc(db, 'users', neu), { name: 'Testkonto', company: 'B&O Service' }))
    const ergebnis = await assertSucceeds(getDocs(query(plan(db), orderBy('startTimeEpoch'))))
    assert.equal(ergebnis.empty, true)
  })

  it('kann die erste eigene Schicht speichern, laden, ändern und löschen', async () => {
    const db = umgebung.authenticatedContext(neu).firestore()
    const pfad = doc(plan(db), '2026-09-07')
    const daten = schicht({ userId: neu, syncGroupId: neu })
    await assertSucceeds(setDoc(pfad, daten))
    const ergebnis = await assertSucceeds(getDocs(query(plan(db), orderBy('startTimeEpoch'))))
    assert.equal(ergebnis.size, 1)
    assert.equal(ergebnis.docs[0].data().userId, neu)
    await assertSucceeds(getDoc(pfad))
    await assertSucceeds(updateDoc(pfad, { note: 'Geändert' }))
    await assertSucceeds(deleteDoc(pfad))
  })

  it('erlaubt der Uhr direkte persönliche Lesezugriffe, aber keine Schreibzugriffe', async () => {
    const db = umgebung.authenticatedContext(neu, { wear: true }).firestore()
    await assertSucceeds(getDocs(query(plan(db), orderBy('startTimeEpoch'))))
    await assertFails(setDoc(doc(plan(db), 'wear'), schicht({ userId: neu, syncGroupId: neu })))
  })

  it('gibt dem dritten Konto keinen Zugriff auf die bestehende Zweiergruppe', async () => {
    const db = umgebung.authenticatedContext(neu).firestore()
    for (const memberId of [HANDY, PARTNER, neu]) {
      await assertFails(getDocs(query(plan(db, GRUPPE, memberId), orderBy('startTimeEpoch'))))
    }
    await assertFails(getDocs(plan(db, HANDY, HANDY)))
    await assertFails(getDocs(plan(db, neu, HANDY)))
  })

  it('verweigert fremden und unangemeldeten Sitzungen auch leere persönliche Listen', async () => {
    await assertFails(getDocs(plan(handy())))
    await assertFails(getDoc(doc(plan(handy()), '2026-09-07')))
    await assertFails(getDocs(plan(umgebung.unauthenticatedContext().firestore())))
  })
})

describe('Dienstplan vom Handy', () => {
  it('lädt weiterhin beide Mitgliedspläne mit der Android- und Web-Abfrage', async () => {
    for (const memberId of [HANDY, PARTNER]) {
      await assertSucceeds(getDocs(query(
        collection(handy(), 'groups', GRUPPE, 'members', memberId, 'schedule'),
        orderBy('startTimeEpoch'),
      )))
    }
  })

  it('darf eine Schicht anlegen', async () => {
    await assertSucceeds(
      setDoc(doc(handy(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-04'), schicht()),
    )
  })

  it('darf eine Schicht ändern und löschen', async () => {
    const pfad = doc(handy(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-05')
    await assertSucceeds(setDoc(pfad, schicht()))
    await assertSucceeds(setDoc(pfad, schicht({ type: 'LATE' })))
    await assertSucceeds(deleteDoc(pfad))
  })

  it('darf das eigene Profil schreiben', async () => {
    await assertSucceeds(setDoc(doc(handy(), 'users', HANDY), { name: 'Alex', syncGroupId: GRUPPE }))
  })

  it('darf den Plan des Partners lesen, aber nicht schreiben', async () => {
    await assertSucceeds(getDoc(doc(handy(), 'groups', GRUPPE, 'members', PARTNER, 'schedule', '2026-08-03')))
    await assertFails(
      setDoc(doc(handy(), 'groups', GRUPPE, 'members', PARTNER, 'schedule', '2026-08-06'), schicht({ userId: PARTNER })),
    )
  })

  it('darf keine Schicht mit fremder Kennung unterschieben', async () => {
    await assertFails(
      setDoc(doc(handy(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-07'), schicht({ userId: PARTNER })),
    )
  })
})

describe('Sitzung der Uhr', () => {
  it('behält den geschützten Collection-Group-Zugriff der Wear-App bei', async () => {
    await assertSucceeds(getDocs(query(collectionGroup(uhr(), 'schedule'), where('syncGroupId', '==', GRUPPE))))
    const fremd = umgebung.authenticatedContext(FREMD, { wear: true }).firestore()
    await assertFails(getDocs(query(collectionGroup(fremd, 'schedule'), where('syncGroupId', '==', GRUPPE))))
    await assertFails(getDocs(collectionGroup(uhr(), 'schedule')))
  })

  it('darf den Dienstplan der Gruppe lesen', async () => {
    await assertSucceeds(getDoc(doc(uhr(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-03')))
  })

  it('darf das eigene Profil lesen', async () => {
    await assertSucceeds(getDoc(doc(uhr(), 'users', HANDY)))
  })

  it('darf keine Schicht anlegen oder ändern', async () => {
    await assertFails(
      setDoc(doc(uhr(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-08'), schicht()),
    )
    await assertFails(
      setDoc(doc(uhr(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-03'), schicht({ type: 'LATE' })),
    )
  })

  it('darf keine Schicht löschen', async () => {
    await assertFails(deleteDoc(doc(uhr(), 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-03')))
  })

  it('darf das Profil nicht ändern', async () => {
    await assertFails(setDoc(doc(uhr(), 'users', HANDY), { name: 'Geändert' }))
  })

  it('darf die eigene Kopplung trennen', async () => {
    await assertSucceeds(
      updateDoc(doc(uhr(), 'users', HANDY), { wearLinked: false, wearLinkedAt: null }),
    )
  })

  it('darf sich nicht selbst als gekoppelt eintragen', async () => {
    await assertFails(updateDoc(doc(uhr(), 'users', HANDY), { wearLinked: true }))
  })

  it('darf neben dem Kopplungsvermerk kein weiteres Feld ändern', async () => {
    await assertFails(
      updateDoc(doc(uhr(), 'users', HANDY), { wearLinked: false, name: 'Geändert' }),
    )
  })

  it('darf die Kopplung eines fremden Kontos nicht trennen', async () => {
    await assertFails(updateDoc(doc(uhr(), 'users', PARTNER), { wearLinked: false }))
  })
})

describe('Fremde Konten', () => {
  it('sehen den Dienstplan der Gruppe nicht', async () => {
    const fremd = umgebung.authenticatedContext(FREMD).firestore()
    await assertFails(getDoc(doc(fremd, 'groups', GRUPPE, 'members', HANDY, 'schedule', '2026-08-03')))
  })

  it('kommen ohne Anmeldung nirgends hin', async () => {
    const anonym = umgebung.unauthenticatedContext().firestore()
    await assertFails(getDoc(doc(anonym, 'users', HANDY)))
    await assertFails(setDoc(doc(anonym, 'users', HANDY), { name: 'Fremd' }))
  })
})

describe('Sammlungen der Cloud Functions', () => {
  it('sind für Clients gesperrt', async () => {
    const db = handy()
    await assertFails(getDoc(doc(db, 'notification_batches', 'batch-1')))
    await assertFails(setDoc(doc(db, 'notification_batches', 'batch-2'), { groupId: GRUPPE }))
    await assertFails(getDoc(doc(db, 'groups', GRUPPE, 'notification_state', HANDY)))
    await assertFails(setDoc(doc(db, 'groups', GRUPPE, 'notification_state', HANDY), { lastSentAtMillis: 0 }))
    await assertFails(getDoc(doc(db, 'wear_pairing_codes', 'irgendein-hash')))
    await assertFails(getDoc(doc(db, 'wear_pairing_attempts', 'irgendein-hash')))
  })
})


describe('Firmenlogo und Arbeitszeitmodell', () => {
  it('eigenes Profil erlaubt ein kleines PNG und Modellhistorie', async () => {
    const db=umgebung.authenticatedContext(HANDY).firestore()
    await assertSucceeds(updateDoc(doc(db,'users',HANDY),{companyLogo:'data:image/png;base64,aGVsbG8=',workTimeRules:[{mode:'WEEKLY',effectiveFrom:'2026-09'}]}))
    await assertSucceeds(updateDoc(doc(db,'users',HANDY),{companyLogo:''}))
  })
  it('sperrt fremde und Wear-Schreibzugriffe sowie übergroße/falsche Bildformate', async () => {
    await assertFails(updateDoc(doc(umgebung.authenticatedContext(FREMD).firestore(),'users',HANDY),{companyLogo:''}))
    await assertFails(updateDoc(doc(umgebung.authenticatedContext(HANDY,{wear:true}).firestore(),'users',HANDY),{companyLogo:'data:image/png;base64,aGVsbG8='}))
    const db=umgebung.authenticatedContext(HANDY).firestore()
    await assertFails(updateDoc(doc(db,'users',HANDY),{companyLogo:'data:image/svg+xml;base64,aGVsbG8='}))
    await assertFails(updateDoc(doc(db,'users',HANDY),{companyLogo:'data:image/png;base64,'+'a'.repeat(240000)}))
    await assertFails(updateDoc(doc(db,'users',HANDY),{workTimeRules:Array(121).fill({})}))
  })
})
