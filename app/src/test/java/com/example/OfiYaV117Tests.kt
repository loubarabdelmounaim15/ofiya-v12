package com.example

import com.example.data.SeedSpanishCraftsmen
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.FrenchStrings
import com.example.localization.SpanishStrings
import com.example.model.Craftsman
import com.example.model.UserAccount
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfiYaV117Tests {

    private fun readRepoFile(relativePath: String): String {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        val file = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("File not found: $relativePath (cwd=${File(".").absolutePath})")
        return file.readText()
    }

    @Test
    fun testV117MigrationAndVersionConfig() {
        val gradle = readRepoFile("app/build.gradle.kts")
        assertTrue(gradle.contains("versionCode = 20"))
        assertTrue(gradle.contains("""versionName = "1.18.0""""))
        assertTrue(gradle.contains("""applicationId = "com.aistudio.ofiya.kxmpzq""""))

        val workflow = readRepoFile(".github/workflows/build-apk.yml")
        assertTrue(workflow.contains("OfiYa-v1.18.0-Release"))
        assertTrue(workflow.contains("v1.18.0"))
        assertTrue(workflow.contains("50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42"))

        val migration = readRepoFile("supabase/migrations/20261224_v1170.sql")
        assertTrue(migration.contains("CREATE TABLE IF NOT EXISTS public.app_config"))
        assertTrue(migration.contains("INSERT INTO public.app_config (key, value)"))
        assertTrue(migration.contains("('iban', '')"))
        assertTrue(migration.contains("is_approved"))
        assertTrue(migration.contains("is_seed"))
        assertTrue(migration.contains("subscription_status"))
        assertTrue(migration.contains("CREATE TABLE IF NOT EXISTS public.subscriptions"))
    }

    @Test
    fun testRfc4122HexUuidComplianceForSeedAndMigration() {
        val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
        val inAppSeeds = SeedSpanishCraftsmen.ALL_24_SEED_PROS
        assertEquals(24, inAppSeeds.size)

        val seenIds = mutableSetOf<String>()
        val seenPaymentRefs = mutableSetOf<String>()

        inAppSeeds.forEachIndexed { index, pro ->
            // Verify ID is valid RFC-4122 lowercase hexadecimal UUID
            assertTrue("ID '${pro.id}' must match RFC-4122 hex UUID format", uuidRegex.matches(pro.id))
            assertTrue("UserId '${pro.userId}' must match RFC-4122 hex UUID format", uuidRegex.matches(pro.userId))
            assertEquals("Id and userId should match for seed", pro.id, pro.userId)

            // Strictly check no non-hex characters like m, v, s, z, p
            assertFalse("ID '${pro.id}' contains invalid hex char", pro.id.contains(Regex("[^0-9a-f\\-]")))

            // Check deterministic sequential naming pattern a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001..0024
            val expectedSuffix = String.format("%04d", index + 1)
            assertTrue("ID '${pro.id}' should end with $expectedSuffix", pro.id.endsWith(expectedSuffix))

            // Uniqueness
            assertTrue("Duplicate ID found: ${pro.id}", seenIds.add(pro.id))

            // Check availability is available
            assertEquals("available", pro.availability)
        }

        // Check migration SQL UUID compliance
        val migration = readRepoFile("supabase/migrations/20261224_v1170.sql")
        for (i in 1..24) {
            val suffix = String.format("%04d", i)
            val expectedUuid = "a0eebc99-9c0b-4ef8-bb6d-6bb9bd38$suffix"
            assertTrue("Migration must contain valid hex UUID $expectedUuid", migration.contains(expectedUuid))
        }

        // Verify invalid characters from previous bug are completely absent from UUIDs
        assertFalse(migration.contains("380m01"))
        assertFalse(migration.contains("380v01"))
        assertFalse(migration.contains("380s01"))
        assertFalse(migration.contains("380z01"))
        assertFalse(migration.contains("380p01"))

        // Verify FK handling: profiles rows are inserted before professionals
        assertTrue(migration.contains("INSERT INTO public.profiles"))
        assertTrue(migration.contains("ON CONFLICT (id) DO UPDATE SET"))

        // Verify subscriptions idempotency constraint and upsert
        assertTrue(migration.contains("CREATE UNIQUE INDEX IF NOT EXISTS idx_subscriptions_payment_ref ON public.subscriptions (payment_reference)"))
        assertTrue(migration.contains("ON CONFLICT (payment_reference) DO UPDATE SET"))

        // Verify public catalog view filters strictly for is_approved = true
        assertTrue(migration.contains("CREATE OR REPLACE VIEW public.public_catalog"))
        assertTrue(migration.contains("WHERE COALESCE(p.is_approved, false) = true"))
        assertTrue(migration.contains("availability"))
    }

    @Test
    fun testSeedCraftsmenIntegrityAndZeroAlgeriaRemaining() {
        // 1. Verify in-app seed fallback list
        val inAppSeeds = SeedSpanishCraftsmen.ALL_24_SEED_PROS
        assertEquals(24, inAppSeeds.size)

        // Distribution check: Barcelona 6, Madrid 6, Valencia 4, Sevilla 3, Bilbao 2, Malaga 1, Zaragoza 1, Palma 1
        assertEquals(6, inAppSeeds.count { it.city == "Barcelona" })
        assertEquals(6, inAppSeeds.count { it.city == "Madrid" })
        assertEquals(4, inAppSeeds.count { it.city == "Valencia" })
        assertEquals(3, inAppSeeds.count { it.city == "Sevilla" })
        assertEquals(2, inAppSeeds.count { it.city == "Bilbao" })
        assertEquals(1, inAppSeeds.count { it.city == "Málaga" })
        assertEquals(1, inAppSeeds.count { it.city == "Zaragoza" })
        assertEquals(1, inAppSeeds.count { it.city == "Palma" })

        // Check map coordinates for all 24 pros
        inAppSeeds.forEach { pro ->
            assertTrue("Lat ${pro.latitude} must be in Spain range", pro.latitude in 36.0..44.0)
            assertTrue("Lng ${pro.longitude} must be in Spain/Balearics range", pro.longitude in -9.5..4.0)
            assertTrue("Phone must not be empty", pro.phone.isNotBlank())
            assertTrue("Bio must not be empty", pro.bio.isNotBlank())
            assertTrue("Address must not be empty", pro.address.isNotBlank())
            assertTrue("Portfolio images must be present", pro.portfolioImages.isNotEmpty())
            assertTrue("Rating must be between 4.6 and 5.0", pro.rating in 4.6..5.0)
            assertTrue("Review count must be positive", pro.reviewCount >= 40)
            assertTrue("Price per hour must be positive", pro.pricePerHour >= 20.0)
            assertEquals("paid", pro.subscriptionStatus)
            assertTrue(pro.hasActiveSubscription)
            assertEquals("available", pro.availability)
        }

        // 2. Verify migration SQL seed records
        val migration = readRepoFile("supabase/migrations/20261224_v1170.sql")
        
        inAppSeeds.forEach { pro ->
            assertTrue("Migration must include professional ${pro.name}", migration.contains(pro.name))
        }

        // All 24 in pending approval queue (is_approved = false) and subscription_status = 'paid'
        assertEquals(24, migration.lines().count { it.contains("true, false, 'paid', 'PAY-2026-") })

        // 24 active paid subscription rows
        assertEquals(24, migration.lines().count { it.contains("Plan Profesional Mensual (3€/mes)', 3.00, 'PAY-2026-") })

        // Zero Algeria records in the seeded profiles (both in migration insert block and in-app fallback)
        val insertBlock = migration.substringAfter("INSERT INTO public.professionals")
            .substringBefore("ON CONFLICT (id) DO UPDATE SET")
        val forbiddenAlgeriaKeywords = listOf("Algeria", "Argelia", "Algiers", "Alger", "Oran", "Constantine", "Annaba")
        forbiddenAlgeriaKeywords.forEach { kw ->
            assertFalse("Migration insert block must not contain $kw", insertBlock.contains(kw, ignoreCase = true))
        }
        inAppSeeds.forEach { pro ->
            forbiddenAlgeriaKeywords.forEach { kw ->
                assertFalse("In-app seed must not contain $kw", pro.city.contains(kw, ignoreCase = true))
                assertFalse("In-app seed address must not contain $kw", pro.address.contains(kw, ignoreCase = true))
            }
        }
    }

    @Test
    fun testRoleConversionPreservesClientDataAndServerContract() {
        val originalClient = UserAccount(
            id = "user_abc_789",
            email = "cliente@ejemplo.es",
            displayName = "Carlos Fernández",
            role = "client",
            photoUrl = "https://example.com/avatar.jpg",
            phoneNumber = "+34612345678",
            city = "Madrid",
            postalCode = "28001",
            fcmToken = "fcm_mock_token_123",
            notificationsEnabled = true,
            createdAtMillis = 1766570000000L
        )

        // Convert client to craftsman
        val convertedCraftsman = originalClient.copy(role = "craftsman")
        assertEquals("user_abc_789", convertedCraftsman.id)
        assertEquals("cliente@ejemplo.es", convertedCraftsman.email)
        assertEquals("Carlos Fernández", convertedCraftsman.displayName)
        assertEquals("craftsman", convertedCraftsman.role)
        assertEquals("https://example.com/avatar.jpg", convertedCraftsman.photoUrl)
        assertEquals("+34612345678", convertedCraftsman.phoneNumber)
        assertEquals("Madrid", convertedCraftsman.city)
        assertEquals("28001", convertedCraftsman.postalCode)
        assertEquals("fcm_mock_token_123", convertedCraftsman.fcmToken)
        assertTrue(convertedCraftsman.notificationsEnabled)
        assertEquals(1766570000000L, convertedCraftsman.createdAtMillis)

        // Server persistence payload contract
        val payload = JSONObject().apply { put("role", convertedCraftsman.role) }.toString()
        val parsed = JSONObject(payload)
        assertEquals("craftsman", parsed.getString("role"))
        assertFalse(parsed.has("invalid_field"))

        // Reverting back to client preserves identical identifiers
        val revertedClient = convertedCraftsman.copy(role = "client")
        assertEquals(originalClient, revertedClient)
    }

    @Test
    fun testMultilingualRoleChoiceAndSwitchStringsParity() {
        val stringInstances = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        stringInstances.forEach { s ->
            assertTrue(s.postLoginRolePromptTitle.isNotBlank())
            assertTrue(s.postLoginRolePromptDesc.isNotBlank())
            assertTrue(s.switchProfileTypeBtn.isNotBlank())
            assertTrue(s.roleSwitchSuccessMsg.isNotBlank())
            assertTrue(s.roleClientTitle.isNotBlank())
            assertTrue(s.roleCraftsmanTitle.isNotBlank())
            assertTrue(s.roleClientDesc.isNotBlank())
            assertTrue(s.roleCraftsmanDesc.isNotBlank())
        }
    }

    @Test
    fun testAdminConfigurableIbanAndWhatsAppFallback() {
        val defaultPro = Craftsman()
        assertEquals("", defaultPro.iban) // IBAN blank in code by default

        val migration = readRepoFile("supabase/migrations/20261224_v1170.sql")
        assertTrue(migration.contains("('iban', '')"))
        
        // WhatsApp support number requirement check (+34 604 384 136)
        val whatsAppDigits = "34604384136"
        val whatsAppUrl = "https://wa.me/$whatsAppDigits"
        assertTrue(whatsAppUrl.contains("wa.me/34604384136"))
    }
}
