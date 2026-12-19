package com.hh.sweepscape.content

/** Head pitch in radians. Never open the second panel at the pose used to finish a chore. */
internal class LookDownReview {
    private var rest: Float? = null
    private var showing = false

    fun sample(active: Boolean, pitch: Float): Boolean {
        if (!active) {
            rest = null
            showing = false
            return false
        }
        // Looking level again after sweeping resets the comfortable reference.
        val reference = maxOf(rest ?: pitch, pitch).coerceAtMost(0f)
        rest = reference
        val threshold = minOf(-.48f, reference - .38f)
        showing = pitch < threshold + (if (showing) .12f else 0f)
        return showing
    }
}
