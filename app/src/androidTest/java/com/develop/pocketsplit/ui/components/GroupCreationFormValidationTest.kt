package com.develop.pocketsplit.ui.components

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupCreationFormValidationTest {

    @Test
    fun acceptsGroupWithAtLeastTwoNamedParticipants() {
        val result = GroupCreationFormValidator.validate("Viaje", listOf("Ana", "Luis"))

        assertTrue(result.isValid)
        assertFalse(result.groupNameMissing)
        assertEquals(listOf(false, false), result.participantNameMissing)
        assertFalse(result.tooFewParticipants)
    }

    @Test
    fun rejectsMissingGroupNameAndBlankParticipantNames() {
        val result = GroupCreationFormValidator.validate("  ", listOf("Ana", " "))

        assertFalse(result.isValid)
        assertTrue(result.groupNameMissing)
        assertEquals(listOf(false, true), result.participantNameMissing)
        assertFalse(result.tooFewParticipants)
    }

    @Test
    fun requiresAtLeastTwoParticipants() {
        val result = GroupCreationFormValidator.validate("Viaje", listOf("Ana"))

        assertFalse(result.isValid)
        assertTrue(result.tooFewParticipants)
    }
}
