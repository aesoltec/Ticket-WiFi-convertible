package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.data.local.UserSettings
import com.example.domain.security.LicenseGatePolicy
import com.example.ui.navigation.TicketNavHost
import com.example.ui.screens.onboarding.BrandedSplashScreen
import com.example.ui.screens.onboarding.FirstLaunchLicenseScreen
import com.example.ui.screens.onboarding.PinLockScreen
import com.example.ui.theme.TicketTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as TicketApplication).container.repository

        setContent {
            val settings by repository.userSettings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            var showSplash by remember { mutableStateOf(true) }
            var hasExistingData by remember { mutableStateOf<Boolean?>(null) }
            var isPinUnlocked by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                val existing = runCatching { repository.hasExistingData() }.getOrDefault(true)
                hasExistingData = existing
                if (existing && !settings.licenseAccepted) {
                    runCatching { repository.setLicenseReviewPending(true) }
                }
                delay(900)
                showSplash = false
            }

            val requireBlockingLicense = hasExistingData?.let { existing ->
                LicenseGatePolicy.shouldRequireBlockingAcceptance(
                    licenseAccepted = settings.licenseAccepted,
                    hasExistingData = existing,
                )
            } ?: false

            val showNonBlockingReviewBanner = hasExistingData?.let { existing ->
                LicenseGatePolicy.shouldShowNonBlockingReviewBanner(
                    licenseAccepted = settings.licenseAccepted,
                    hasExistingData = existing,
                    licenseReviewPending = settings.licenseReviewPending,
                )
            } ?: false

            TicketTheme(darkTheme = isDark) {
                when {
                    showSplash || hasExistingData == null -> BrandedSplashScreen()
                    requireBlockingLicense -> FirstLaunchLicenseScreen(
                        onAccept = {
                            scope.launch { repository.setLicenseAccepted(true) }
                        }
                    )
                    settings.isPinEnabled && !isPinUnlocked -> PinLockScreen(
                        pinSalt = settings.pinSalt,
                        pinHash = settings.pinHash,
                        onUnlocked = { isPinUnlocked = true },
                    )
                    else -> TicketNavHost(
                        repository = repository,
                        showLicenseReviewBanner = showNonBlockingReviewBanner,
                    )
                }
            }
        }
    }
}
