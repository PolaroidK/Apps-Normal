/**
 * Übersetzt Firebase- und Netzwerkfehler in verständliche deutsche Hinweise.
 * Rohe Fehlermeldungen des SDK sind englisch und erklären nicht, was zu tun ist.
 */
const AUTH_MESSAGES = {
  'auth/invalid-email': 'Bitte gib eine gültige E-Mail-Adresse ein.',
  'auth/missing-email': 'Bitte gib deine E-Mail-Adresse ein.',
  'auth/missing-password': 'Bitte gib dein Passwort ein.',
  'auth/invalid-credential': 'E-Mail oder Passwort stimmt nicht.',
  'auth/wrong-password': 'E-Mail oder Passwort stimmt nicht.',
  'auth/user-not-found': 'E-Mail oder Passwort stimmt nicht.',
  'auth/email-already-in-use': 'Diese E-Mail ist bereits registriert. Melde dich an oder setze dein Passwort zurück.',
  'auth/weak-password': 'Das Passwort ist zu schwach. Nutze mindestens 12 Zeichen.',
  'auth/password-does-not-meet-requirements': 'Das Passwort erfüllt die Anforderungen nicht. Nutze mindestens 12 Zeichen.',
  'auth/too-many-requests': 'Zu viele Versuche. Bitte warte kurz und versuche es dann erneut.',
  'auth/user-disabled': 'Dieses Konto ist gesperrt.',
  'auth/network-request-failed': 'Keine Verbindung zu PlanSync. Bitte prüfe deine Internetverbindung.',
}

const DATA_MESSAGES = {
  'permission-denied': 'Dafür fehlt die Berechtigung. Bitte melde dich erneut an.',
  unauthenticated: 'Deine Anmeldung ist abgelaufen. Bitte melde dich erneut an.',
  unavailable: 'PlanSync ist gerade nicht erreichbar. Bitte prüfe deine Internetverbindung.',
  'deadline-exceeded': 'Die Verbindung war zu langsam. Bitte versuche es erneut.',
  'not-found': 'Der Eintrag existiert nicht mehr. Er wurde vermutlich auf einem anderen Gerät gelöscht.',
  'resource-exhausted': 'Zu viele Anfragen in kurzer Zeit. Bitte versuche es gleich erneut.',
  aborted: 'Die Änderung kollidierte mit einer anderen. Bitte versuche es erneut.',
  'failed-precondition': 'Die Änderung ist im aktuellen Zustand nicht möglich. Bitte lade die Seite neu.',
}

const GENERIC = 'Das hat nicht geklappt. Bitte versuche es erneut.'

export function authErrorMessage(error) {
  return AUTH_MESSAGES[error?.code] || 'Das hat nicht geklappt. Bitte prüfe deine Eingaben.'
}

export function errorMessage(error, fallback = GENERIC) {
  // Eigene Fehler der Datenschicht sind schlichte Error-Objekte ohne Code und
  // tragen bereits eine deutsche Meldung. SDK- und Laufzeitfehler haben einen
  // Code oder eine eigene Klasse und werden übersetzt.
  if (error?.constructor === Error && !error.code && error.message) return error.message
  const code = String(error?.code || '').replace(/^firestore\//, '')
  if (AUTH_MESSAGES[code]) return AUTH_MESSAGES[code]
  if (DATA_MESSAGES[code]) return DATA_MESSAGES[code]
  if (error?.name === 'TimeoutError' || error?.name === 'AbortError') return DATA_MESSAGES['deadline-exceeded']
  if (error instanceof TypeError && /fetch|network/i.test(error.message)) return DATA_MESSAGES.unavailable
  return fallback
}

/** Ob der Fehler eine fehlende Leseberechtigung meldet. */
export const isPermissionDenied = (error) => String(error?.code || '').replace(/^firestore\//, '') === 'permission-denied'
