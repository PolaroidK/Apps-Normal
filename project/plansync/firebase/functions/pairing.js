// Regeln der Wear-Kopplung, bewusst frei von Firestore und HTTP, damit sie
// ohne Emulator prüfbar sind. index.js hält nur noch die Datenzugriffe.
const crypto = require('node:crypto')

const WEAR_CODE_LENGTH = 6
const WEAR_CODE_PATTERN = /^\d{6}$/
const WEAR_PAIRING_TTL_MS = 10 * 60 * 1000
// Der Einlöseendpunkt ist naturgemäß unauthentifiziert: Die Uhr besitzt vor der
// Kopplung noch kein Konto. Gegen Durchprobieren schützen deshalb der große
// Coderaum, die kurze Gültigkeit und diese Versuchsbegrenzung je Aufrufer.
const REDEEM_MAX_FAILURES = 5
const REDEEM_WINDOW_MS = 15 * 60 * 1000

function makeWearCode() {
  return crypto.randomInt(0, 10 ** WEAR_CODE_LENGTH).toString().padStart(WEAR_CODE_LENGTH, '0')
}

function isWearCode(value) {
  return WEAR_CODE_PATTERN.test(value)
}

// Der Code selbst wird nie gespeichert: Dokument-ID ist sein Hash. Ein Blick in
// die Datenbank verrät damit keinen gültigen Kopplungscode.
function wearCodeDocId(code) {
  return crypto.createHash('sha256').update(`wear-pairing:${code}`).digest('hex')
}

// Für die Versuchszählung genügt ein stabiles Merkmal des Aufrufers; die
// Adresse selbst muss dafür nicht gespeichert werden.
function callerDocId(caller) {
  return crypto.createHash('sha256').update(`wear-redeem:${caller || 'unbekannt'}`).digest('hex')
}

function callerOf(request) {
  const forwarded = String(request.get('X-Forwarded-For') || '').split(',')[0].trim()
  return forwarded || request.ip || 'unbekannt'
}

/**
 * Entscheidet vor jedem Einlöseversuch, ob der Aufrufer noch darf, und liefert
 * den Zählerstand, mit dem ein Fehlversuch fortgeschrieben wird.
 */
function evaluateAttempts({ failures = 0, windowStartedAtMillis = 0, now }) {
  const inWindow = now - windowStartedAtMillis < REDEEM_WINDOW_MS
  const currentFailures = inWindow ? Number(failures) || 0 : 0
  const throttled = currentFailures >= REDEEM_MAX_FAILURES
  return {
    throttled,
    failures: currentFailures,
    windowStartedAtMillis: inWindow ? windowStartedAtMillis : now,
    retryAfterSeconds: throttled
      ? Math.max(1, Math.ceil((windowStartedAtMillis + REDEEM_WINDOW_MS - now) / 1000))
      : 0,
  }
}

function isExpired(expiresAtMillis, now) {
  return Number(expiresAtMillis || 0) < now
}

module.exports = {
  WEAR_CODE_LENGTH,
  WEAR_PAIRING_TTL_MS,
  REDEEM_MAX_FAILURES,
  REDEEM_WINDOW_MS,
  callerDocId,
  callerOf,
  evaluateAttempts,
  isExpired,
  isWearCode,
  makeWearCode,
  wearCodeDocId,
}
