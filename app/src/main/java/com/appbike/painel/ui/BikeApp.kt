package com.appbike.painel.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.appbike.painel.ui.theme.BikeColors

@Composable
fun BikeApp(viewModel: BikeViewModel) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        viewModel.onPermissionsResult(granted.values.all { it })
    }
    val bluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.onBluetoothEnableResult()
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                UiEvent.RequestPermissions -> permissionLauncher.launch(viewModel.permissions())
                UiEvent.RequestEnableBluetooth -> {
                    bluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }
            }
        }
    }
    BackHandler(enabled = state.screen != AppScreen.PAINEL) {
        viewModel.goBack()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(BikeColors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        when (state.screen) {
            AppScreen.PAINEL -> DashboardScreen(state, viewModel)
            AppScreen.TREINO_RIDE -> WorkoutRideScreen(state, viewModel)
            AppScreen.TREINOS -> WorkoutListScreen(state, viewModel)
            AppScreen.EDITOR -> WorkoutEditorScreen(state, viewModel)
            AppScreen.CONEXAO -> ConnectionScreen(state, viewModel)
            AppScreen.PESSOAS -> PeopleScreen(state, viewModel)
            AppScreen.HISTORICO -> HistoryScreen(state, viewModel)
        }
    }
}
