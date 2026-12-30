package com.fearmikey.projectreporter.util

/**
 * Field labels for the person who prepares reports.
 *
 * Earlier versions built labels from the profile role ("Owner Phone", "Field Inspection Engineer
 * Name"), which read oddly for long or unusual roles. Form labels are now fixed, plain wording;
 * the role is still saved and shown where it describes the person (profile, exports). The `role`
 * parameters stay so existing callers keep compiling.
 */
object RoleLabels {
    private const val MAX_ROLE_LENGTH = 32

    const val YOUR_NAME = "Your name"
    const val YOUR_PHONE = "Your phone"
    const val PREPARED_BY = "Prepared by"

    /** Title-cased role, or null if no usable role is set. */
    fun roleTitle(role: String?): String? {
        val trimmed = role?.trim()?.replace(Regex("\\s+"), " ")
        if (trimmed.isNullOrEmpty() || trimmed.length > MAX_ROLE_LENGTH) return null
        return trimmed.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercaseChar() }
        }
    }

    /** Label for the profile owner's own name field (onboarding / profile editing). */
    @Suppress("UNUSED_PARAMETER")
    fun yourNameLabel(role: String? = null): String = YOUR_NAME

    /** Label for the person preparing a report (project dialogs). */
    @Suppress("UNUSED_PARAMETER")
    fun nameLabel(role: String? = null): String = PREPARED_BY

    /** Label for the preparer's own phone number (onboarding, profile and project dialogs). */
    @Suppress("UNUSED_PARAMETER")
    fun phoneLabel(role: String? = null): String = YOUR_PHONE

    /** Short label used in exported report tables. */
    fun exportPhoneLabel(role: String?): String = roleTitle(role)?.let { "$it Phone" } ?: "Contact Phone"

    /** Prefix shown before the preparer's name on project cards. */
    @Suppress("UNUSED_PARAMETER")
    fun cardPrefix(role: String? = null): String = PREPARED_BY
}
