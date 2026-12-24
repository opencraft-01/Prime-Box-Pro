package com.primebox.app.pro.data.common

import com.primebox.app.pro.core.gifts.SupporterConfig

/**
 * App-level alias over shared [SupporterConfig] so Mobile, TV, and future
 * Desktop editions share identical provider URLs and Option A tier constants.
 */
object DonationConfig {
    const val PATREON_URL = SupporterConfig.PATREON_URL
    const val KOFI_URL = SupporterConfig.KOFI_URL
    const val GITHUB_SPONSORS_URL = SupporterConfig.GITHUB_SPONSORS_URL
    const val COOLDOWN_MS = SupporterConfig.COOLDOWN_MS

    fun buildPatreonUrl(): String = SupporterConfig.buildPatreonUrl()

    fun buildKofiUrl(): String = SupporterConfig.buildKofiUrl()

    fun buildGithubSponsorsUrl(): String = SupporterConfig.buildGithubSponsorsUrl()
}
