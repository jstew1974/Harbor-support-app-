package com.example.core

/**
 * Centralized toggle for temporary Review Mode and Partner Read-Only Preview.
 *
 * - Set [PARTNER_READ_ONLY_MODE] to `false` once partner feedback is collected
 *   to unfreeze settings, inputs, WorkManager reminders, and live Gemini AI.
 * - Set [ALLOW_REVIEW_BYPASS] to `false` before publishing to reinstate the
 *   mandatory Google Sign-In gate across the entire app.
 */
object ReviewModeConfig {
    const val ALLOW_REVIEW_BYPASS: Boolean = true
    const val PARTNER_READ_ONLY_MODE: Boolean = true
    const val REVIEW_USER_ID: String = "local_review_user"
    const val READ_ONLY_LOCK_MESSAGE: String =
        "Read-only partner preview — settings and entries are locked for review."
}
