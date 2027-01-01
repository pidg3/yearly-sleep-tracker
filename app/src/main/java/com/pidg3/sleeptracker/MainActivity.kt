package com.pidg3.sleeptracker

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    data object NoHealthConnect : Screen
    data object NeedsPermission : Screen
    data class Ready(val stats: SleepStats, val notice: String? = null) : Screen
}

class MainActivity : ComponentActivity() {
    private val health by lazy { HealthSleep(this) }
    private val store by lazy { SleepStore(this) }
    private var screen by mutableStateOf<Screen>(Screen.Loading)
    private var refreshing: Job? = null

    // onResume runs when the permission screen closes and picks up the result.
    private val requestPermissions =
        registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SleepTheme {
                when (val current = screen) {
                    Screen.Loading -> MessageScreen(title = "Reading your sleep…")
                    Screen.NoHealthConnect -> MessageScreen(
                        title = "Health Connect needed",
                        body = "Install or update Health Connect, then turn on Sleep sharing in the Oura app.",
                        action = "Get Health Connect" to ::openHealthConnectInStore,
                    )
                    Screen.NeedsPermission -> MessageScreen(
                        title = "Connect your sleep",
                        body = "Allow access to Sleep, and to the background and past data options if you see them. " +
                            "They keep the widget fresh and your year complete.",
                        action = "Connect" to { requestPermissions.launch(health.permissionsToRequest()) },
                        secondAction = "Open Health Connect" to ::openHealthConnect,
                    )
                    is Screen.Ready -> StatsScreen(current.stats, current.notice, ::openOura)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshing?.cancel()
        refreshing = lifecycleScope.launch { refresh() }
    }

    private suspend fun refresh() {
        if (!health.isAvailable()) {
            screen = Screen.NoHealthConnect
            return
        }
        val notice = try {
            if (HealthSleep.READ_SLEEP !in health.grantedPermissions()) {
                screen = Screen.NeedsPermission
                return
            }
            if (health.sync(store)) {
                null
            } else {
                "No Oura sleep found. In Oura, go to Settings > Data Sharing > Health Connect and turn on Sleep."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SleepSync", "Sync failed", e)
            "Couldn't read Health Connect, so this may be out of date."
        }
        screen = Screen.Ready(store.stats(), notice)
        SleepWidget.updateAll(this)
    }

    private fun openOura() {
        packageManager.getLaunchIntentForPackage(OURA_PACKAGE)?.let(::startActivity)
    }

    private fun openHealthConnect() =
        startActivity(HealthConnectClient.getHealthConnectManageDataIntent(this))

    private fun openHealthConnectInStore() = startActivity(
        Intent(
            Intent.ACTION_VIEW,
            "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata".toUri(),
        ),
    )
}
