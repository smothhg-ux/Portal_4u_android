package com.portalpasazera.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import com.portalpasazera.data.TrainService
import com.portalpasazera.ui.AppViewModel

@Composable
fun rememberTrackingAction(viewModel: AppViewModel): (TrainService) -> Unit {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var pending by remember { mutableStateOf<TrainService?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.let(viewModel::toggleTracking)
        pending = null
    }
    return { train ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (viewModel.isTracked(train) || Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            viewModel.toggleTracking(train)
        } else {
            pending = train
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
