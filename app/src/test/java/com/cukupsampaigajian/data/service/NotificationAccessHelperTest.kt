package com.cukupsampaigajian.data.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAccessHelperTest {
    private val component = "com.cukupsampaigajian/com.cukupsampaigajian.data.service.SpendingNotificationListenerService"

    @Test
    fun grantedWhenListedAmongOthers() {
        val enabled = "com.other/com.other.Listener:$component"
        assertTrue(NotificationAccessHelper.isListenerEnabled(enabled, component))
    }

    @Test
    fun grantedIgnoringCase() {
        assertTrue(NotificationAccessHelper.isListenerEnabled(component.uppercase(), component))
    }

    @Test
    fun notGrantedWhenNullOrEmpty() {
        assertFalse(NotificationAccessHelper.isListenerEnabled(null, component))
        assertFalse(NotificationAccessHelper.isListenerEnabled("", component))
    }

    @Test
    fun notGrantedForOtherListeners() {
        assertFalse(NotificationAccessHelper.isListenerEnabled("com.other/com.other.Listener", component))
    }

    @Test
    fun notGrantedForPartialMatch() {
        assertFalse(NotificationAccessHelper.isListenerEnabled("com.cukupsampaigajian/com.cukupsampaigajian.data.service", component))
    }
}
