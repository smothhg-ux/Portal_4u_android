package com.portalpasazera.ui.screens

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.portalpasazera.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.coroutines.resume

@SuppressLint("MissingPermission")
private suspend fun LocationManager.fix(context: Context, provider: String): Location? =
    suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(this, provider, signal,
                ContextCompat.getMainExecutor(context)) { continuation.resume(it) }
        } catch (_: RuntimeException) {
            continuation.resume(null)
        }
    }

@Composable
internal fun locationAction(onFix: (Location) -> Unit): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(onFix)
    var pending by remember { mutableStateOf(false) }
    fun message(id: Int) = Toast.makeText(context, id, Toast.LENGTH_SHORT).show()
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it.values.any { allowed -> allowed }) pending = true else message(R.string.loc_denied)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) pending = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(pending) {
        if (!pending) return@LaunchedEffect
        try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = manager.getProviders(true).filter {
                it == LocationManager.NETWORK_PROVIDER || it == "fused" ||
                    (it == LocationManager.GPS_PROVIDER && granted(ACCESS_FINE_LOCATION))
            }
            if (!LocationManagerCompat.isLocationEnabled(manager)) {
                message(R.string.loc_off)
                return@LaunchedEffect
            }
            val fix = withTimeoutOrNull(20000L) {
                channelFlow<Location> {
                    providers.forEach { provider ->
                        launch { manager.fix(context, provider)?.let { send(it) } }
                    }
                }.firstOrNull()
            }
            if (fix != null) latest(fix) else message(R.string.loc_missing)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            message(R.string.loc_denied)
        } finally {
            pending = false
        }
    }
    return pending to {
        if (granted(ACCESS_COARSE_LOCATION) || granted(ACCESS_FINE_LOCATION)) pending = true
        else launcher.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
    }
}
