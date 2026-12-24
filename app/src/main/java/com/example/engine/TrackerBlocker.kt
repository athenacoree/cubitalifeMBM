package com.example.engine

import android.net.Uri
import com.example.model.isOfficialCubitaHost

/**
 * Curated third-party ad, analytics, and telemetry domain blocker.
 * Never blocks official Cubita Life hosts, payment processors, auth providers, or core CDNs.
 */
object TrackerBlocker {
  private val blockedHostSuffixes = listOf(
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "googletagmanager.com",
    "googletagservices.com",
    "googleadservices.com",
    "analytics.google.com",
    "connect.facebook.net",
    "facebook.com/tr",
    "hotjar.com",
    "clarity.ms",
    "mixpanel.com",
    "segment.io",
    "segment.com",
    "amplitude.com",
    "sentry.io",
    "bugsnag.com",
    "newrelic.com",
    "nr-data.net",
    "tiktokw.us",
    "analytics.tiktok.com",
    "ads-twitter.com",
    "scorecardresearch.com",
    "quantserve.com",
    "criteo.com",
    "taboola.com",
    "outbrain.com",
    "popads.net",
    "propellerads.com",
    "adnxs.com",
    "pubmatic.com",
    "rubiconproject.com",
    "matomo.cloud",
    "plausible.io",
    "mc.yandex.ru",
    "cloudflareinsights.com",
  )

  private val blockedPathHints = listOf(
    "/gtag/js",
    "/gtm.js",
    "/fbevents.js",
    "/pixel.gif",
    "/beacon.min.js",
    "/collect?v=2",
  )

  fun shouldBlock(uri: Uri): Boolean {
    val host = uri.host?.lowercase() ?: return false
    if (isOfficialCubitaHost(host)) return false
    if (host.contains("stripe") || host.contains("challenges.cloudflare") || host.contains("recaptcha")) {
      return false
    }

    if (blockedHostSuffixes.any { suffix -> host == suffix || host.endsWith(".$suffix") }) {
      return true
    }

    val pathAndQuery = (uri.encodedPath ?: "") + (uri.encodedQuery?.let { "?$it" } ?: "")
    return blockedPathHints.any { hint -> pathAndQuery.contains(hint, ignoreCase = true) }
  }
}
