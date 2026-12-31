package com.primebox.app.pro.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.primebox.app.pro.core.gifts.CosmeticSanitizer
import com.primebox.app.pro.core.gifts.CosmeticSlot
import com.primebox.app.pro.core.gifts.EntitlementSnapshot
import com.primebox.app.pro.core.gifts.GiftCategory
import com.primebox.app.pro.core.gifts.SupporterVaultRegistry
import com.primebox.app.pro.core.gifts.UnlockedCosmeticItem
import java.util.concurrent.ConcurrentHashMap

data class AppIconOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val accentHex: String,
    val isFree: Boolean,
    val cosmeticKey: String?,
    val assetPath: String,
    val aliasClassName: String,
    val vaultStoragePath: String? = null,
) {
    val accentColor: Color
        get() = try {
            Color(android.graphics.Color.parseColor(accentHex))
        } catch (_: Throwable) {
            Color.White
        }
}

/**
 * Single source of truth for PrimeBox launcher icons (1 Default + 2 Free + 5 Premium Vault cosmetics).
 * All icons reuse the exact original Play+E vector foreground & monochrome layers with distinct
 * liquid-glass gradients and ambient lighting.
 *
 * Open-core protection:
 * - Only the 3 free icon PNGs ship in `app/src/main/assets/app_icons/`.
 * - The 5 premium 512x512 masters live exclusively in Supabase `supporter-vault` (with watermarked
 *   144x144 teasers in `supporter-previews`), and their `<activity-alias>` + vector XMLs live in
 *   the excluded `app/src/official/` overlay so public GitHub forks stay clean and compile.
 */
object AppIconManager {

    const val DEFAULT_ICON_ID = "default"

    val allIcons: List<AppIconOption> = listOf(
        AppIconOption(
            id = "default",
            label = "Obsidian",
            subtitle = "Signature smoked glass",
            accentHex = "#B8C2D1",
            isFree = true,
            cosmeticKey = null,
            assetPath = "app_icons/icon_obsidian.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasDefault",
        ),
        AppIconOption(
            id = "arctic_slate",
            label = "Arctic Slate",
            subtitle = "Titanium mist sheen",
            accentHex = "#A8BED6",
            isFree = true,
            cosmeticKey = null,
            assetPath = "app_icons/icon_arctic_slate.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasArcticSlate",
        ),
        AppIconOption(
            id = "midnight_sapphire",
            label = "Midnight Sapphire",
            subtitle = "Cinema cobalt glow",
            accentHex = "#5484FF",
            isFree = true,
            cosmeticKey = null,
            assetPath = "app_icons/icon_midnight_sapphire.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasMidnightSapphire",
        ),
        AppIconOption(
            id = "glacier_cyan",
            label = "Glacier Cyan",
            subtitle = "Prism ambient light",
            accentHex = "#46D2FF",
            isFree = false,
            cosmeticKey = "icon:glacier_cyan",
            assetPath = "app_icons/euthopiar_icon_glacier_cyan_512.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasGlacierCyan",
            vaultStoragePath = "app_icons/euthopiar_icon_glacier_cyan_512.png",
        ),
        AppIconOption(
            id = "emerald_mint",
            label = "Emerald Mint",
            subtitle = "Member velvet sheen",
            accentHex = "#6EF2B7",
            isFree = false,
            cosmeticKey = "icon:emerald_mint",
            assetPath = "app_icons/euthopiar_icon_emerald_mint_512.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasEmeraldMint",
            vaultStoragePath = "app_icons/euthopiar_icon_emerald_mint_512.png",
        ),
        AppIconOption(
            id = "amethyst_glow",
            label = "Amethyst Glow",
            subtitle = "Ultraviolet glass depth",
            accentHex = "#B388FF",
            isFree = false,
            cosmeticKey = "icon:amethyst_glow",
            assetPath = "app_icons/euthopiar_icon_amethyst_glow_512.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasAmethystGlow",
            vaultStoragePath = "app_icons/euthopiar_icon_amethyst_glow_512.png",
        ),
        AppIconOption(
            id = "imperial_gold",
            label = "Imperial Gold",
            subtitle = "Gilded premiere finish",
            accentHex = "#FFB84D",
            isFree = false,
            cosmeticKey = "icon:imperial_gold",
            assetPath = "app_icons/euthopiar_icon_imperial_gold_512.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasImperialGold",
            vaultStoragePath = "app_icons/euthopiar_icon_imperial_gold_512.png",
        ),
        AppIconOption(
            id = "rose_crimson",
            label = "Rose Crimson",
            subtitle = "Velvet ruby glass glow",
            accentHex = "#FF4D6D",
            isFree = false,
            cosmeticKey = "icon:rose_crimson",
            assetPath = "app_icons/euthopiar_icon_rose_crimson_512.png",
            aliasClassName = "com.primebox.app.pro.MainActivityAliasRoseCrimson",
            vaultStoragePath = "app_icons/euthopiar_icon_rose_crimson_512.png",
        ),
    )

    val freeIcons: List<AppIconOption> = allIcons.filter { it.isFree }
    val premiumIcons: List<AppIconOption> = allIcons.filter { !it.isFree }

    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun findById(id: String?): AppIconOption? {
        val clean = id?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return allIcons.first()
        return allIcons.firstOrNull {
            it.id == clean || it.cosmeticKey?.equals(clean, ignoreCase = true) == true
        }
    }

    fun findByCosmeticKey(key: String?): AppIconOption? {
        val clean = CosmeticSanitizer.sanitizeCosmeticKey(key) ?: return null
        return premiumIcons.firstOrNull { it.cosmeticKey.equals(clean, ignoreCase = true) }
    }

    fun isUnlocked(option: AppIconOption, entitlements: EntitlementSnapshot): Boolean {
        if (option.isFree) return true
        if (entitlements.hasAllCosmeticsAccess) return true
        val key = option.cosmeticKey ?: return false
        return entitlements.hasCosmetic(CosmeticSlot.APP_ICON, key)
    }

    fun resolveIconIdOrFallback(requestedId: String?, entitlements: EntitlementSnapshot): String {
        val option = findById(requestedId) ?: return DEFAULT_ICON_ID
        return if (isUnlocked(option, entitlements)) option.id else DEFAULT_ICON_ID
    }

    fun bundledAppIconDescriptors(): List<UnlockedCosmeticItem> = premiumIcons.mapNotNull { icon ->
        val key = icon.cosmeticKey ?: return@mapNotNull null
        UnlockedCosmeticItem(
            slot = CosmeticSlot.APP_ICON,
            key = key,
            label = icon.label,
            sourceTitle = "Creator Studio All-Access",
            grantCategory = GiftCategory.GOODWILL,
        )
    }

    fun isAliasInstalled(context: Context, option: AppIconOption): Boolean {
        return runCatching {
            val component = ComponentName(context.packageName, option.aliasClassName)
            context.packageManager.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS)
            true
        }.getOrDefault(false)
    }

    /** Returns free icons always, plus premium icons only when compiled into an official build. */
    fun availableIcons(context: Context): List<AppIconOption> =
        allIcons.filter { it.isFree || isAliasInstalled(context, it) }

    fun getActiveIconId(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in allIcons) {
            if (!isAliasInstalled(context, icon)) continue
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon.id
            }
        }
        return DEFAULT_ICON_ID
    }

    /**
     * Enables the target `<activity-alias>` FIRST before disabling sibling aliases so the
     * launcher always keeps a valid entry point and avoids blanking the home-screen shortcut.
     */
    fun applyAppIcon(context: Context, requestedId: String): Boolean {
        val target = findById(requestedId) ?: allIcons.first()
        if (!isAliasInstalled(context, target)) return false
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            val targetComponent = ComponentName(pkg, target.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            for (icon in allIcons) {
                if (icon.id == target.id || !isAliasInstalled(context, icon)) continue
                val other = ComponentName(pkg, icon.aliasClassName)
                val current = pm.getComponentEnabledSetting(other)
                if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        other,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Guarantees exactly one launcher alias is enabled. After an app update the manifest's
     * default alias can be active again while the previously chosen alias is still enabled,
     * which showed two identical app icons on the home screen. Runs on every app start.
     */
    fun ensureSingleLauncherIcon(context: Context, preferredId: String? = null) {
        try {
            val stored = findById(preferredId) ?: findById(getActiveIconId(context)) ?: allIcons.first()
            if (!isAliasInstalled(context, stored)) return
            val pm = context.packageManager
            val pkg = context.packageName
            // Enable the wanted alias first so the launcher never loses its entry point.
            pm.setComponentEnabledSetting(
                ComponentName(pkg, stored.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            for (icon in allIcons) {
                if (icon.id == stored.id) continue
                val other = ComponentName(pkg, icon.aliasClassName)
                val installed = isAliasInstalled(context, icon)
                if (!installed) continue
                val current = pm.getComponentEnabledSetting(other)
                if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        other,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Ensures a signed-out or revoked device does not remain on a premium launcher alias.
     */
    fun enforceEntitlementIfNeeded(context: Context, entitlements: EntitlementSnapshot) {
        val activeId = getActiveIconId(context)
        val safeId = resolveIconIdOrFallback(activeId, entitlements)
        if (safeId != activeId) {
            applyAppIcon(context, safeId)
        }
    }

    fun resolvePreviewTeaserUrl(option: AppIconOption): String? {
        if (option.isFree) return null
        val path = option.vaultStoragePath ?: return null
        return SupporterVaultRegistry.bridge.resolvePreviewTeaserUrl(path)
    }

    fun loadLocalOrVaultBitmap(context: Context, option: AppIconOption): ImageBitmap? {
        if (option.isFree) {
            return loadPreviewBitmap(context, option.assetPath)
        }
        val key = option.cosmeticKey ?: return null
        val file = SupporterVaultRegistry.bridge.getCachedAssetFile(key)
            // The premium artwork now ships in assets/app_icons, so use it when the vault
            // has no cached copy for this device.
            ?: return loadPreviewBitmap(context, option.assetPath)
        val cacheKey = "vault:${key}@${file.lastModified()}"
        bitmapCache[cacheKey]?.let { return it }
        val decoded = runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
        if (decoded != null) {
            bitmapCache[cacheKey] = decoded
        }
        return decoded
    }

    fun clearCachedVaultBitmaps() {
        bitmapCache.keys.removeIf { it.startsWith("vault:") }
    }

    fun loadPreviewBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        val decoded = runCatching {
            context.applicationContext.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        if (decoded != null) {
            bitmapCache[assetPath] = decoded
        }
        return decoded
    }
}
