package com.fearmikey.projectreporter.ui.screen

import java.util.UUID

/** The fields of the New / Edit site report form, as typed (not yet trimmed). */
data class ProjectFormFields(
    val projectNumber: String = "",
    val projectName: String = "",
    val clientCompany: String = "",
    val poc: String = "",
    val pocPhone: String = "",
    val preparedBy: String = "",
    val preparedByPhone: String = "",
    val summary: String = ""
) {
    fun trimmed() = ProjectFormFields(
        projectNumber = projectNumber.trim(),
        projectName = projectName.trim(),
        clientCompany = clientCompany.trim(),
        poc = poc.trim(),
        pocPhone = pocPhone.trim(),
        preparedBy = preparedBy.trim(),
        preparedByPhone = preparedByPhone.trim(),
        summary = summary.trim()
    )

    /** For rememberSaveable (rotation, process death). */
    fun toList(): List<String> =
        listOf(projectNumber, projectName, clientCompany, poc, pocPhone, preparedBy, preparedByPhone, summary)

    companion object {
        fun fromList(values: List<String>) = ProjectFormFields(
            projectNumber = values[0],
            projectName = values[1],
            clientCompany = values[2],
            poc = values[3],
            pocPhone = values[4],
            preparedBy = values[5],
            preparedByPhone = values[6],
            summary = values[7]
        )
    }
}

/** Pure rules of the site report form, kept out of the composable so JVM tests cover them. */
object ProjectFormLogic {
    const val NAME_REQUIRED_CREATE = "Enter a project name to create the report"
    const val NAME_REQUIRED_SAVE = "Enter a project name to save"
    const val PROJECT_NUMBER_IN_USE = "Project Number already in use (check the Recycle Bin too)"

    /** Create/Save is enabled only once Project Name has some non-space text. */
    fun canSubmit(fields: ProjectFormFields): Boolean = fields.projectName.isNotBlank()

    /**
     * Why Create/Save is disabled, shown under Project Name. Only after the user has touched the
     * field, so a fresh form doesn't open with an error.
     */
    fun nameSupportingText(fields: ProjectFormFields, nameTouched: Boolean, isEdit: Boolean): String? =
        if (nameTouched && !canSubmit(fields)) {
            if (isEdit) NAME_REQUIRED_SAVE else NAME_REQUIRED_CREATE
        } else null

    /**
     * True when closing would lose something the user typed. Leading/trailing spaces don't count:
     * they are trimmed on save anyway.
     */
    fun isDirty(current: ProjectFormFields, original: ProjectFormFields): Boolean =
        current.trimmed() != original.trimmed()

    /** Fields a new report starts with: "Prepared by" name and phone come from the profile. */
    fun newReportFields(profileName: String?, profilePhone: String?) = ProjectFormFields(
        preparedBy = profileName.orEmpty(),
        preparedByPhone = profilePhone.orEmpty()
    )

    /** Fields an edit starts with. A project without a typed number shows an empty number field. */
    fun editFields(
        displayProjectNumber: String?,
        projectName: String,
        clientCompany: String,
        poc: String,
        pocPhone: String,
        preparedBy: String,
        preparedByPhone: String,
        summary: String
    ) = ProjectFormFields(
        projectNumber = displayProjectNumber.orEmpty(),
        projectName = projectName,
        clientCompany = clientCompany,
        poc = poc,
        pocPhone = pocPhone,
        preparedBy = preparedBy,
        preparedByPhone = preparedByPhone,
        summary = summary
    )

    /** Id for a new report: the typed number, or a generated one when it was left empty. */
    fun newProjectId(typedNumber: String, randomId: () -> String = { UUID.randomUUID().toString() }): String {
        val typed = typedNumber.trim()
        return typed.ifBlank { "proj_${randomId()}" }
    }

    /**
     * Id after an edit: the typed number; when it was cleared, keep a generated id unchanged, and
     * give a project that had a typed number a fresh generated one (so the number disappears).
     */
    fun editedProjectId(
        typedNumber: String,
        currentProjectId: String,
        currentDisplayNumber: String?,
        randomId: () -> String = { UUID.randomUUID().toString() }
    ): String {
        val typed = typedNumber.trim()
        return when {
            typed.isNotBlank() -> typed
            currentDisplayNumber == null -> currentProjectId
            else -> "proj_${randomId()}"
        }
    }
}
