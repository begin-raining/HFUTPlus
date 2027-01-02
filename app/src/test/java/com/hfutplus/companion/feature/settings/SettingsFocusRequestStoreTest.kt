package com.hfutplus.companion.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFocusRequestStoreTest {
    @Test
    fun requestThenConsumeClearsOnlyMatchingFocus() {
        val store = SettingsFocusRequestStore()

        store.request(SettingsFocus.SEMESTER)
        assertEquals(SettingsFocus.SEMESTER, store.request.value)

        store.consume(SettingsFocus.ASSISTANT)
        assertEquals(SettingsFocus.SEMESTER, store.request.value)

        store.consume(SettingsFocus.SEMESTER)
        assertNull(store.request.value)
    }

    @Test
    fun focusMapsToVisibleSettingsSections() {
        SettingsFocus.entries.forEach { focus ->
            assertTrue(focus.section in SettingsSection.entries)
        }
        assertEquals(SettingsSection.SEMESTER, SettingsFocus.SEMESTER.section)
        assertEquals(SettingsSection.CAMPUS_CARD, SettingsFocus.CAMPUS_CARD.section)
        assertEquals(SettingsSection.UTILITY, SettingsFocus.UTILITY.section)
        assertEquals(SettingsSection.NOTIFICATIONS, SettingsFocus.NOTIFICATIONS.section)
        assertEquals(SettingsSection.ASSISTANT, SettingsFocus.ASSISTANT.section)
    }
}
