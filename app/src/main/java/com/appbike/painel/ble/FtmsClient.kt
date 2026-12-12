package com.appbike.painel.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.appbike.painel.ftms.ControlResponse
import com.appbike.painel.ftms.FtmsUuid
import com.appbike.painel.ftms.IndoorBikeSample
import com.appbike.painel.ftms.OP_REQUEST_CONTROL
import com.appbike.painel.ftms.OP_SET_RESISTANCE
import com.appbike.painel.ftms.OP_START
import com.appbike.painel.ftms.OP_STOP
import com.appbike.painel.ftms.STOP_PARAM_PAUSE
import com.appbike.painel.ftms.STOP_PARAM_STOP
import com.appbike.painel.ftms.RESULT_CONTROL_NOT_PERMITTED
import com.appbike.painel.ftms.RESULT_INVALID
import com.appbike.painel.ftms.RESULT_NOT_SUPPORTED
import com.appbike.painel.ftms.RESULT_SUCCESS
import com.appbike.painel.ftms.ResistanceCommandFormat
import com.appbike.painel.ftms.ResistanceRange
import com.appbike.painel.ftms.encodeSetResistance
import com.appbike.painel.ftms.parseControlResponse
import com.appbike.painel.ftms.parseIndoorBikeData
import com.appbike.painel.ftms.parseResistanceRange
import com.appbike.painel.ftms.parseTargetResistance
import com.appbike.painel.ftms.resistanceToLevel
import com.appbike.painel.ftms.resistanceFormatsToTry
import com.appbike.painel.ftms.toHex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class DiscoveredBike(
    val name: String,
    val address: String,
    val rssi: Int,
    val ftms: Boolean,
)

enum class LinkState { DISCONNECTED, SCANNING, CONNECTING, READY }

interface BikeListener {
    fun onScan(devices: List<DiscoveredBike>)
    fun onLink(state: LinkState, name: String?, address: String?, detail: String)
    fun onSample(sample: IndoorBikeSample)
    fun onRange(range: ResistanceRange)
    fun onControl(ready: Boolean, detail: String, format: ResistanceCommandFormat?)
    fun onPacket(hex: String)
    fun onBikeLevel(level: Int)
}

@SuppressLint("MissingPermission")
class FtmsClient(
    context: Context,
    private val listener: BikeListener,
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queue = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val found = linkedMapOf<String, DiscoveredBike>()

    private var gatt: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var scanGeneration = 0
    private var servicesRequested = false
    private var controlReady = false
    private var controlChar: BluetoothGattCharacteristic? = null
    private var range: ResistanceRange? = null
    private var formatOverride: ResistanceCommandFormat? = null
    private var formatInUse: ResistanceCommandFormat? = null

    @Volatile private var desiredLevel: Int? = null
    @Volatile private var lastSentLevel: Int? = null
    @Volatile private var failedLevel: Int? = null
    @Volatile private var flushPosted = false

    private var readWait: CompletableDeferred<ByteArray?>? = null
    private var pendingReadUuid: UUID? = null
    private var writeWait: CompletableDeferred<Boolean>? = null
    private var writeOutstanding = false
    private var descWait: CompletableDeferred<Boolean>? = null
    private var descOutstanding = false
    private var responseWait: CompletableDeferred<Int>? = null
    private var expectedOp: Int? = null

    val isBluetoothOn: Boolean
        get() = bluetoothManager?.adapter?.isEnabled == true

    val hasAdapter: Boolean
        get() = bluetoothManager?.adapter != null

    init {
        scope.launch {
            for (block in queue) {
                try {
                    block()
                } catch (error: Exception) {
                    Log.e(TAG, "Operação BLE interrompida", error)
                }
            }
        }
    }

    fun setFormatOverride(format: ResistanceCommandFormat?) {
        formatOverride = format
        formatInUse = format
        lastSentLevel = null
        failedLevel = null
        desiredLevel?.let { requestLevel(it) }
    }

    fun startScan() {
        val scanner = bluetoothManager?.adapter?.bluetoothLeScanner
        if (scanner == null) {
            listener.onLink(LinkState.DISCONNECTED, null, null, "Ligue o Bluetooth do tablet.")
            return
        }
        stopScan()
        found.clear()
        listener.onScan(emptyList())
        val generation = ++scanGeneration
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (generation != scanGeneration) return
                consider(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                if (generation != scanGeneration) return
                results.forEach(::consider)
            }

            override fun onScanFailed(errorCode: Int) {
                listener.onLink(LinkState.DISCONNECTED, null, null, "A busca Bluetooth falhou ($errorCode).")
            }
        }
        scanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        try {
            scanner.startScan(null, settings, callback)
        } catch (error: SecurityException) {
            listener.onLink(LinkState.DISCONNECTED, null, null, "O tablet bloqueou a busca Bluetooth.")
            return
        }
        listener.onLink(LinkState.SCANNING, null, null, "Procurando a Smart Advanced 13K…")
        main.postDelayed({
            if (generation == scanGeneration) stopScan()
        }, 15_000)
    }

    fun stopScan() {
        scanGeneration++
        val callback = scanCallback ?: return
        scanCallback = null
        try {
            bluetoothManager?.adapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (_: Exception) {
        }
    }

    fun connect(address: String) {
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            listener.onLink(LinkState.DISCONNECTED, null, null, "Ligue o Bluetooth do tablet.")
            return
        }
        stopScan()
        val previous = gatt
        gatt = null
        controlReady = false
        lastSentLevel = null
        failedLevel = null
        servicesRequested = false
        releaseWaiters()
        main.post {
            try {
                previous?.disconnect()
            } catch (_: Exception) {
            }
            try {
                previous?.close()
            } catch (_: Exception) {
            }
        }
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            listener.onLink(LinkState.DISCONNECTED, null, null, "Endereço Bluetooth inválido.")
            return
        }
        try {
            listener.onLink(LinkState.CONNECTING, device.name, address, "Conectando…")
            gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            listener.onLink(LinkState.DISCONNECTED, null, null, "Sem permissão para conectar no Bluetooth.")
        }
    }

    fun disconnect() {
        stopScan()
        controlReady = false
        lastSentLevel = null
        failedLevel = null
        val current = gatt
        gatt = null
        controlChar = null
        releaseWaiters()
        main.post {
            try {
                current?.disconnect()
            } catch (_: Exception) {
            }
            try {
                current?.close()
            } catch (_: Exception) {
            }
        }
        listener.onControl(false, "Desconectada", formatInUse)
        listener.onLink(LinkState.DISCONNECTED, null, null, "Desconectada")
    }

    fun requestLevel(level: Int) {
        desiredLevel = level
        failedLevel = null
        postFlush()
    }

    /** A bike mudou a marcha sozinha. Guarda o nível sem mandar comando de volta. */
    fun noteExternalLevel(level: Int) {
        desiredLevel = level
        lastSentLevel = level
        failedLevel = null
    }

    /** Inicia a sessão no painel da bike. Só deve ser chamado pelo botão de iniciar. */
    fun startMachine() {
        queue.trySend {
            if (controlChar == null) return@trySend
            writeControl(byteArrayOf(OP_REQUEST_CONTROL.toByte()), OP_REQUEST_CONTROL)
            val started = writeControl(byteArrayOf(OP_START.toByte()), OP_START)
            if (started == RESULT_SUCCESS) {
                controlReady = true
                listener.onControl(true, "Bike iniciada. Pode pedalar.", formatInUse)
            }
            delay(400)
            lastSentLevel = null
            failedLevel = null
            postFlush()
        }
    }

    /** Encerra a sessão no painel da bike. */
    fun stopMachine() {
        queue.trySend {
            if (controlChar == null) return@trySend
            writeControl(byteArrayOf(OP_REQUEST_CONTROL.toByte()), OP_REQUEST_CONTROL)
            val stopped = writeControl(
                byteArrayOf(OP_STOP.toByte(), STOP_PARAM_STOP.toByte()),
                OP_STOP,
            )
            if (stopped == RESULT_SUCCESS) {
                listener.onControl(controlReady, "Bike parada.", formatInUse)
            }
        }
    }

    /** Pausa a sessão no painel da bike. */
    fun pauseMachine() {
        queue.trySend {
            if (controlChar == null) return@trySend
            writeControl(byteArrayOf(OP_REQUEST_CONTROL.toByte()), OP_REQUEST_CONTROL)
            writeControl(byteArrayOf(OP_STOP.toByte(), STOP_PARAM_PAUSE.toByte()), OP_STOP)
        }
    }

    fun close() {
        disconnect()
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun postFlush() {
        if (flushPosted) return
        flushPosted = true
        queue.trySend {
            try {
                val target = desiredLevel
                if (controlReady && target != null && target != lastSentLevel && target != failedLevel) {
                    val ok = executeSetLevel(target)
                    if (ok) lastSentLevel = target else failedLevel = target
                }
            } finally {
                flushPosted = false
                val target = desiredLevel
                if (controlReady && target != null && target != lastSentLevel && target != failedLevel) {
                    postFlush()
                }
            }
        }
    }

    private fun consider(result: ScanResult) {
        try {
            considerResult(result)
        } catch (_: SecurityException) {
        }
    }

    private fun considerResult(result: ScanResult) {
        val device = result.device ?: return
        val record = result.scanRecord
        val advertised = record?.serviceUuids?.any { it.uuid == FtmsUuid.service } == true
        val name = device.name ?: record?.deviceName
        if (name.isNullOrBlank() && !advertised) return
        val bike = DiscoveredBike(
            name = name?.ifBlank { "Bike FTMS" } ?: "Bike FTMS",
            address = device.address,
            rssi = result.rssi,
            ftms = advertised,
        )
        val previous = found[bike.address]
        found[bike.address] = bike.copy(
            name = if (bike.name == "Bike FTMS") previous?.name ?: bike.name else bike.name,
            ftms = bike.ftms || previous?.ftms == true,
            rssi = maxOf(bike.rssi, previous?.rssi ?: Int.MIN_VALUE),
        )
        listener.onScan(found.values.sortedWith(compareByDescending<DiscoveredBike> { it.ftms }.thenByDescending { it.rssi }))
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt != this@FtmsClient.gatt) {
                gatt.close()
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    listener.onLink(LinkState.CONNECTING, gatt.device.name, gatt.device.address, "Lendo o serviço da bike…")
                    gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                    gatt.requestMtu(247)
                    main.postDelayed({
                        if (gatt == this@FtmsClient.gatt) discoverOnce(gatt)
                    }, 1_500)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (this@FtmsClient.gatt == gatt) {
                        controlReady = false
                        lastSentLevel = null
                        releaseWaiters()
                        listener.onControl(false, "A bike desconectou", formatInUse)
                        listener.onLink(
                            LinkState.DISCONNECTED,
                            gatt.device.name,
                            gatt.device.address,
                            if (status == BluetoothGatt.GATT_SUCCESS) "Desconectada" else "A conexão caiu ($status). Tente de novo.",
                        )
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (gatt == this@FtmsClient.gatt) discoverOnce(gatt)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt != this@FtmsClient.gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener.onLink(LinkState.DISCONNECTED, gatt.device.name, gatt.device.address, "Não consegui ler os serviços da bike.")
                return
            }
            queue.trySend { setup(gatt) }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            finishRead(characteristic.uuid, if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (Build.VERSION.SDK_INT >= 33) return
            finishRead(characteristic.uuid, if (status == BluetoothGatt.GATT_SUCCESS) characteristic.value else null)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (!writeOutstanding) return
            writeOutstanding = false
            writeWait?.let { if (!it.isCompleted) it.complete(status == BluetoothGatt.GATT_SUCCESS) }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (!descOutstanding) return
            descOutstanding = false
            descWait?.let { if (!it.isCompleted) it.complete(status == BluetoothGatt.GATT_SUCCESS) }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleNotification(characteristic, value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT >= 33) return
            handleNotification(characteristic, characteristic.value ?: return)
        }
    }

    private fun discoverOnce(gatt: BluetoothGatt) {
        if (servicesRequested || gatt != this.gatt) return
        servicesRequested = true
        gatt.discoverServices()
    }

    private suspend fun setup(gatt: BluetoothGatt) {
        if (gatt != this.gatt) return
        val service = gatt.getService(FtmsUuid.service)
        if (service == null) {
            listener.onLink(
                LinkState.DISCONNECTED,
                gatt.device.name,
                gatt.device.address,
                "Esse aparelho não fala o protocolo FTMS da bike.",
            )
            return
        }
        val data = service.getCharacteristic(FtmsUuid.indoorBikeData)
        val control = service.getCharacteristic(FtmsUuid.controlPoint)
        val rangeChar = service.getCharacteristic(FtmsUuid.resistanceRange)
        val statusChar = service.getCharacteristic(FtmsUuid.machineStatus)
        controlChar = control
        if (data != null) enable(gatt, data, indicate = false)
        if (statusChar != null) {
            val notify = statusChar.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
            val indicate = statusChar.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
            if (notify || indicate) enable(gatt, statusChar, indicate = indicate && !notify)
        }
        if (control != null) {
            val indicate = control.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
            enable(gatt, control, indicate)
        }
        if (rangeChar != null) {
            val bytes = read(gatt, rangeChar)
            if (bytes != null) {
                parseResistanceRange(bytes)?.let {
                    range = it
                    listener.onRange(it)
                    listener.onPacket("faixa ${bytes.toHex()}")
                }
            }
        }
        var detail = "Conectada. Recebendo velocidade e carga."
        if (control != null) {
            val granted = writeControl(byteArrayOf(OP_REQUEST_CONTROL.toByte()), OP_REQUEST_CONTROL)
            detail = when {
                granted == RESULT_SUCCESS -> "Conectada. A bike inicia quando você tocar em iniciar."
                granted == RESULT_CONTROL_NOT_PERMITTED -> "Outro app está no controle da bike. Feche Zwift, Kinomap ou similar."
                else -> "Conectada. Recebendo velocidade e carga."
            }
        } else {
            detail = "A bike envia dados, mas não oferece controle de carga."
        }
        controlReady = control != null
        listener.onControl(controlReady, detail, formatInUse)
        listener.onLink(LinkState.READY, gatt.device.name, gatt.device.address, detail)
        delay(300)
        postFlush()
    }

    private suspend fun executeSetLevel(level: Int): Boolean {
        val formats = resistanceFormatsToTry(range, formatOverride)
        for (format in formats) {
            var result = writeControl(encodeSetResistance(level, format), OP_SET_RESISTANCE)
            if (result == RESULT_CONTROL_NOT_PERMITTED) {
                val granted = writeControl(byteArrayOf(OP_REQUEST_CONTROL.toByte()), OP_REQUEST_CONTROL)
                if (granted == RESULT_SUCCESS) {
                    result = writeControl(encodeSetResistance(level, format), OP_SET_RESISTANCE)
                }
            }
            when (result) {
                RESULT_SUCCESS -> {
                    formatInUse = format
                    listener.onControl(true, "Peso $level enviado · ${format.label}", format)
                    return true
                }
                RESULT_NOT_SUPPORTED -> {
                    listener.onControl(controlReady, "A bike não aceita ajuste de peso pelo Bluetooth.", formatInUse)
                    return false
                }
                RESULT_INVALID -> Unit
                else -> {
                    if (formatOverride != null) break
                }
            }
        }
        listener.onControl(
            controlReady,
            "A bike recusou o peso $level. Em Detalhes, teste outro formato de carga.",
            formatInUse,
        )
        return false
    }

    private suspend fun enable(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, indicate: Boolean): Boolean {
        if (!gatt.setCharacteristicNotification(characteristic, true)) return false
        val descriptor = characteristic.getDescriptor(FtmsUuid.cccd) ?: return false
        val value = if (indicate) {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        }
        val deferred = CompletableDeferred<Boolean>()
        descWait = deferred
        descOutstanding = true
        val started = writeDescriptor(gatt, descriptor, value)
        if (!started) {
            descOutstanding = false
            descWait = null
            return false
        }
        val ok = withTimeoutOrNull(2_500) { deferred.await() } ?: false
        if (descWait == deferred) descWait = null
        if (!ok) {
            descOutstanding = false
            delay(80)
        }
        return ok
    }

    private suspend fun read(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic): ByteArray? {
        val deferred = CompletableDeferred<ByteArray?>()
        readWait = deferred
        pendingReadUuid = characteristic.uuid
        val started = gatt.readCharacteristic(characteristic)
        if (!started) {
            pendingReadUuid = null
            readWait = null
            return null
        }
        val value = withTimeoutOrNull(2_500) { deferred.await() }
        if (readWait == deferred) {
            readWait = null
            pendingReadUuid = null
        }
        if (value == null) delay(80)
        return value
    }

    private suspend fun writeControl(bytes: ByteArray, expectOp: Int): Int {
        val current = gatt ?: return -1
        val characteristic = controlChar ?: return -1
        if (current != gatt) return -1
        val deferred = CompletableDeferred<Int>()
        responseWait = deferred
        expectedOp = expectOp
        val writeType = preferredWriteType(characteristic)
        val ack = CompletableDeferred<Boolean>()
        writeWait = ack
        writeOutstanding = true
        Log.i(TAG, "Comando ${bytes.toHex()}")
        val started = writeCharacteristic(current, characteristic, bytes, writeType)
        if (!started) {
            writeOutstanding = false
            responseWait = null
            expectedOp = null
            return -1
        }
        val wrote = withTimeoutOrNull(2_000) { ack.await() } ?: false
        if (writeWait == ack) writeWait = null
        if (!wrote) {
            writeOutstanding = false
            responseWait = null
            expectedOp = null
            delay(80)
            return -1
        }
        val result = withTimeoutOrNull(2_500) { deferred.await() }
        if (responseWait == deferred) {
            responseWait = null
            expectedOp = null
        }
        if (result == null) delay(80)
        return result ?: -2
    }

    private fun finishRead(uuid: UUID, value: ByteArray?) {
        if (uuid != pendingReadUuid) return
        pendingReadUuid = null
        readWait?.let { if (!it.isCompleted) it.complete(value) }
    }

    private fun handleNotification(characteristic: BluetoothGattCharacteristic, value: ByteArray) {
        when (characteristic.uuid) {
            FtmsUuid.indoorBikeData -> {
                listener.onPacket(value.toHex())
                parseIndoorBikeData(value)?.let(listener::onSample)
            }
            FtmsUuid.controlPoint -> {
                val response = parseControlResponse(value) ?: return
                val wait = responseWait
                val op = expectedOp
                if (wait != null && op != null && response.requestOp == op && !wait.isCompleted) {
                    expectedOp = null
                    wait.complete(response.result)
                }
            }
            FtmsUuid.machineStatus -> {
                listener.onPacket("status ${value.toHex()}")
                val raw = parseTargetResistance(value) ?: return
                listener.onBikeLevel(resistanceToLevel(raw, range))
            }
        }
    }

    private fun releaseWaiters() {
        pendingReadUuid = null
        writeOutstanding = false
        descOutstanding = false
        expectedOp = null
        readWait?.let { if (!it.isCompleted) it.complete(null) }
        writeWait?.let { if (!it.isCompleted) it.complete(false) }
        descWait?.let { if (!it.isCompleted) it.complete(false) }
        responseWait?.let { if (!it.isCompleted) it.complete(-1) }
        readWait = null
        writeWait = null
        descWait = null
        responseWait = null
    }

    private fun preferredWriteType(characteristic: BluetoothGattCharacteristic): Int {
        val props = characteristic.properties
        return if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }
    }

    private fun writeCharacteristic(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        writeType: Int,
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= 33) {
            gatt.writeCharacteristic(characteristic, value, writeType) == 0
        } else {
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            characteristic.value = value
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }
    }

    private fun writeDescriptor(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, value: ByteArray): Boolean {
        return if (Build.VERSION.SDK_INT >= 33) {
            gatt.writeDescriptor(descriptor, value) == 0
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    companion object {
        private const val TAG = "Smart13K"
    }
}
