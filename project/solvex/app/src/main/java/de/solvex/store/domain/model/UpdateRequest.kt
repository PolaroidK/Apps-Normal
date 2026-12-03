package de.solvex.store.domain.model

/** A user's request is bound to a package and version, never to the visible screen. */
data class UpdateRequest(
    val packageName: String,
    val appName: String,
    val versionCode: Long,
    val downloadId: Long,
    val createdAt: Long,
    val state: State = State.DOWNLOADING,
    val sessionId: Int = -1,
    val confirmationUri: String = "",
    val error: String = ""
) {
    enum class State { DOWNLOADING, READY, INSTALLING, CONFIRMATION, PERMISSION, ERROR }

    fun isComplete(installedVersion: Long): Boolean = versionCode > 0 && installedVersion >= versionCode

    companion object {
        /** Only one system installation may be active; cancellation never restarts itself. */
        fun nextReady(requests: List<UpdateRequest>, selfPackage: String): UpdateRequest? {
            if (requests.any { it.state == State.INSTALLING || it.state == State.CONFIRMATION }) return null
            return requests.filter { it.state == State.READY }
                .filter { candidate ->
                    candidate.packageName != selfPackage ||
                        requests.none { it.packageName != selfPackage && it.state != State.ERROR }
                }
                .sortedWith(compareBy<UpdateRequest> { it.packageName == selfPackage }.thenBy { it.createdAt })
                .firstOrNull()
        }
    }
}
