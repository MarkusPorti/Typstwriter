package net.exinho.typstwriter.tinymist

import java.util.concurrent.TimeUnit

/** When to look for Tinymist updates and when to tell the user about one. Free of IDE dependencies. */
object TinymistUpdatePolicy {
    val CHECK_INTERVAL_MS: Long = TimeUnit.HOURS.toMillis(24)

    /** Whether the last automatic check (epoch millis, 0 = never) is long enough ago. */
    fun isCheckDue(lastCheckMillis: Long, nowMillis: Long): Boolean =
        lastCheckMillis <= 0 || nowMillis - lastCheckMillis >= CHECK_INTERVAL_MS || nowMillis < lastCheckMillis

    /**
     * Whether to offer [latest]: it must be newer than what is installed, and not a version the
     * user chose to ignore (an explicit check by the user offers ignored versions anyway). If the
     * installed version is unknown (e.g. a build that does not report it), only an explicit check
     * offers it, so the automatic check does not nag every day.
     */
    fun shouldOffer(installed: TinymistVersion?, latest: TinymistVersion, ignored: TinymistVersion?, explicit: Boolean): Boolean {
        if (installed == null) return explicit
        if (latest <= installed) return false
        return explicit || ignored == null || latest > ignored
    }
}
