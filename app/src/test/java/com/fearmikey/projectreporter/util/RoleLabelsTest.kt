package com.fearmikey.projectreporter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoleLabelsTest {

    @Test
    fun formLabelsNoLongerRepeatTheRole() {
        for (role in listOf(null, "", "Owner", "Field Inspection Engineer", "site inspector")) {
            assertEquals("Your name", RoleLabels.yourNameLabel(role))
            assertEquals("Your phone", RoleLabels.phoneLabel(role))
            assertEquals("Prepared by", RoleLabels.nameLabel(role))
            assertEquals("Prepared by", RoleLabels.cardPrefix(role))
        }
    }

    @Test
    fun roleTitleStillTitleCasesShortRoles() {
        assertEquals("Site Inspector", RoleLabels.roleTitle("  site   inspector "))
        assertNull(RoleLabels.roleTitle("   "))
        assertNull(RoleLabels.roleTitle("x".repeat(33)))
    }

    @Test
    fun exportLabelIsUnchangedHere() {
        // The PDF/DOCX wording is changed on the export side, not by the form label fix.
        assertEquals("Owner Phone", RoleLabels.exportPhoneLabel("owner"))
        assertEquals("Contact Phone", RoleLabels.exportPhoneLabel(null))
    }
}
