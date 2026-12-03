package de.solvex.plansync.domain

/** Eine Kopplung darf keine bestehenden Pläne durch einen anderen Speicherpfad ausblenden. */
internal object PartnerLinkPolicy {
    data class Group(val id: String, val members: Set<String>, val hasSchedules: Boolean = false)

    fun group(uid: String, stored: String?): String = stored?.takeIf { it.isNotBlank() } ?: uid

    fun select(uid: String, partner: String, ownGroup: String, fromGroup: String?, groups: List<Group>): String {
        val pair = setOf(uid, partner)
        val shared = groups.filter { it.members.containsAll(pair) }.map { it.id }.distinct()
        // Ein aktiver gemeinsamer Pfad bleibt auch bei wiederholten Anfragen unverändert.
        if (ownGroup == fromGroup && ownGroup in shared) return ownGroup
        if (shared.size == 1) return shared.single()
        val occupied = groups.filter { it.id in shared && it.hasSchedules }.map { it.id }.distinct()
        if (occupied.size == 1) return occupied.single()
        if (shared.size > 1) throw PartnerLinkFailure("Es gibt mehrere frühere Verbindungen. Die Dienstpläne bleiben unverändert; die Verbindung konnte nicht eindeutig wiederhergestellt werden.")
        if (groups.any { it.id == ownGroup && it.members.any { member -> member !in pair } }) {
            throw PartnerLinkFailure("Es besteht bereits eine Verbindung zu einer anderen Person. Die Verbindung wurde nicht geändert.")
        }
        return ownGroup
    }

    fun requireVisiblePlan(source: String, target: String, hasShifts: Boolean) {
        if (source != target && hasShifts) {
            throw PartnerLinkFailure("Vorhandene Dienstpläne liegen getrennt. Die Verbindung wurde nicht geändert, damit keine Einträge ausgeblendet werden.")
        }
    }

    fun requireCurrentRequest(source: String?, current: String, target: String) {
        if (source != null && source != current && current != target) {
            throw PartnerLinkFailure("Diese Anfrage gehört zu einer früheren Verbindung. Bitte sende eine neue Anfrage; dein Dienstplan bleibt unverändert.")
        }
    }
}

internal class PartnerLinkFailure(message: String) : RuntimeException(message)
