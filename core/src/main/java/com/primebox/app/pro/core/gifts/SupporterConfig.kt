package com.primebox.app.pro.core.gifts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder
import java.util.Locale

enum class SupportProviderId(
    val wireKey: String,
    val shortTag: String,
) {
    PATREON("patreon", "PATREON"),
    KOFI("kofi", "KO-FI"),
    GITHUB_SPONSORS("github", "GH SPONSORS"),
}

@Serializable
data class SupportProviderSpec(
    val id: String,
    val name: String,
    @SerialName("short_name") val shortName: String = name,
    val url: String = "",
    @SerialName("short_url") val shortUrl: String? = null,
    val region: String = "global",
    @SerialName("fee_note") val feeNote: String? = null,
    @SerialName("zero_fee") val zeroFee: Boolean = false,
    val enabled: Boolean = true,
    @SerialName("supports_membership") val supportsMembership: Boolean = true,
    @SerialName("supports_one_time") val supportsOneTime: Boolean = true,
    @SerialName("supports_auto_verify") val supportsAutoVerify: Boolean = true,
    @SerialName("payment_methods") val paymentMethods: List<String> = emptyList(),
    @SerialName("brand_style") val brandStyle: String = "neutral",
    @SerialName("display_order") val displayOrder: Int = 50,
    @SerialName("qr_path") val qrPath: String? = null,
)

@Serializable
data class RemoteSupportConfigPayload(
    val version: Int = 1,
    val providers: List<SupportProviderSpec> = emptyList(),
)

data class SupporterTierSpec(
    val id: String,
    val priceTag: String,
    val title: String,
    val hint: String?,
    val oneTimeMinUsd: Double,
    val oneTimeMaxExclusiveUsd: Double?,
    val includesMembership: Boolean,
)

data class SupporterMembershipSpec(
    val id: String,
    val priceTag: String,
    val title: String,
    val hint: String?,
    val monthlyUsd: Double,
    val annualUsd: Double,
)

/**
 * Single cross-platform source of truth for PrimeBox supporter providers,
 * URLs, Option A tier pricing, verified payment method tags, and display helpers.
 * Shared across Mobile, Android TV, and future Desktop editions.
 */
object SupporterConfig {
    val PATREON_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQrKilxEAAvLjgxMU4CNDFyGyoUCTQsND8t")
    val BUY_ME_A_COFFEE_URL = ""
    val KOFI_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ3MnM5CU84MzBxKwgEOi4+LDoBAi8zLzkqGQ==")
    val KOFI_SHORT_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ3MnM5CU84MzBxB1Y2aW4eFBdVOQ==")
    val GITHUB_SPONSORS_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ7NCo3FQN1PzIzcBMRNDIuMS0TTg80OB8NIxM+PT4qMBImDgU=")
    val GRAM_TON_ADDRESS = com.primebox.app.pro.core.security.ObfStr.d("Dg0cGTAtJC8kaGscFRdiMQ9tDS4wPBI3LWgQCDxxa2YnEzI4FSgkGU0DIhENahkT")
    val GRAM_TON_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ9LS5xFA41Nzg7LwUTdT8yM3AUEzoyLjg6Ek4ODRwZMC0kLyRoaxwVF2IxD20NLjA8EjctaBAIPHFrZicTMjgVKCQZTQMiEQ1qGRM=")
    val RAZORPAY_SUPPORT_URL = ""
    val SUPPORT_CONFIG_ENDPOINT = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ5KCo3DxEyPS9zOAkHLy9zLToIBjowKz8xEwlsbWtwKA8TMDkvLXEEBC1zLisvEA4pKHI9MA4HMjs=")
    const val COOLDOWN_MS = 6L * 60L * 60L * 1000L

    const val TIER_LEGEND_PRICE_TAG = "\$25+"
    const val TIER_SUPPORTER_PLUS_PRICE_TAG = "\$10–\$24.99"
    const val TIER_SUPPORTER_PRICE_TAG = "\$3–\$9.99"
    const val MEMBERSHIP_MEMBER_PRICE_TAG = "\$5/mo"
    const val MEMBERSHIP_MEMBER_PLUS_PRICE_TAG = "\$10/mo"

    // Legacy constant aliases kept for source compatibility
    const val TIER_FULL_VAULT_PRICE_TAG = TIER_LEGEND_PRICE_TAG
    const val TIER_CURATOR_PRICE_TAG = TIER_SUPPORTER_PLUS_PRICE_TAG
    const val TIER_STARTER_PRICE_TAG = TIER_SUPPORTER_PRICE_TAG

    val DEFAULT_PROVIDERS: List<SupportProviderSpec> = listOf(
        SupportProviderSpec(
            id = "kofi",
            name = "Ko-fi",
            shortName = "Ko-fi",
            url = KOFI_URL,
            shortUrl = KOFI_SHORT_URL,
            region = "global",
            feeNote = "0% tip fee",
            zeroFee = true,
            enabled = true,
            supportsMembership = true,
            supportsOneTime = true,
            supportsAutoVerify = true,
            paymentMethods = listOf("paypal"),
            brandStyle = "kofi",
            displayOrder = 10,
            qrPath = "screenshots/kofi-qr.png",
        ),
        SupportProviderSpec(
            id = "patreon",
            name = "Patreon",
            shortName = "Patreon",
            url = PATREON_URL,
            region = "global",
            feeNote = "Cards & PayPal",
            zeroFee = false,
            enabled = true,
            supportsMembership = true,
            supportsOneTime = false,
            supportsAutoVerify = true,
            paymentMethods = listOf("visa", "mastercard", "amex", "discover", "paypal"),
            brandStyle = "patreon",
            displayOrder = 20,
            qrPath = null,
        ),
        SupportProviderSpec(
            id = "github",
            name = "GitHub Sponsors",
            shortName = "GitHub Sponsors",
            url = GITHUB_SPONSORS_URL,
            region = "global",
            feeNote = "0% fees",
            zeroFee = true,
            enabled = true,
            supportsMembership = true,
            supportsOneTime = true,
            supportsAutoVerify = true,
            paymentMethods = listOf("visa", "mastercard", "amex", "discover"),
            brandStyle = "github",
            displayOrder = 30,
            qrPath = null,
        ),
    )

    val DEFAULT_TIERS: List<SupporterTierSpec> = listOf(
        SupporterTierSpec(
            id = "tier3",
            priceTag = TIER_LEGEND_PRICE_TAG,
            title = "Legend",
            hint = "Forever",
            oneTimeMinUsd = 25.0,
            oneTimeMaxExclusiveUsd = null,
            includesMembership = false,
        ),
        SupporterTierSpec(
            id = "tier2",
            priceTag = TIER_SUPPORTER_PLUS_PRICE_TAG,
            title = "Supporter Plus",
            hint = "Pick yours",
            oneTimeMinUsd = 10.0,
            oneTimeMaxExclusiveUsd = 25.0,
            includesMembership = false,
        ),
        SupporterTierSpec(
            id = "tier1",
            priceTag = TIER_SUPPORTER_PRICE_TAG,
            title = "Supporter",
            hint = null,
            oneTimeMinUsd = 0.0,
            oneTimeMaxExclusiveUsd = 10.0,
            includesMembership = false,
        ),
    )

    val DEFAULT_MEMBERSHIPS: List<SupporterMembershipSpec> = listOf(
        SupporterMembershipSpec(
            id = "member",
            priceTag = MEMBERSHIP_MEMBER_PRICE_TAG,
            title = "Member",
            hint = "Active pass",
            monthlyUsd = 5.0,
            annualUsd = 50.0,
        ),
        SupporterMembershipSpec(
            id = "member_plus",
            priceTag = MEMBERSHIP_MEMBER_PLUS_PRICE_TAG,
            title = "Member Plus",
            hint = "Early access",
            monthlyUsd = 10.0,
            annualUsd = 100.0,
        ),
    )

    fun isRazorpayConfigured(): Boolean = false

    fun buildPatreonUrl(): String = PATREON_URL

    fun buildBmacUrl(): String = ""

    fun buildKofiUrl(): String = KOFI_URL

    fun buildGithubSponsorsUrl(): String = GITHUB_SPONSORS_URL

    fun buildRazorpayUrl(email: String? = null): String = ""

    fun activeDefaultProviders(): List<SupportProviderSpec> =
        DEFAULT_PROVIDERS
            .filter { it.enabled && it.url.trim().startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), ignoreCase = true) }
            .sortedBy { it.displayOrder }

    fun mergeRemoteProviders(remote: List<SupportProviderSpec>): List<SupportProviderSpec> {
        val defaultsById = DEFAULT_PROVIDERS.associateBy { it.id.trim().lowercase(Locale.US) }
        val seenIds = LinkedHashSet<String>()
        val merged = ArrayList<SupportProviderSpec>(remote.size)

        for (raw in remote) {
            val cleanId = raw.id.trim().lowercase(Locale.US)
            if (cleanId.isEmpty() || !seenIds.add(cleanId)) continue
            if (!raw.enabled) continue
            val cleanUrl = raw.url.trim()
            if (!cleanUrl.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), ignoreCase = true)) continue

            val fallback = defaultsById[cleanId]
            val resolvedName = raw.name.trim().ifEmpty { fallback?.name ?: cleanId }
            val resolvedShortName = raw.shortName.trim().ifEmpty { fallback?.shortName ?: resolvedName }
            val resolvedMethods = raw.paymentMethods
                .map { it.trim().lowercase(Locale.US) }
                .filter { it.isNotEmpty() }
                .ifEmpty { fallback?.paymentMethods.orEmpty() }
            val resolvedBrandStyle = raw.brandStyle.trim().lowercase(Locale.US).let { style ->
                if (style.isEmpty() || (style == "neutral" && fallback != null)) {
                    fallback?.brandStyle ?: "neutral"
                } else {
                    style
                }
            }
            val resolvedFeeNote = raw.feeNote?.trim()?.ifEmpty { null } ?: fallback?.feeNote
            val resolvedDisplayOrder = if (raw.displayOrder == 50 && fallback != null) {
                fallback.displayOrder
            } else {
                raw.displayOrder
            }
            val resolvedQrPath = raw.qrPath?.trim()?.ifEmpty { null } ?: fallback?.qrPath

            merged.add(
                raw.copy(
                    id = cleanId,
                    name = resolvedName,
                    shortName = resolvedShortName,
                    url = cleanUrl,
                    shortUrl = raw.shortUrl?.trim()?.ifEmpty { null } ?: fallback?.shortUrl,
                    region = raw.region.trim().lowercase(Locale.US).ifEmpty { fallback?.region ?: "global" },
                    feeNote = resolvedFeeNote,
                    paymentMethods = resolvedMethods,
                    brandStyle = resolvedBrandStyle,
                    displayOrder = resolvedDisplayOrder,
                    qrPath = resolvedQrPath,
                )
            )
        }

        return merged.sortedBy { it.displayOrder }.ifEmpty { activeDefaultProviders() }
    }

    fun buildCheckoutUrl(provider: SupportProviderSpec, email: String? = null): String {
        val cleanUrl = provider.url.trim()
        if (!cleanUrl.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), ignoreCase = true)) return ""
        val cleanId = provider.id.trim().lowercase(Locale.US)
        val cleanEmail = email?.trim().orEmpty()
        if (cleanId == "razorpay" && cleanEmail.isNotEmpty()) {
            val sep = if ('?' in cleanUrl) '&' else '?'
            return "${cleanUrl}${sep}email=${URLEncoder.encode(cleanEmail, "UTF-8")}"
        }
        return cleanUrl
    }

    fun formatProviderShortTag(provider: String?): String? = when (provider?.trim()?.lowercase(Locale.US)) {
        "bmac", "buymeacoffee" -> "BMAC"
        "kofi", "ko-fi" -> SupportProviderId.KOFI.shortTag
        "github", "github_sponsors", "github-sponsors" -> SupportProviderId.GITHUB_SPONSORS.shortTag
        "razorpay", "upi" -> "UPI"
        "patreon" -> SupportProviderId.PATREON.shortTag
        else -> null
    }

    /**
     * Identifies Associate / High-tier supporters on the Supporters Wall.
     * Explicitly preserves legacy "supporter_tier3" / "legend" / "tier 3" entries
     * so existing grandfathered supporters never lose top billing.
     */
    fun isHighTierSupporter(supporter: BmacSupporterEntry): Boolean {
        val tierLower = supporter.tierLabel.lowercase(Locale.US)
        val badgeLower = supporter.badgeKey.orEmpty().lowercase(Locale.US)
        return supporter.isFeatured ||
            badgeLower == "supporter_tier3" ||
            badgeLower == "member_plus" ||
            tierLower.contains("member plus") ||
            tierLower.contains("tier 3") ||
            tierLower.contains("legend") ||
            tierLower.contains("full vault") ||
            tierLower.contains("executive")
    }
}
