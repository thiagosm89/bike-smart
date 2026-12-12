package com.appbike.painel.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.appbike.painel.audio.BundledMusic
import com.appbike.painel.audio.PlaylistPlayer
import com.appbike.painel.audio.RideTrack
import com.appbike.painel.audio.VoiceCapture
import com.appbike.painel.ble.BikeListener
import com.appbike.painel.ble.DiscoveredBike
import com.appbike.painel.ble.FtmsClient
import com.appbike.painel.ble.LinkState
import com.appbike.painel.data.AppStore
import com.appbike.painel.data.RideRecord
import com.appbike.painel.data.Rider
import com.appbike.painel.ftms.IndoorBikeSample
import com.appbike.painel.ftms.ResistanceCommandFormat
import com.appbike.painel.ftms.rideCaloriesKcal
import com.appbike.painel.ftms.ResistanceRange
import com.appbike.painel.ftms.Workout
import com.appbike.painel.ftms.WorkoutEngine
import com.appbike.painel.ftms.WorkoutStep
import com.appbike.painel.ftms.CoachExchange
import com.appbike.painel.ftms.coachMemoryRaw
import com.appbike.painel.ftms.coachRequestJson
import com.appbike.painel.ftms.defaultWorkouts
import com.appbike.painel.ftms.newId
import com.appbike.painel.ftms.parseCoachReply
import com.appbike.painel.ftms.resistanceToLevel
import com.appbike.painel.net.openAiCoachReply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Year
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AppScreen { PAINEL, TREINO_RIDE, TREINOS, EDITOR, VOZ, CONEXAO, PESSOAS, HISTORICO, DESEMPENHO, CONFIG }

enum class UiEvent { RequestPermissions, RequestEnableBluetooth }

data class ActiveWorkout(
    val workoutId: String,
    val name: String,
    val stepIndex: Int,
    val stepCount: Int,
    val stepName: String,
    val stepLevel: Int,
    val nextName: String?,
    val nextLevel: Int?,
    val remainingInStepMs: Long,
    val elapsedInStepMs: Long,
    val stepDurationMs: Long,
    val elapsedMs: Long,
    val totalMs: Long,
    val finished: Boolean,
    val paused: Boolean,
)

data class DashState(
    val screen: AppScreen = AppScreen.PAINEL,
    val link: LinkState = LinkState.DISCONNECTED,
    val status: String = "Desconectada",
    val deviceName: String? = null,
    val devices: List<DiscoveredBike> = emptyList(),
    val speedKmh: Double? = null,
    val cadenceRpm: Double? = null,
    val powerW: Int? = null,
    val heartRate: Int? = null,
    val reportedLevel: Int? = null,
    val targetLevel: Int? = null,
    val minLevel: Int = 1,
    val maxLevel: Int = 32,
    val distanceKm: Double = 0.0,
    val elapsedMs: Long = 0,
    val workouts: List<Workout> = emptyList(),
    val selectedWorkoutId: String? = null,
    val active: ActiveWorkout? = null,
    val draft: Workout? = null,
    val demo: Boolean = false,
    val demoPedaling: Boolean = true,
    val controlReady: Boolean = false,
    val controlDetail: String = "",
    val packetHex: String = "",
    val rangeLabel: String = "1 a 32, até a bike informar a faixa",
    val formatOverride: ResistanceCommandFormat? = null,
    val formatInUse: ResistanceCommandFormat? = null,
    val showDetails: Boolean = false,
    val autoReconnect: Boolean = true,
    val lastName: String? = null,
    val tracks: List<RideTrack> = emptyList(),
    val musicIndex: Int = 0,
    val musicPlaying: Boolean = false,
    val riders: List<Rider> = emptyList(),
    val riderId: String? = null,
    val history: List<RideRecord> = emptyList(),
    val caloriesKcal: Double = 0.0,
    val sessionActive: Boolean = false,
    val ridePlan: Workout? = null,
    val voiceTranscript: String = "",
    val coachExchanges: List<CoachExchange> = emptyList(),
    val coachProposals: List<Workout> = emptyList(),
    val voiceListening: Boolean = false,
    val voiceBusy: Boolean = false,
    val voiceNote: String = "",
    val openAiReady: Boolean = false,
)

class BikeViewModel(app: Application) : AndroidViewModel(app), BikeListener {
    private val store = AppStore(app)
    private val client = FtmsClient(app, this)
    private val savedTracks = store.tracksForStartup(BundledMusic.tracks)
    private val savedRiders = store.loadRiders()
    private val initialRiderId = store.selectedRiderId?.takeIf { id -> savedRiders.any { it.id == id } }
        ?: savedRiders.firstOrNull()?.id
    private val initialWorkouts = store.workoutsOf(initialRiderId)
    private val initialSelected = store.selectedOf(initialRiderId) ?: initialWorkouts.firstOrNull()?.id
    private val voice = VoiceCapture(app)
    private var coachJob: Job? = null
    private val _state = MutableStateFlow(
        DashState(
            workouts = initialWorkouts,
            selectedWorkoutId = initialSelected,
            formatOverride = store.formatOverride,
            autoReconnect = store.autoReconnect,
            lastName = store.lastName,
            tracks = savedTracks,
            riders = savedRiders,
            riderId = initialRiderId,
            history = store.loadHistory(),
            openAiReady = store.hasOpenAiKey(),
        ),
    )
    private val player = PlaylistPlayer(app) { index, playing ->
        _state.update { it.copy(musicIndex = index, musicPlaying = playing) }
    }
    val state = _state.asStateFlow()
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var engine: WorkoutEngine? = null
    private var appliedStep = -1
    private var nudgedStep = -1
    private var range: ResistanceRange? = null
    private var distanceBaseline: Int? = null
    private var integratedMeters = 0.0
    private var lastSampleAt = 0L
    private var rawSpeed = 0.0
    private var sessionMs = 0L
    private var sessionRunning = false
    private var sessionOpen = false
    private var sessionTitle = "Livre"
    private var sessionStartedAt = 0L
    private var kcal = 0.0
    private var powerIntegral = 0.0
    private var powerTime = 0.0
    private var speedIntegral = 0.0
    private var speedTime = 0.0
    private var cadenceIntegral = 0.0
    private var cadenceTime = 0.0
    private var simCadence = 0.0
    private var simSpeed = 0.0
    private var simDistance = 0.0

    init {
        if (initialSelected != null) store.saveSelected(initialRiderId, initialSelected)
        if (store.selectedRiderId != initialRiderId) store.selectedRiderId = initialRiderId
        player.updateTracks(savedTracks)
        client.setFormatOverride(store.formatOverride)
        viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(250)
                val now = SystemClock.elapsedRealtime()
                val delta = now - last
                last = now
                tick(delta)
            }
        }
        val address = store.lastAddress
        if (store.autoReconnect && address != null && hasPermissions() && client.isBluetoothOn) {
            viewModelScope.launch {
                delay(700)
                if (!_state.value.demo && _state.value.link == LinkState.DISCONNECTED) {
                    client.connect(address)
                }
            }
        }
    }

    fun permissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermissions(): Boolean = permissions().all { permission ->
        ContextCompat.checkSelfPermission(getApplication<Application>(), permission) == PackageManager.PERMISSION_GRANTED
    }

    fun onPermissionsResult(granted: Boolean) {
        if (granted) startScan() else show("Permita dispositivos por perto para achar a bike.")
    }

    fun onBluetoothEnableResult() {
        if (client.isBluetoothOn) startScan() else show("O Bluetooth continua desligado.")
    }

    fun openConnection() {
        _state.update { it.copy(screen = AppScreen.CONEXAO) }
        startScan()
    }

    fun startScan() {
        if (!client.hasAdapter) {
            show("Este tablet não tem Bluetooth.")
            return
        }
        if (!hasPermissions()) {
            _events.tryEmit(UiEvent.RequestPermissions)
            return
        }
        if (!client.isBluetoothOn) {
            _events.tryEmit(UiEvent.RequestEnableBluetooth)
            _state.update { it.copy(screen = AppScreen.CONEXAO, status = "Ligue o Bluetooth do tablet.") }
            return
        }
        _state.update { it.copy(screen = AppScreen.CONEXAO, demo = false) }
        client.disconnect()
        client.startScan()
    }

    fun connect(address: String) {
        _state.update { it.copy(demo = false, screen = AppScreen.CONEXAO) }
        client.connect(address)
    }

    fun reconnectLast() {
        val address = store.lastAddress
        if (address == null) {
            openConnection()
            return
        }
        if (!hasPermissions()) {
            _events.tryEmit(UiEvent.RequestPermissions)
            return
        }
        if (!client.isBluetoothOn) {
            _events.tryEmit(UiEvent.RequestEnableBluetooth)
            return
        }
        _state.update { it.copy(demo = false) }
        client.connect(address)
    }

    fun disconnect() {
        client.disconnect()
    }

    fun goPainel() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.PAINEL) }
    }

    fun openPlannedRide() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.TREINO_RIDE) }
    }

    fun openPeople() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.PESSOAS) }
    }

    fun openHistory() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.HISTORICO) }
    }

    fun openPerformance() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.DESEMPENHO) }
    }

    fun openSettings() {
        client.stopScan()
        _state.update { it.copy(screen = AppScreen.CONFIG) }
    }

    fun deleteRide(id: String) {
        val history = _state.value.history.filterNot { it.id == id }
        store.saveHistory(history)
        _state.update { it.copy(history = history) }
    }

    fun selectRider(id: String) {
        store.selectedRiderId = id
        val workouts = store.workoutsOf(id)
        val selected = store.selectedOf(id) ?: workouts.firstOrNull()?.id
        if (selected != null) store.saveSelected(id, selected)
        val samePerson = _state.value.riderId == id
        _state.update {
            val next = it.copy(riderId = id, workouts = workouts, selectedWorkoutId = selected)
            if (samePerson) next else next.copy(coachExchanges = emptyList(), coachProposals = emptyList(), voiceTranscript = "")
        }
    }

    fun saveRider(rider: Rider) {
        val name = rider.name.trim()
        if (name.isEmpty()) {
            show("Informe o nome de quem vai pedalar.")
            return
        }
        val year = Year.now().value
        val clean = rider.copy(
            name = name,
            birthYear = rider.birthYear.coerceIn(1920, year - 8),
            weightKg = rider.weightKg.coerceIn(30.0, 250.0),
            heightCm = rider.heightCm.coerceIn(120, 230),
            goalWeightKg = rider.goalWeightKg.coerceIn(30.0, 250.0),
        )
        val list = (_state.value.riders.filterNot { it.id == clean.id } + clean).sortedBy { it.name }
        store.saveRiders(list)
        store.selectedRiderId = clean.id
        val workouts = store.workoutsOf(clean.id)
        val selected = store.selectedOf(clean.id) ?: workouts.firstOrNull()?.id
        if (selected != null) store.saveSelected(clean.id, selected)
        val switchingPerson = _state.value.riderId != clean.id
        _state.update {
            val next = it.copy(
                riders = list,
                riderId = clean.id,
                workouts = workouts,
                selectedWorkoutId = selected,
                status = "${clean.name} está no pedal.",
            )
            if (switchingPerson) next.copy(coachExchanges = emptyList(), coachProposals = emptyList(), voiceTranscript = "") else next
        }
    }

    fun deleteRider(id: String) {
        val list = _state.value.riders.filterNot { it.id == id }
        val history = _state.value.history.filterNot { it.riderId == id }
        store.dropWorkouts(id)
        store.saveRiders(list)
        store.saveHistory(history)
        val switching = _state.value.riderId == id
        val next = if (switching) list.firstOrNull()?.id else _state.value.riderId
        store.selectedRiderId = next
        val workouts = if (switching) store.workoutsOf(next) else _state.value.workouts
        val selected = if (switching) {
            val chosen = store.selectedOf(next) ?: workouts.firstOrNull()?.id
            if (chosen != null) store.saveSelected(next, chosen)
            chosen
        } else {
            _state.value.selectedWorkoutId
        }
        _state.update {
            val cleared = it.copy(
                riders = list,
                riderId = next,
                history = history,
                workouts = workouts,
                selectedWorkoutId = selected,
            )
            if (switching) cleared.copy(coachExchanges = emptyList(), coachProposals = emptyList(), voiceTranscript = "") else cleared
        }
    }

    fun startBike() {
        if (engine != null) {
            closeSession()
            engine = null
            appliedStep = -1
            nudgedStep = -1
            player.pause()
            if (!_state.value.demo) client.stopMachine()
            _state.update { it.copy(active = null, ridePlan = null) }
        }
        openSession("Livre")
        if (!_state.value.demo) client.startMachine()
        _state.update {
            it.copy(
                screen = AppScreen.PAINEL,
                status = if (it.demo || it.link == LinkState.READY) {
                    "Pedal livre iniciado."
                } else {
                    "Pedal livre iniciado. Conecte a bike para ela obedecer."
                },
            )
        }
    }

    fun stopBike() {
        if (engine != null) {
            stopWorkout()
        } else {
            closeSession()
            player.pause()
            if (!_state.value.demo) client.stopMachine()
        }
    }

    fun goBack() {
        val screen = _state.value.screen
        if (screen == AppScreen.VOZ) {
            coachJob?.cancel()
            voice.release()
            _state.update { it.copy(screen = AppScreen.TREINOS, draft = null, voiceListening = false, voiceBusy = false) }
        } else if (screen == AppScreen.EDITOR) {
            _state.update { it.copy(screen = AppScreen.TREINOS, draft = null) }
        } else if (screen != AppScreen.PAINEL) {
            goPainel()
        }
    }

    fun openWorkouts() {
        _state.update { it.copy(screen = AppScreen.TREINOS) }
    }

    fun toggleDetails() {
        _state.update { it.copy(showDetails = !it.showDetails) }
    }

    fun toggleAutoReconnect(enabled: Boolean) {
        store.autoReconnect = enabled
        _state.update { it.copy(autoReconnect = enabled) }
    }

    fun setFormat(format: ResistanceCommandFormat?) {
        store.formatOverride = format
        _state.update { it.copy(formatOverride = format) }
        if (!_state.value.demo) client.setFormatOverride(format)
    }

    fun setLevel(level: Int, fromUser: Boolean = true) {
        val current = _state.value
        val target = level.coerceIn(current.minLevel, current.maxLevel)
        if (fromUser) {
            engine?.let { active ->
                if (!active.finished) nudgedStep = active.stepIndex
            }
        }
        _state.update { it.copy(targetLevel = target, reportedLevel = if (it.demo) target else it.reportedLevel) }
        if (current.demo) return
        client.requestLevel(target)
    }

    fun nudge(delta: Int) {
        val current = _state.value
        val base = current.targetLevel ?: current.reportedLevel ?: current.minLevel
        setLevel(base + delta)
    }

    fun selectWorkout(id: String) {
        store.saveSelected(_state.value.riderId, id)
        _state.update { it.copy(selectedWorkoutId = id.ifBlank { null }) }
    }

    fun startSelectedWorkout() {
        val current = _state.value
        val workout = current.workouts.firstOrNull { it.id == current.selectedWorkoutId }
        if (workout == null || workout.steps.isEmpty()) {
            show("Escolha um treino com pelo menos um bloco.")
            _state.update { it.copy(screen = AppScreen.TREINOS) }
            return
        }
        openSession(workout.name)
        engine = WorkoutEngine(workout).also { it.start() }
        appliedStep = -1
        nudgedStep = -1
        if (!_state.value.demo) client.startMachine()
        publishActive(sendLevel = true)
        if (_state.value.tracks.isNotEmpty()) player.play()
        _state.update {
            it.copy(
                screen = AppScreen.TREINO_RIDE,
                ridePlan = workout,
                status = if (it.link == LinkState.READY || it.demo) it.status else "Treino armado. Conecte a bike para aplicar o peso.",
            )
        }
    }

    fun pauseOrResume() {
        val active = engine ?: return
        if (active.finished) return
        if (active.running) {
            active.pause()
            player.pause()
            sessionRunning = false
            if (!_state.value.demo) client.pauseMachine()
        } else {
            active.resume()
            sessionRunning = sessionOpen
            if (_state.value.tracks.isNotEmpty()) player.play()
            if (!_state.value.demo) client.startMachine()
        }
        publishActive(sendLevel = false)
    }

    fun stopWorkout() {
        closeSession()
        if (!_state.value.demo) client.stopMachine()
        engine = null
        appliedStep = -1
        nudgedStep = -1
        player.pause()
        _state.update { it.copy(active = null, ridePlan = null) }
    }

    fun addTracks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val resolver = getApplication<Application>().contentResolver
        val added = uris.map { uri ->
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            RideTrack(uri.toString(), displayName(uri))
        }
        val merged = (_state.value.tracks + added).distinctBy { it.uri }
        store.saveTracks(merged)
        player.updateTracks(merged)
        _state.update { it.copy(tracks = merged) }
    }

    fun removeTrack(uri: String) {
        val merged = _state.value.tracks.filterNot { it.uri == uri }
        store.saveTracks(merged)
        player.updateTracks(merged)
        _state.update { it.copy(tracks = merged, musicIndex = it.musicIndex.coerceAtMost(merged.lastIndex.coerceAtLeast(0))) }
    }

    fun toggleMusic() {
        if (_state.value.tracks.isEmpty()) {
            show("Carregue músicas para tocar no treino.")
            return
        }
        if (_state.value.musicPlaying) player.pause() else player.play()
    }

    fun nextTrack() = player.next()

    fun previousTrack() = player.previous()

    fun resetRide() {
        if (engine != null || sessionOpen) stopWorkout()
        sessionMs = 0
        kcal = 0.0
        clearIntegrals()
        integratedMeters = 0.0
        simDistance = 0.0
        distanceBaseline = null
        _state.update { it.copy(elapsedMs = 0, distanceKm = 0.0, caloriesKcal = 0.0, sessionActive = false) }
    }

    fun toggleDemo() {
        val enable = !_state.value.demo
        if (enable) client.disconnect()
        simCadence = 0.0
        simSpeed = 0.0
        _state.update {
            it.copy(
                demo = enable,
                screen = AppScreen.PAINEL,
                link = if (enable) LinkState.DISCONNECTED else it.link,
                status = if (enable) "Demonstração, sem a bike" else "Desconectada",
                deviceName = if (enable) "Simulador" else it.deviceName,
                speedKmh = if (enable) 0.0 else null,
                cadenceRpm = if (enable) 0.0 else null,
                powerW = if (enable) 0 else null,
                reportedLevel = if (enable) it.targetLevel ?: 8 else null,
                targetLevel = it.targetLevel ?: if (enable) 8 else null,
            )
        }
    }

    fun toggleDemoPedaling() {
        _state.update { it.copy(demoPedaling = !it.demoPedaling) }
    }

    fun newWorkout() {
        val draft = Workout(id = newId(), name = "Novo treino", steps = listOf(blankStep()))
        _state.update { it.copy(screen = AppScreen.EDITOR, draft = draft) }
    }

    fun editWorkout(id: String) {
        val workout = _state.value.workouts.firstOrNull { it.id == id } ?: return
        _state.update { it.copy(screen = AppScreen.EDITOR, draft = workout) }
    }

    fun duplicateWorkout(id: String) {
        val workout = _state.value.workouts.firstOrNull { it.id == id } ?: return
        val copy = workout.copy(
            id = newId(),
            name = "${workout.name} cópia",
            steps = workout.steps.map { it.copy(id = newId()) },
        )
        saveList(_state.value.workouts + copy)
        selectWorkout(copy.id)
    }

    fun deleteWorkout(id: String) {
        val remaining = _state.value.workouts.filterNot { it.id == id }
        saveList(remaining)
        if (_state.value.selectedWorkoutId == id) {
            selectWorkout(remaining.firstOrNull()?.id ?: "")
        }
        if (engine?.workout?.id == id) stopWorkout()
    }

    fun restorePresets() {
        val presets = defaultWorkouts()
        saveList(presets)
        if (presets.none { it.id == _state.value.selectedWorkoutId }) {
            selectWorkout(presets.first().id)
        }
        val running = engine?.workout?.id
        if (running != null && presets.none { it.id == running }) {
            stopWorkout()
        }
    }

    fun updateDraftName(name: String) {
        _state.update { it.copy(draft = it.draft?.copy(name = name)) }
    }

    fun addDraftStep() {
        _state.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(steps = draft.steps + blankStep()))
        }
    }

    fun updateDraftStep(step: WorkoutStep) {
        _state.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(steps = draft.steps.map { if (it.id == step.id) step else it }))
        }
    }

    fun deleteDraftStep(id: String) {
        _state.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(steps = draft.steps.filterNot { it.id == id }))
        }
    }

    fun moveDraftStep(id: String, up: Boolean) {
        _state.update { state ->
            val draft = state.draft ?: return@update state
            val index = draft.steps.indexOfFirst { it.id == id }
            if (index < 0) return@update state
            val target = if (up) index - 1 else index + 1
            if (target !in draft.steps.indices) return@update state
            val steps = draft.steps.toMutableList()
            val item = steps.removeAt(index)
            steps.add(target, item)
            state.copy(draft = draft.copy(steps = steps))
        }
    }

    fun saveDraft() {
        val draft = _state.value.draft ?: return
        val clean = draft.copy(
            name = draft.name.trim().ifBlank { "Treino" },
            steps = draft.steps.filter { it.durationSec > 0 },
        )
        if (clean.steps.isEmpty()) {
            show("Inclua pelo menos um bloco com duração.")
            return
        }
        val others = _state.value.workouts.filterNot { it.id == clean.id }
        saveList(others + clean)
        selectWorkout(clean.id)
        _state.update { it.copy(screen = AppScreen.TREINOS, draft = null) }
    }

    override fun onScan(devices: List<DiscoveredBike>) {
        _state.update { it.copy(devices = devices) }
    }

    override fun onLink(state: LinkState, name: String?, address: String?, detail: String) {
        if (state == LinkState.READY && address != null) {
            store.lastAddress = address
            store.lastName = name
        }
        val wasReady = _state.value.link == LinkState.READY
        if (state == LinkState.DISCONNECTED && wasReady && engine?.running == true) {
            engine?.pause()
            player.pause()
            sessionRunning = false
        }
        _state.update {
            val keepMetrics = state == LinkState.READY || it.demo
            it.copy(
                link = if (it.demo) it.link else state,
                status = if (it.demo) it.status else detail,
                deviceName = name ?: it.deviceName,
                lastName = name ?: it.lastName,
                speedKmh = if (keepMetrics) it.speedKmh else null,
                cadenceRpm = if (keepMetrics) it.cadenceRpm else null,
                powerW = if (keepMetrics) it.powerW else null,
                heartRate = if (keepMetrics) it.heartRate else null,
                reportedLevel = if (keepMetrics) it.reportedLevel else null,
                controlReady = if (state == LinkState.READY) it.controlReady else false,
                active = engine?.let { active -> projection(active) },
            )
        }
    }

    override fun onSample(sample: IndoorBikeSample) {
        if (_state.value.demo) return
        val now = SystemClock.elapsedRealtime()
        val deltaSec = if (lastSampleAt == 0L) 0.0 else ((now - lastSampleAt) / 1000.0).coerceIn(0.0, 3.0)
        lastSampleAt = now
        val speed = sample.speedKmh
        if (speed != null) rawSpeed = speed
        val level = sample.resistanceRaw?.let { resistanceToLevel(it, range) }
        if (level != null) adoptBikeLevel(level)
        var distanceKm = _state.value.distanceKm
        if (sessionRunning) {
            if (sample.distanceMeters != null) {
                if (distanceBaseline == null) distanceBaseline = sample.distanceMeters
                distanceKm = (sample.distanceMeters - (distanceBaseline ?: sample.distanceMeters)).coerceAtLeast(0) / 1000.0
            } else if (deltaSec > 0) {
                integratedMeters += rawSpeed / 3.6 * deltaSec
                distanceKm = integratedMeters / 1000.0
            }
        }
        val smoothedSpeed = speed?.let { smooth(_state.value.speedKmh, it) } ?: _state.value.speedKmh
        val smoothedCadence = sample.cadenceRpm?.let { smooth(_state.value.cadenceRpm, it) } ?: _state.value.cadenceRpm
        if (sessionRunning) {
            addEnergy(deltaSec, sample.powerWatts ?: 0, smoothedSpeed, smoothedCadence)
        }
        _state.update { current ->
            current.copy(
                speedKmh = smoothedSpeed ?: current.speedKmh,
                cadenceRpm = smoothedCadence ?: current.cadenceRpm,
                powerW = sample.powerWatts ?: current.powerW,
                heartRate = sample.heartRate ?: current.heartRate,
                reportedLevel = level ?: current.reportedLevel,
                targetLevel = if (level != null && engine == null) level else current.targetLevel,
                distanceKm = if (sessionRunning) distanceKm else current.distanceKm,
                caloriesKcal = kcal,
            )
        }
    }

    override fun onBikeLevel(level: Int) {
        if (_state.value.demo) return
        adoptBikeLevel(level)
    }

    override fun onRange(range: ResistanceRange) {
        this.range = range
        _state.update {
            it.copy(
                minLevel = range.minLevel.coerceAtLeast(1),
                maxLevel = range.maxLevel.coerceAtLeast(range.minLevel),
                rangeLabel = "${range.minLevel} a ${range.maxLevel}" + if (range.usesTenths) " · comando em décimos" else " · comando em nível",
            )
        }
    }

    override fun onControl(ready: Boolean, detail: String, format: ResistanceCommandFormat?) {
        _state.update {
            it.copy(
                controlReady = ready,
                controlDetail = detail,
                status = if (it.link == LinkState.READY || ready) detail else it.status,
                formatInUse = format ?: it.formatInUse,
            )
        }
    }

    override fun onPacket(hex: String) {
        _state.update { it.copy(packetHex = hex) }
    }

    override fun onCleared() {
        coachJob?.cancel()
        voice.release()
        player.release()
        client.close()
        super.onCleared()
    }

    private fun tick(deltaMs: Long) {
        val current = _state.value
        if (current.demo) simulate(deltaMs, current)
        val active = engine
        if (active != null) {
            val wasFinished = active.finished
            if (active.running) active.tick(deltaMs)
            if (!wasFinished && active.finished) {
                player.pause()
                publishActive(sendLevel = false)
                closeSession()
                if (!current.demo) client.stopMachine()
                return
            }
            publishActive(sendLevel = active.stepIndex != appliedStep && !active.finished)
            if (sessionRunning) {
                _state.update { it.copy(caloriesKcal = kcal) }
            }
            return
        }
        if (sessionRunning) {
            sessionMs += deltaMs
            _state.update { it.copy(elapsedMs = sessionMs) }
        }
    }

    private fun simulate(deltaMs: Long, current: DashState) {
        val level = current.targetLevel ?: current.reportedLevel ?: 8
        val seconds = deltaMs / 1000.0
        val targetCadence = if (current.demoPedaling) (78 + (16 - level) * 0.8) else 0.0
        simCadence += (targetCadence - simCadence) * 0.12
        val wobble = sin(SystemClock.elapsedRealtime() / 900.0) * 1.3
        simSpeed = (simCadence * 0.31 * (1.08 - level / 110.0) + wobble).coerceAtLeast(0.0)
        if (!current.demoPedaling) simSpeed *= 0.4
        val power = (simCadence * level * 0.38).roundToInt()
        if (sessionRunning) {
            simDistance += simSpeed / 3.6 * seconds
            addEnergy(seconds, power, simSpeed, simCadence)
        }
        _state.update {
            it.copy(
                speedKmh = simSpeed,
                cadenceRpm = simCadence,
                powerW = power,
                reportedLevel = level,
                targetLevel = level,
                distanceKm = if (sessionOpen) simDistance / 1000.0 else it.distanceKm,
                caloriesKcal = kcal,
            )
        }
    }

    private fun publishActive(sendLevel: Boolean) {
        val active = engine ?: return
        val step = active.currentStep
        if (sendLevel && step != null && !active.finished && nudgedStep != active.stepIndex) {
            setLevel(step.level.coerceIn(_state.value.minLevel, _state.value.maxLevel), fromUser = false)
        }
        appliedStep = active.stepIndex
        _state.update { it.copy(active = projection(active), elapsedMs = active.elapsedTotalMs()) }
    }

    private fun projection(active: WorkoutEngine): ActiveWorkout {
        val step = active.currentStep
        val next = active.workout.steps.getOrNull(active.stepIndex + 1)
        return ActiveWorkout(
            workoutId = active.workout.id,
            name = active.workout.name,
            stepIndex = active.stepIndex,
            stepCount = active.workout.steps.size,
            stepName = step?.name ?: "Concluído",
            stepLevel = step?.level ?: _state.value.targetLevel ?: 0,
            nextName = next?.name,
            nextLevel = next?.level,
            remainingInStepMs = active.remainingInStepMs(),
            elapsedInStepMs = active.elapsedInStepMs,
            stepDurationMs = (step?.durationSec ?: 0) * 1000L,
            elapsedMs = active.elapsedTotalMs(),
            totalMs = active.workout.totalSec * 1000L,
            finished = active.finished,
            paused = !active.running && !active.finished,
        )
    }

    private fun saveList(workouts: List<Workout>) {
        store.saveWorkouts(_state.value.riderId, workouts)
        _state.update { it.copy(workouts = workouts) }
    }

    fun openVoice() {
        val rider = _state.value.riders.firstOrNull { it.id == _state.value.riderId }
        _state.update {
            it.copy(
                screen = AppScreen.VOZ,
                voiceListening = false,
                voiceBusy = false,
                voiceNote = if (rider == null) "Escolha a pessoa na gaveta. O treino fica com ela." else "",
            )
        }
    }

    fun updateTranscript(text: String) {
        _state.update { it.copy(voiceTranscript = text) }
    }

    fun noteVoice(message: String) {
        _state.update { it.copy(voiceNote = message, voiceListening = false) }
    }

    fun saveOpenAiKey(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        store.saveOpenAiKey(clean)
        _state.update { it.copy(openAiReady = true) }
    }

    fun clearOpenAiKey() {
        store.clearOpenAiKey()
        _state.update { it.copy(openAiReady = false) }
    }

    fun beginListening() {
        val app = getApplication<Application>()
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            noteVoice("Permita o microfone para falar o treino.")
            return
        }
        _state.update { it.copy(voiceListening = true, voiceNote = "Ouvindo… fale o treino.") }
        voice.start(
            onPartial = { text -> _state.update { it.copy(voiceTranscript = text) } },
            onFinal = { text ->
                _state.update {
                    it.copy(
                        voiceTranscript = text.ifBlank { it.voiceTranscript },
                        voiceListening = false,
                        voiceNote = "Texto pronto. Toque em Enviar.",
                    )
                }
            },
            onError = { message ->
                if (_state.value.voiceListening) noteVoice(message)
            },
        )
    }

    fun stopListening() {
        voice.stop()
        _state.update { it.copy(voiceListening = false, voiceNote = "Texto pronto. Toque em Enviar.") }
    }

    fun leaveVoice() {
        voice.release()
        if (_state.value.voiceListening) {
            _state.update { it.copy(voiceListening = false) }
        }
    }

    fun resetCoachTalk() {
        coachJob?.cancel()
        voice.release()
        _state.update {
            it.copy(
                coachExchanges = emptyList(),
                coachProposals = emptyList(),
                voiceTranscript = "",
                voiceNote = "",
                voiceBusy = false,
                voiceListening = false,
            )
        }
    }

    fun reviewCoachProposal(index: Int) {
        val workout = _state.value.coachProposals.getOrNull(index) ?: return
        _state.update {
            it.copy(
                screen = AppScreen.EDITOR,
                draft = workout,
                status = "Revise os blocos e toque em Salvar treino.",
            )
        }
    }

    fun saveCoachProposal(index: Int) {
        val workout = _state.value.coachProposals.getOrNull(index) ?: return
        val others = _state.value.workouts.filterNot { it.id == workout.id }
        saveList(others + workout)
        noteVoice("Guardei ${workout.name}.")
    }

    fun saveAllCoachProposals() {
        val proposals = _state.value.coachProposals
        if (proposals.isEmpty()) return
        val ids = proposals.map { it.id }.toSet()
        saveList(_state.value.workouts.filterNot { it.id in ids } + proposals)
        _state.update {
            it.copy(
                screen = AppScreen.TREINOS,
                voiceBusy = false,
                status = "Guardei ${proposals.size} treinos.",
            )
        }
    }

    fun askCoach() {
        val current = _state.value
        val rider = current.riders.firstOrNull { it.id == current.riderId }
        if (rider == null) {
            noteVoice("Escolha a pessoa na gaveta. O treino fica com ela.")
            return
        }
        val intention = current.voiceTranscript.trim()
        if (intention.isEmpty()) {
            noteVoice("Fale ou escreva o que você quer.")
            return
        }
        val key = store.openAiKey()
        if (key == null) {
            noteVoice("Abra Configurações na gaveta e guarde a chave da OpenAI.")
            return
        }
        if (current.voiceBusy) return
        val history = current.coachExchanges
        _state.update { it.copy(voiceBusy = true, voiceTranscript = "", voiceNote = "A OpenAI está respondendo…") }
        coachJob?.cancel()
        coachJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val body = coachRequestJson(rider, Year.now().value, history, intention)
                    val reply = openAiCoachReply(key, body)
                    intention to parseCoachReply(reply)
                }
            }
            if (!isActive) return@launch
            result.fold(
                onSuccess = { (said, turn) ->
                    val shown = if (turn.ready) {
                        val intro = turn.reply.ifBlank { "Montei ${turn.workouts.size} treinos." }
                        intro
                    } else {
                        turn.reply
                    }
                    val exchange = CoachExchange(
                        personSaid = said,
                        assistantRaw = coachMemoryRaw(turn),
                        assistantShown = shown,
                    )
                    _state.update {
                        it.copy(
                            voiceBusy = false,
                            voiceNote = "",
                            coachExchanges = it.coachExchanges + exchange,
                            coachProposals = if (turn.ready) turn.workouts else emptyList(),
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            voiceBusy = false,
                            voiceTranscript = intention,
                            voiceNote = error.message ?: "Não consegui montar o treino.",
                        )
                    }
                },
            )
        }
    }

    private fun show(message: String) {
        _state.update { it.copy(status = message) }
    }

    private fun riderWeight(): Double? =
        _state.value.riders.firstOrNull { it.id == _state.value.riderId }?.weightKg

    private fun addEnergy(dtSec: Double, watts: Int, speed: Double?, cadence: Double?) {
        if (!sessionRunning || dtSec <= 0.0) return
        if (watts > 0) {
            kcal += rideCaloriesKcal(watts, dtSec, riderWeight())
            powerIntegral += watts * dtSec
            powerTime += dtSec
        }
        if (speed != null && speed > 0.0) {
            speedIntegral += speed * dtSec
            speedTime += dtSec
        }
        if (cadence != null && cadence > 0.0) {
            cadenceIntegral += cadence * dtSec
            cadenceTime += dtSec
        }
    }

    private fun clearIntegrals() {
        powerIntegral = 0.0
        powerTime = 0.0
        speedIntegral = 0.0
        speedTime = 0.0
        cadenceIntegral = 0.0
        cadenceTime = 0.0
    }

    private fun openSession(title: String) {
        if (sessionOpen) closeSession()
        sessionOpen = true
        sessionRunning = true
        sessionTitle = title
        sessionStartedAt = System.currentTimeMillis()
        sessionMs = 0L
        kcal = 0.0
        clearIntegrals()
        integratedMeters = 0.0
        simDistance = 0.0
        distanceBaseline = null
        _state.update {
            it.copy(sessionActive = true, caloriesKcal = 0.0, elapsedMs = 0, distanceKm = 0.0)
        }
    }

    private fun closeSession() {
        if (!sessionOpen) {
            sessionRunning = false
            _state.update { it.copy(sessionActive = false) }
            return
        }
        sessionRunning = false
        val duration = engine?.elapsedTotalMs() ?: sessionMs
        val riderId = _state.value.riderId
        val saved = duration >= 15_000L && riderId != null
        val history = if (saved) {
            val record = RideRecord(
                id = newId(),
                riderId = riderId,
                startedAtMs = sessionStartedAt,
                durationMs = duration,
                distanceKm = _state.value.distanceKm,
                calories = kcal,
                avgSpeedKmh = if (speedTime > 0.0) speedIntegral / speedTime else 0.0,
                avgPowerW = if (powerTime > 0.0) (powerIntegral / powerTime).roundToInt() else 0,
                avgCadence = if (cadenceTime > 0.0) (cadenceIntegral / cadenceTime).roundToInt() else 0,
                title = sessionTitle,
            )
            val next = (listOf(record) + _state.value.history).take(200)
            store.saveHistory(next)
            next
        } else {
            _state.value.history
        }
        sessionOpen = false
        val note = when {
            saved -> "Treino salvo no histórico."
            riderId == null && duration >= 15_000L -> "Cadastre a pessoa para guardar o treino."
            else -> _state.value.status
        }
        _state.update { it.copy(sessionActive = false, history = history, caloriesKcal = kcal, status = note) }
    }

    private fun adoptBikeLevel(level: Int) {
        val freeRide = engine == null
        val current = _state.value
        if (current.reportedLevel == level && (!freeRide || current.targetLevel == level)) return
        if (freeRide) client.noteExternalLevel(level)
        _state.update {
            it.copy(
                reportedLevel = level,
                targetLevel = if (freeRide) level else it.targetLevel,
            )
        }
    }

    private fun blankStep(): WorkoutStep = WorkoutStep(newId(), "Bloco", 60, 8)

    private fun displayName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0) return cursor.getString(column) ?: "Faixa"
            }
        }
        return uri.lastPathSegment ?: "Faixa"
    }

    private fun smooth(previous: Double?, sample: Double): Double {
        if (previous == null) return sample
        return previous * 0.6 + sample * 0.4
    }

}
