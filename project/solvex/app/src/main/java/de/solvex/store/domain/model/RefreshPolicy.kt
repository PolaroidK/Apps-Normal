package de.solvex.store.domain.model

/** Uses monotonic time; failures never advance the successful-check window. */
class RefreshPolicy {
    private var lastSuccess: Long? = null
    fun isDue(now: Long): Boolean = lastSuccess?.let { now - it >= 5 * 60_000L } ?: true
    fun recordSuccess(now: Long) { lastSuccess = now }
}
