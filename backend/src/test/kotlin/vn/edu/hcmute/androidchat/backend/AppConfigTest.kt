package vn.edu.hcmute.androidchat.backend

import org.junit.Test
import vn.edu.hcmute.androidchat.backend.common.AppConfig
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppConfigTest {
    @Test
    fun developmentPhoneVerificationFlagIsExplicitAndEnvironmentBound() {
        val defaultConfig = AppConfig.fromEnv { key ->
            when (key) {
                "APP_ENV" -> "dev"
                "JWT_SECRET" -> "non-production-test-secret"
                else -> null
            }
        }
        assertFalse(defaultConfig.phoneVerificationDevEnabled)

        val enabledConfig = AppConfig.fromEnv { key ->
            when (key) {
                "APP_ENV" -> "test"
                "JWT_SECRET" -> "non-production-test-secret"
                "PHONE_VERIFICATION_DEV_ENABLED" -> "true"
                else -> null
            }
        }
        assertTrue(enabledConfig.phoneVerificationDevEnabled)

        assertFailsWith<IllegalArgumentException> {
            AppConfig.fromEnv { key ->
                when (key) {
                    "APP_ENV" -> "production"
                    "JWT_SECRET" -> "provided-by-test-only"
                    "PHONE_VERIFICATION_DEV_ENABLED" -> "true"
                    else -> null
                }
            }
        }
    }
}
