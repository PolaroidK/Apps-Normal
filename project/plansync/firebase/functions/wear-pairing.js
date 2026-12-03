const { onRequest } = require('firebase-functions/v2/https')
const logger = require('firebase-functions/logger')
const { getAuth } = require('firebase-admin/auth')
const { getFirestore, FieldValue } = require('firebase-admin/firestore')
const pairing = require('./pairing')
const db = getFirestore()

// Nur die eigene WebApp ruft aus einem Browser auf. App und Uhr sprechen den
// Endpunkt ohne Origin an und sind von CORS nicht betroffen.
const ALLOWED_ORIGINS = new Set([
  'https://plansync-2b78f.web.app',
  'https://plansync-2b78f.firebaseapp.com',
  'http://localhost:5173',
  'http://127.0.0.1:5173',
])

function sendCors(request, response) {
  const origin = request.get('Origin')
  if (origin && ALLOWED_ORIGINS.has(origin)) {
    response.set('Access-Control-Allow-Origin', origin)
    response.set('Vary', 'Origin')
  }
  response.set('Access-Control-Allow-Headers', 'Authorization, Content-Type')
  response.set('Access-Control-Allow-Methods', 'POST, OPTIONS')
}

function wearCodeRef(code) {
  return db.collection('wear_pairing_codes').doc(pairing.wearCodeDocId(code))
}

function redeemAttemptRef(request) {
  return db.collection('wear_pairing_attempts').doc(pairing.callerDocId(pairing.callerOf(request)))
}

async function requireIdToken(request) {
  const header = request.get('Authorization') || ''
  const match = header.match(/^Bearer (.+)$/)
  if (!match) throw new Error('missing-auth')
  return getAuth().verifyIdToken(match[1])
}

exports.createWearPairingCode = onRequest({ region: 'europe-west1' }, async (request, response) => {
  sendCors(request, response)
  if (request.method === 'OPTIONS') {
    response.status(204).send('')
    return
  }
  if (request.method !== 'POST') {
    response.status(405).json({ error: 'method-not-allowed' })
    return
  }

  try {
    const token = await requireIdToken(request)
    const uid = token.uid
    const profile = await db.collection('users').doc(uid).get()
    if (!profile.exists) {
      response.status(404).json({ error: 'profile-not-found' })
      return
    }

    // Es gibt je Konto immer nur einen gültigen Code. Ein neuer Code entwertet
    // alle vorherigen, damit kein vergessener Code weiterlebt.
    const previous = await db.collection('wear_pairing_codes').where('uid', '==', uid).get()
    await Promise.all(previous.docs.map((doc) => doc.ref.delete()))

    let code = pairing.makeWearCode()
    let codeRef = wearCodeRef(code)
    for (let attempt = 0; attempt < 5; attempt += 1) {
      const existing = await codeRef.get()
      if (!existing.exists) break
      code = pairing.makeWearCode()
      codeRef = wearCodeRef(code)
    }

    const expiresAtMillis = Date.now() + pairing.WEAR_PAIRING_TTL_MS
    await codeRef.set({
      uid,
      groupId: profile.get('syncGroupId') || uid,
      displayName: profile.get('name') || profile.get('email') || 'Ich',
      company: profile.get('company') || '',
      createdAt: FieldValue.serverTimestamp(),
      expiresAtMillis,
      status: 'active',
    })

    response.json({ code, expiresAtMillis })
  } catch (error) {
    logger.error('Wear-Kopplungscode konnte nicht erstellt werden.', error)
    response.status(401).json({ error: 'not-authorized' })
  }
})

exports.redeemWearPairingCode = onRequest({ region: 'europe-west1' }, async (request, response) => {
  sendCors(request, response)
  if (request.method === 'OPTIONS') {
    response.status(204).send('')
    return
  }
  if (request.method !== 'POST') {
    response.status(405).json({ error: 'method-not-allowed' })
    return
  }

  const rawCode = String(request.body?.code || '').trim()
  const attemptRef = redeemAttemptRef(request)
  const now = Date.now()

  let outcome
  try {
    outcome = await db.runTransaction(async (transaction) => {
      const attemptSnapshot = await transaction.get(attemptRef)
      const attempts = pairing.evaluateAttempts({
        failures: attemptSnapshot.exists ? attemptSnapshot.get('failures') : 0,
        windowStartedAtMillis: attemptSnapshot.exists ? attemptSnapshot.get('windowStartedAtMillis') : 0,
        now,
      })

      if (attempts.throttled) {
        return { status: 'throttled', retryAfterSeconds: attempts.retryAfterSeconds }
      }

      // Ein abgelehnter Versuch zählt immer, egal woran er scheitert. Sonst
      // ließe sich die Sperre mit ungültigen Formaten umgehen.
      const rejectAndCount = (reason) => {
        transaction.set(attemptRef, {
          failures: attempts.failures + 1,
          windowStartedAtMillis: attempts.windowStartedAtMillis,
          lastFailureAt: FieldValue.serverTimestamp(),
        })
        return { status: 'rejected', reason }
      }

      if (!pairing.isWearCode(rawCode)) return rejectAndCount('format')

      const codeRef = wearCodeRef(rawCode)
      const snapshot = await transaction.get(codeRef)
      if (!snapshot.exists) return rejectAndCount('unbekannt')

      const data = snapshot.data()
      if (data.status !== 'active' || !data.uid) {
        transaction.delete(codeRef)
        return rejectAndCount('verbraucht')
      }
      if (pairing.isExpired(data.expiresAtMillis, now)) {
        transaction.delete(codeRef)
        return rejectAndCount('abgelaufen')
      }

      // Der Code ist verbraucht, sobald er einmal gewirkt hat.
      transaction.delete(codeRef)
      transaction.delete(attemptRef)
      return {
        status: 'accepted',
        uid: data.uid,
        groupId: data.groupId || data.uid,
        displayName: data.displayName || 'Ich',
        company: data.company || '',
      }
    })
  } catch (error) {
    logger.error('Wear-Kopplung konnte nicht geprüft werden.', error)
    response.status(503).json({ error: 'not-available' })
    return
  }

  if (outcome.status === 'throttled') {
    logger.warn('Wear-Kopplung vorübergehend gesperrt: zu viele Fehlversuche.', {
      retryAfterSeconds: outcome.retryAfterSeconds,
    })
    response.set('Retry-After', String(outcome.retryAfterSeconds))
    response.status(429).json({ error: 'too-many-attempts', retryAfterSeconds: outcome.retryAfterSeconds })
    return
  }

  if (outcome.status === 'rejected') {
    // Der Code selbst wird bewusst nicht protokolliert.
    logger.warn('Wear-Kopplungscode wurde abgelehnt.', { reason: outcome.reason })
    response.status(404).json({ error: 'code-not-valid' })
    return
  }

  try {
    // Erst das Anmeldetoken, dann der Vermerk: Andersherum bliebe nach einem
    // gescheiterten Token eine Kopplung im Konto stehen, die es nie gab. Das
    // Handy meldete dann eine gekoppelte Uhr und böte keinen neuen Code mehr
    // an – die Kopplung wäre von beiden Seiten aus verbaut.
    const customToken = await getAuth().createCustomToken(outcome.uid, {
      wear: true,
      groupId: outcome.groupId,
    })

    await db.collection('users').doc(outcome.uid).set({
      wearLinked: true,
      wearLinkedAt: FieldValue.serverTimestamp(),
    }, { merge: true })

    response.json({
      customToken,
      uid: outcome.uid,
      groupId: outcome.groupId,
      displayName: outcome.displayName,
      company: outcome.company,
    })
  } catch (error) {
    logger.error('Wear-Anmeldetoken konnte nicht ausgestellt werden.', error)
    response.status(503).json({ error: 'not-available' })
  }
})
