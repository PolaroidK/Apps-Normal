import test from 'node:test'
import assert from 'node:assert/strict'
import { authErrorMessage, errorMessage, isPermissionDenied } from '../../../src/error-utils.js'

class FirebaseLikeError extends Error {
  constructor(code, message) {
    super(message)
    this.code = code
  }
}

test('Firebase-Fehler erscheinen deutsch statt im englischen Originaltext', () => {
  assert.match(errorMessage(new FirebaseLikeError('permission-denied', 'Missing or insufficient permissions.')), /Berechtigung/)
  assert.match(errorMessage(new FirebaseLikeError('unavailable', 'Failed to get document because the client is offline.')), /nicht erreichbar/)
  assert.match(errorMessage(new FirebaseLikeError('auth/network-request-failed', 'Firebase: Error')), /Internetverbindung/)
  assert.equal(errorMessage(new FirebaseLikeError('internal', 'INTERNAL ASSERTION FAILED')), 'Das hat nicht geklappt. Bitte versuche es erneut.')
})

test('eigene deutsche Meldungen der Datenschicht bleiben erhalten', () => {
  assert.equal(errorMessage(new Error('Code nicht gefunden.')), 'Code nicht gefunden.')
  assert.equal(errorMessage(new TypeError('Failed to fetch')).includes('nicht erreichbar'), true)
  assert.equal(errorMessage(new RangeError('Invalid time value'), 'Ersatz'), 'Ersatz')
})

test('Anmeldefehler und Berechtigungsprüfung', () => {
  assert.equal(authErrorMessage({ code: 'auth/invalid-credential' }), 'E-Mail oder Passwort stimmt nicht.')
  assert.match(authErrorMessage({ code: 'auth/unbekannt' }), /Eingaben/)
  assert.equal(isPermissionDenied({ code: 'permission-denied' }), true)
  assert.equal(isPermissionDenied({ code: 'unavailable' }), false)
})
