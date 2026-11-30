package com.momken.health.ui

/** Shows release notes on a fresh install and once after each app version change. */
fun shouldShowWhatsNew(lastSeenVersion: String?, currentVersion: String): Boolean =
    lastSeenVersion != currentVersion
