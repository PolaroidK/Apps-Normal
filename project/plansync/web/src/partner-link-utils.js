/**
 * Gruppenwahl beim Koppeln, gleichbedeutend mit PartnerLinkPolicy.kt der
 * Android-App. Eine Kopplung darf keine bestehenden Pläne durch einen anderen
 * Speicherpfad ausblenden. Fehler tragen eine deutsche Meldung für Nutzer.
 */

export const profileGroup = (uid, stored) => (typeof stored === 'string' && stored.trim() ? stored : uid)

/** @param groups Liste aus { id, members: Set, hasSchedules } */
export function selectPartnerGroup(uid, partner, ownGroup, fromGroup, groups) {
  const pair = [uid, partner]
  const shared = [...new Set(groups.filter((group) => pair.every((id) => group.members.has(id))).map((group) => group.id))]
  // Ein aktiver gemeinsamer Pfad bleibt auch bei wiederholten Anfragen unverändert.
  if (ownGroup === fromGroup && shared.includes(ownGroup)) return ownGroup
  if (shared.length === 1) return shared[0]
  const occupied = [...new Set(groups.filter((group) => shared.includes(group.id) && group.hasSchedules).map((group) => group.id))]
  if (occupied.length === 1) return occupied[0]
  if (shared.length > 1) throw new Error('Es gibt mehrere frühere Verbindungen. Die Dienstpläne bleiben unverändert; die Verbindung konnte nicht eindeutig wiederhergestellt werden.')
  if (groups.some((group) => group.id === ownGroup && [...group.members].some((member) => !pair.includes(member)))) {
    throw new Error('Es besteht bereits eine Verbindung zu einer anderen Person. Die Verbindung wurde nicht geändert.')
  }
  return ownGroup
}

export function requireVisiblePlan(source, target, hasShifts) {
  if (source !== target && hasShifts) {
    throw new Error('Vorhandene Dienstpläne liegen getrennt. Die Verbindung wurde nicht geändert, damit keine Einträge ausgeblendet werden.')
  }
}

export function requireCurrentRequest(source, current, target) {
  if (source != null && source !== current && current !== target) {
    throw new Error('Diese Anfrage gehört zu einer früheren Verbindung. Bitte sende eine neue Anfrage; dein Dienstplan bleibt unverändert.')
  }
}

/** Gültige Dokumentkennung oder Fehler, wie identifier() in PartnerLinkRepository.kt. */
export function requireIdentifier(value) {
  if (typeof value === 'string' && value.trim() && !value.includes('/')) return value
  throw new Error('Die Verbindungsanfrage ist ungültig. Bitte sende eine neue Anfrage.')
}
