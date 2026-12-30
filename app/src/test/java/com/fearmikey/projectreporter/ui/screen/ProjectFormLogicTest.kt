package com.fearmikey.projectreporter.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectFormLogicTest {

    @Test
    fun submitNeedsANonBlankProjectName() {
        assertFalse(ProjectFormLogic.canSubmit(ProjectFormFields()))
        assertFalse(ProjectFormLogic.canSubmit(ProjectFormFields(projectName = "   ")))
        assertFalse(ProjectFormLogic.canSubmit(ProjectFormFields(projectNumber = "P-1", clientCompany = "Acme")))
        assertTrue(ProjectFormLogic.canSubmit(ProjectFormFields(projectName = "Roof survey")))
    }

    @Test
    fun nameHintAppearsOnlyAfterTheFieldWasTouched() {
        val empty = ProjectFormFields()
        assertNull(ProjectFormLogic.nameSupportingText(empty, nameTouched = false, isEdit = false))
        assertEquals(
            ProjectFormLogic.NAME_REQUIRED_CREATE,
            ProjectFormLogic.nameSupportingText(empty, nameTouched = true, isEdit = false)
        )
        assertEquals(
            ProjectFormLogic.NAME_REQUIRED_SAVE,
            ProjectFormLogic.nameSupportingText(empty, nameTouched = true, isEdit = true)
        )
        assertNull(ProjectFormLogic.nameSupportingText(ProjectFormFields(projectName = "A"), nameTouched = true, isEdit = false))
    }

    @Test
    fun newReportPrefillsPreparedByFromTheProfileAndIsNotDirty() {
        val start = ProjectFormLogic.newReportFields("Pat Smith", "555-0100")
        assertEquals("Pat Smith", start.preparedBy)
        assertEquals("555-0100", start.preparedByPhone)
        assertEquals("", start.projectName)
        assertFalse(ProjectFormLogic.isDirty(start, start))
        assertEquals(ProjectFormFields(), ProjectFormLogic.newReportFields(null, null))
    }

    @Test
    fun anyRealEditMakesTheFormDirty() {
        val start = ProjectFormLogic.newReportFields("Pat", "")
        val changes = listOf<(ProjectFormFields) -> ProjectFormFields>(
            { it.copy(projectNumber = "1") },
            { it.copy(projectName = "x") },
            { it.copy(clientCompany = "x") },
            { it.copy(poc = "x") },
            { it.copy(pocPhone = "1") },
            { it.copy(preparedBy = "Sam") },
            { it.copy(preparedByPhone = "1") },
            { it.copy(summary = "Gate code 1234") }
        )
        changes.forEach { change -> assertTrue(ProjectFormLogic.isDirty(change(start), start)) }
    }

    @Test
    fun whitespaceOnlyChangesAreNotDirty() {
        val start = ProjectFormFields(projectName = "Roof", preparedBy = "Pat")
        assertFalse(ProjectFormLogic.isDirty(start.copy(projectName = "Roof  ", summary = "\n"), start))
    }

    @Test
    fun editStartsFromTheStoredProject() {
        val start = ProjectFormLogic.editFields(
            displayProjectNumber = null,
            projectName = "Roof",
            clientCompany = "Acme",
            poc = "Lee",
            pocPhone = "555",
            preparedBy = "Pat",
            preparedByPhone = "556",
            summary = "Visitor access at gate 2"
        )
        assertEquals("", start.projectNumber)
        assertEquals("Visitor access at gate 2", start.summary)
        assertEquals("555", start.pocPhone)
    }

    @Test
    fun newProjectIdUsesTheTypedNumberOrGeneratesOne() {
        assertEquals("P-42", ProjectFormLogic.newProjectId("  P-42 ") { "x" })
        assertEquals("proj_abc", ProjectFormLogic.newProjectId("   ") { "abc" })
    }

    @Test
    fun editedProjectIdMatchesTheOldEditDialog() {
        // Typed number wins.
        assertEquals("P-2", ProjectFormLogic.editedProjectId(" P-2 ", "P-1", "P-1") { "x" })
        // Generated id, number left empty: unchanged (no rename).
        assertEquals("proj_old", ProjectFormLogic.editedProjectId("", "proj_old", null) { "x" })
        // Typed number cleared: a fresh generated id, so the number disappears.
        assertEquals("proj_new", ProjectFormLogic.editedProjectId("", "P-1", "P-1") { "new" })
    }

    @Test
    fun fieldsRoundTripThroughTheSaveableList() {
        val fields = ProjectFormFields("1", "2", "3", "4", "5", "6", "7", "8")
        assertEquals(fields, ProjectFormFields.fromList(fields.toList()))
        assertEquals(8, fields.toList().size)
    }

    @Test
    fun trimmedTrimsEveryField() {
        val fields = ProjectFormFields(" 1 ", " 2 ", " 3 ", " 4 ", " 5 ", " 6 ", " 7 ", " 8 ")
        assertEquals(ProjectFormFields("1", "2", "3", "4", "5", "6", "7", "8"), fields.trimmed())
    }
}
