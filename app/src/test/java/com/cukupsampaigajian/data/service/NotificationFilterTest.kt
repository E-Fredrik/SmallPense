package com.cukupsampaigajian.data.service

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {
    @After
    fun clearHandler() {
        NotificationPipeline.handler = null
    }

    @Test
    fun allowedBankAndWalletPackages() {
        listOf("com.bca", "id.co.bankmandiri.livin", "com.gojek.app", "ovo.id", "id.dana", "com.shopee.id")
            .forEach { assertTrue(it, NotificationFilter.isAllowedPackage(it)) }
    }

    @Test
    fun otherPackagesAndNullAreRejected() {
        assertFalse(NotificationFilter.isAllowedPackage("com.whatsapp"))
        assertFalse(NotificationFilter.isAllowedPackage("com.bca.fake"))
        assertFalse(NotificationFilter.isAllowedPackage(""))
        assertFalse(NotificationFilter.isAllowedPackage(null))
    }

    @Test
    fun captureOffBlocksEvenAllowedPackages() {
        assertFalse(NotificationFilter.shouldHandle(false, "com.bca"))
        assertTrue(NotificationFilter.shouldHandle(true, "com.bca"))
        assertFalse(NotificationFilter.shouldHandle(true, "com.whatsapp"))
    }

    @Test
    fun dispatchReachesRegisteredHandler() {
        val received = mutableListOf<IncomingNotification>()
        NotificationPipeline.handler = NotificationHandler { received += it }
        val notification = IncomingNotification("com.bca", "Transaksi", "Pembayaran Rp25.000", 1L)
        runBlocking { NotificationPipeline.dispatch(notification) }
        assertEquals(listOf(notification), received)
    }

    @Test
    fun dispatchWithoutHandlerDoesNothing() {
        NotificationPipeline.handler = null
        runBlocking { NotificationPipeline.dispatch(IncomingNotification("com.bca", "", "", 0L)) }
    }
}
