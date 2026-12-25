package dev.coloros17.gboard.patches

import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import dev.jason.gboardpatches.patches.gboard.features.packagerename.applyGboardApplicationDisplayName
import dev.jason.gboardpatches.patches.gboard.features.packagerename.gboardPackageRenameResourcePatch
import dev.jason.gboardpatches.patches.gboard.features.packagerename.isValidGboardAppDisplayName
import dev.jason.gboardpatches.patches.gboard.features.packagerename.isValidGboardPackageName
import dev.jason.gboardpatches.patches.gboard.registry.gboardAdvancedVoiceTypingPatch
import dev.jason.gboardpatches.patches.gboard.registry.gboardClipboardContentLimitPatch
import dev.jason.gboardpatches.patches.gboard.registry.gboardClipboardEnhancementsPatch
import dev.jason.gboardpatches.patches.gboard.registry.gboardSignatureBypassPatch

private const val DEFAULT_PACKAGE = "dev.coloros17.gboard"
private const val DEFAULT_DISPLAY_NAME = "Gboard ColorOS 17"

/**
 * The one patch users select. It installs the ColorOS 17 interface together with GboardWu's
 * Advanced Voice Typing (Rambler), the signature bypass Rambler's feature checks need, and the
 * package rename. GboardWu's own Frosted Glass and Rounded Keyboard Panel are never applied,
 * because the ColorOS runtime already owns the keyboard surface.
 */
@Suppress("unused")
val colorOs17RamblerPatch = resourcePatch(
    name = "ColorOS 17 UI + Rambler",
    description = "ColorOS 17 frosted glass, contour glow, key animations, icons and settings, " +
        "combined with GboardWu's Advanced Voice Typing and Gboard's original Rambler light bar.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_GBOARD)

    val packageName = stringOption(
        key = "package_name",
        default = DEFAULT_PACKAGE,
        title = "Package name",
        description = "Installs next to the preinstalled Gboard by default. Use " +
            "${Constants.GBOARD_PACKAGE_NAME} to keep the original package, for example when root-mounting.",
        required = true,
    ) { value -> isValidGboardPackageName(value) }

    val displayName = stringOption(
        key = "app_display_name",
        default = DEFAULT_DISPLAY_NAME,
        title = "App name",
        description = "Name shown in the keyboard picker and app list.",
        required = true,
    ) { value -> isValidGboardAppDisplayName(value) }

    dependsOn(
        colorOs17UiPatch,
        gboardAdvancedVoiceTypingPatch,
        gboardClipboardEnhancementsPatch,
        gboardClipboardContentLimitPatch,
        ramblerDefaultPatch,
        offlineRamblerPatch,
        gboardSignatureBypassPatch,
        gboardPackageRenameResourcePatch { checkNotNull(packageName.value) },
    )

    finalize {
        applyGboardApplicationDisplayName(checkNotNull(displayName.value))
    }
}
