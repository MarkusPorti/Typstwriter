package net.exinho.typstwriter.preview

/**
 * Limits scroll sync requests to one per [intervalMs] while still sending *during* continuous
 * scrolling. A debounce would wait for a pause, which never comes while a touchpad keeps sending
 * small scroll events, so the preview would only move after scrolling stopped.
 *
 * The first request after a pause is sent right away; later ones are coalesced into one send at
 * the end of the interval, which then uses the latest position. Not thread-safe (EDT only).
 */
class ScrollThrottle(private val intervalMs: Long, private val now: () -> Long = System::currentTimeMillis) {
    private var lastSent = Long.MIN_VALUE / 2
    private var scheduled = false

    /**
     * Registers a request. Returns the delay after which the caller must send (and then call
     * [sent]), or `null` if a send is already scheduled that will pick up the latest position.
     */
    fun request(): Long? {
        if (scheduled) return null
        scheduled = true
        return (lastSent + intervalMs - now()).coerceAtLeast(0)
    }

    /** Must be called when the scheduled send happened. */
    fun sent() {
        scheduled = false
        lastSent = now()
    }
}
