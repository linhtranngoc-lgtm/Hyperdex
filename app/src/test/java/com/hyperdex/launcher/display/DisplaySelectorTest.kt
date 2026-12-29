package com.hyperdex.launcher.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplaySelectorTest {
    @Test
    fun ignoresDefaultOffAndPrivateVirtualDisplaysAndPrefersPresentationDisplay() {
        val candidates = listOf(
            DisplayCandidate(displayId = 0, isOff = false, isPrivate = false, isPresentation = false),
            DisplayCandidate(displayId = 24, isOff = false, isPrivate = true, isPresentation = false),
            DisplayCandidate(displayId = 26, isOff = false, isPrivate = true, isPresentation = false),
            DisplayCandidate(displayId = 12, isOff = false, isPrivate = false, isPresentation = false),
            DisplayCandidate(displayId = 9, isOff = false, isPrivate = false, isPresentation = true),
            DisplayCandidate(displayId = 10, isOff = true, isPrivate = false, isPresentation = true)
        )
        assertEquals(9, DisplaySelector.selectExternal(candidates)?.displayId)
    }

    @Test
    fun returnsNullWhenOnlyDefaultAndPrivateDisplaysExist() {
        val candidates = listOf(
            DisplayCandidate(displayId = 0, isOff = false, isPrivate = false, isPresentation = false),
            DisplayCandidate(displayId = 15, isOff = false, isPrivate = true, isPresentation = false)
        )
        assertNull(DisplaySelector.selectExternal(candidates))
    }
}
