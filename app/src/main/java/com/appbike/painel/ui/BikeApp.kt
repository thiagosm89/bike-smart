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
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val menuDrawer = remember(drawerScope, drawerState) { MenuDrawer(drawerScope, drawerState) }
    BackHandler(enabled = state.screen != AppScreen.PAINEL && !drawerState.isOpen) {
        viewModel.goBack()
    }
    CompositionLocalProvider(LocalMenuDrawer provides menuDrawer) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = BikeColors.card,
                    drawerContentColor = BikeColors.text,
                ) {
                    SideMenu(state, viewModel)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .background(BikeColors.bg),
        ) {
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
                    AppScreen.VOZ -> VoiceWorkoutScreen(state, viewModel)
                    AppScreen.CONEXAO -> ConnectionScreen(state, viewModel)
                    AppScreen.PESSOAS -> PeopleScreen(state, viewModel)
                    AppScreen.HISTORICO -> HistoryScreen(state, viewModel)
                    AppScreen.DESEMPENHO -> PerformanceScreen(state, viewModel)
                    AppScreen.CONFIG -> SettingsScreen(state, viewModel)
                }
            }
        }
    }
}
