package com.example

import com.example.ui.components.EmptyIllustrationKind
import com.example.ui.components.OfiYaMotion
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfiYaV118DesignTests {

    private fun resolveRepoFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("File not found: $relativePath (cwd=${File(".").absolutePath})")
    }

    @Test
    fun testV118VersionAndPreservedIdentity() {
        assertEquals(21, BuildConfig.VERSION_CODE)
        assertEquals("1.19.0", BuildConfig.VERSION_NAME)
        assertEquals("com.aistudio.ofiya.kxmpzq", BuildConfig.APPLICATION_ID)

        val gradle = resolveRepoFile("app/build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 21"))
        assertTrue(gradle.contains("""versionName = "1.19.0""""))
        assertTrue(gradle.contains("""applicationId = "com.aistudio.ofiya.kxmpzq""""))
        assertTrue(gradle.contains("arm64-v8a"))
        assertTrue(gradle.contains("armeabi-v7a"))

        val workflow = resolveRepoFile(".github/workflows/build-apk.yml").readText()
        assertTrue(workflow.contains("OfiYa-v1.19.0-Release"))
        assertTrue(workflow.contains("v1.19.0"))
        assertTrue(workflow.contains("50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42"))
        assertTrue(workflow.contains("d8ilnt.apps.googleusercontent.com"))
    }

    @Test
    fun testCustomFontsAndBrandColorResources() {
        val outfitFont = resolveRepoFile("app/src/main/res/font/outfit.ttf")
        val jakartaFont = resolveRepoFile("app/src/main/res/font/plus_jakarta_sans.ttf")
        assertTrue("outfit.ttf must exist and be non-empty", outfitFont.length() > 10_000)
        assertTrue("plus_jakarta_sans.ttf must exist and be non-empty", jakartaFont.length() > 10_000)

        val colorsXml = resolveRepoFile("app/src/main/res/values/colors.xml").readText()
        assertFalse("colors.xml must not keep template purple_*", colorsXml.contains("purple_"))
        assertFalse("colors.xml must not keep template teal_*", colorsXml.contains("teal_"))
        assertTrue(colorsXml.contains("charcoal_brand"))
        assertTrue(colorsXml.contains("amber_primary"))

        val themesXml = resolveRepoFile("app/src/main/res/values/themes.xml").readText()
        assertTrue("themes.xml must define charcoal windowBackground", themesXml.contains("android:windowBackground"))
        assertTrue(themesXml.contains("@color/charcoal_brand"))
    }

    @Test
    fun testThemeContrastAndTypographyWiring() {
        val themeKt = resolveRepoFile("app/src/main/java/com/example/ui/theme/Theme.kt").readText()
        assertTrue("Light theme onPrimary must use Charcoal950 for WCAG contrast on AmberPrimary", themeKt.contains("onPrimary = Charcoal950"))
        assertTrue("Theme must wire OfiYaShapes", themeKt.contains("OfiYaShapes"))

        val typeKt = resolveRepoFile("app/src/main/java/com/example/ui/theme/Type.kt").readText()
        assertTrue(typeKt.contains("R.font.outfit"))
        assertTrue(typeKt.contains("R.font.plus_jakarta_sans"))
    }

    @Test
    fun testVisualSystemAndMotionTokens() {
        val expectedKinds = setOf(
            EmptyIllustrationKind.SEARCH,
            EmptyIllustrationKind.FAVOURITES,
            EmptyIllustrationKind.BOOKINGS,
            EmptyIllustrationKind.MESSAGES,
            EmptyIllustrationKind.NOTIFICATIONS,
            EmptyIllustrationKind.OFFLINE,
            EmptyIllustrationKind.QUEUE
        )
        assertEquals(7, EmptyIllustrationKind.entries.size)
        assertEquals(expectedKinds, EmptyIllustrationKind.entries.toSet())

        // Motion durations capped for smooth rendering on lower-end hardware (Huawei POT-LX1)
        assertTrue(OfiYaMotion.FAST_MS in 100..200)
        assertTrue(OfiYaMotion.STANDARD_MS in 180..300)
        assertTrue(OfiYaMotion.EMPHASIZED_MS in 250..400)
    }

    @Test
    fun testProfileBeforeAfterCurtainAndRoleDialogDarkModeFix() {
        val profile = resolveRepoFile("app/src/main/java/com/example/ui/screens/CraftsmanProfileScreen.kt").readText()
        assertTrue("CraftsmanProfileScreen must render clipped split-curtain before/after overlay", profile.contains("clipRect("))
        assertTrue("Sticky bottom CTA must respect navigationBarsPadding()", profile.contains("navigationBarsPadding()"))

        val main = resolveRepoFile("app/src/main/java/com/example/MainActivity.kt").readText()
        val roleDialogBlock = main.substringAfter("fun PostSignInRoleChoiceDialog")
        assertFalse("PostSignInRoleChoiceDialog must not hardcode Charcoal900 text", roleDialogBlock.contains("color = Charcoal900"))
        assertTrue(roleDialogBlock.contains("MaterialTheme.colorScheme.onSurface"))

        val craftIcon = resolveRepoFile("app/src/main/java/com/example/ui/components/AnimatedCraftIcon.kt").readText()
        assertTrue("AnimatedCraftIcon must gate infiniteTransition behind reducedMotion", craftIcon.contains("if (reducedMotion)"))
    }

    @Test
    fun testAdminVisualUpgradeAndIbanBlankPreserved() {
        val admin = resolveRepoFile("app/src/main/java/com/example/ui/screens/AdminPanelScreen.kt").readText()
        assertTrue("AdminPanelScreen must use OfiYaKpiTile", admin.contains("OfiYaKpiTile("))

        val noPlatformIcon = listOf(
            "app/src/main/java/com/example/ui/screens/SplashScreen.kt",
            "app/src/main/java/com/example/ui/components/OfiYaVisualSystem.kt"
        ).all { !resolveRepoFile(it).readText().contains("android.R.drawable") }
        assertTrue(noPlatformIcon)
    }
}
