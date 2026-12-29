package com.tapoff.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityUtilsTest {

    private val flattened = "com.tapoff.app/com.tapoff.app.PowerAccessibilityService"
    private val shortFlattened = "com.tapoff.app/.PowerAccessibilityService"

    @Test
    fun isComponentInEnabledList_matchesFullAndShortComponentNames() {
        assertTrue(
            AccessibilityUtils.isComponentInEnabledList(
                enabledSetting = "com.other/Svc:$flattened",
                flattened = flattened,
                shortFlattened = shortFlattened
            )
        )
        assertTrue(
            AccessibilityUtils.isComponentInEnabledList(
                enabledSetting = " $shortFlattened ",
                flattened = flattened,
                shortFlattened = shortFlattened
            )
        )
    }

    @Test
    fun isComponentInEnabledList_returnsFalseWhenMissingOrBlank() {
        assertFalse(
            AccessibilityUtils.isComponentInEnabledList(
                enabledSetting = "",
                flattened = flattened,
                shortFlattened = shortFlattened
            )
        )
        assertFalse(
            AccessibilityUtils.isComponentInEnabledList(
                enabledSetting = "com.other/com.other.OtherService",
                flattened = flattened,
                shortFlattened = shortFlattened
            )
        )
    }
}
