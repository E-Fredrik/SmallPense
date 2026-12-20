package com.cukupsampaigajian.data.service

object NotificationFilter {
    val ALLOWED_PACKAGES: Map<String, String> = mapOf(
        "com.bca" to "BCA Mobile",
        "id.co.bankmandiri.livin" to "Livin by Mandiri",
        "com.gojek.app" to "GoPay",
        "ovo.id" to "OVO",
        "id.dana" to "DANA",
        "com.shopee.id" to "ShopeePay"
    )

    fun isAllowedPackage(packageName: String?): Boolean =
        packageName != null && packageName in ALLOWED_PACKAGES

    fun shouldHandle(captureEnabled: Boolean, packageName: String?): Boolean =
        captureEnabled && isAllowedPackage(packageName)
}
