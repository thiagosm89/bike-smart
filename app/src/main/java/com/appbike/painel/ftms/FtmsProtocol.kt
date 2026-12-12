package com.appbike.painel.ftms

import java.util.UUID

/**
 * Bluetooth Fitness Machine Service (FTMS), o protocolo da MegaGym Smart Advanced 13K.
 *
 * A bike anuncia o serviço 0x1826, notifica velocidade, cadência, potência e carga em
 * Indoor Bike Data (0x2AD2) e recebe o nível de resistência no Control Point (0x2AD9).
 * São 32 marchas magnéticas. No comando, o nível costuma ir em décimos (nível 10 = 100),
 * no formato sint16 da errata FTMS — o mesmo usado por outras bikes de 32 níveis.
 */
object FtmsUuid {
    val service: UUID = uuid16(0x1826)
    val feature: UUID = uuid16(0x2ACC)
    val indoorBikeData: UUID = uuid16(0x2AD2)
    val resistanceRange: UUID = uuid16(0x2AD6)
    val controlPoint: UUID = uuid16(0x2AD9)
    val machineStatus: UUID = uuid16(0x2ADA)
    val cccd: UUID = uuid16(0x2902)

    private fun uuid16(id: Int): UUID =
        UUID.fromString("0000%04x-0000-1000-8000-00805f9b34fb".format(id))
}

const val OP_REQUEST_CONTROL = 0x00
const val OP_SET_RESISTANCE = 0x04
const val OP_START = 0x07
const val OP_STOP = 0x08
const val STOP_PARAM_STOP = 0x01
const val STOP_PARAM_PAUSE = 0x02
const val OP_RESPONSE = 0x80
const val STATUS_TARGET_RESISTANCE_CHANGED = 0x07

const val RESULT_SUCCESS = 0x01
const val RESULT_NOT_SUPPORTED = 0x02
const val RESULT_INVALID = 0x03
const val RESULT_FAILED = 0x04
const val RESULT_CONTROL_NOT_PERMITTED = 0x05

enum class ResistanceCommandFormat(val label: String) {
    TENTHS_SINT16("Décimos FTMS (nível × 10)"),
    LEVEL_UINT8("Nível em 1 byte"),
    LEVEL_SINT16("Nível em 2 bytes"),
}

data class ResistanceRange(
    val minRaw: Int,
    val maxRaw: Int,
    val stepRaw: Int,
    val usesTenths: Boolean,
    val minLevel: Int,
    val maxLevel: Int,
    val stepLevel: Int,
)

data class IndoorBikeSample(
    val speedKmh: Double? = null,
    val cadenceRpm: Double? = null,
    val distanceMeters: Int? = null,
    val resistanceRaw: Double? = null,
    val powerWatts: Int? = null,
    val heartRate: Int? = null,
    val elapsedSeconds: Int? = null,
)

data class ControlResponse(val requestOp: Int, val result: Int)

fun parseResistanceRange(data: ByteArray): ResistanceRange? {
    if (data.size < 6) return null
    val minRaw = s16(data, 0)
    val maxRaw = s16(data, 2)
    val stepRaw = u16(data, 4)
    if (maxRaw <= minRaw || maxRaw <= 0) return null
    // Faixa clássica de 32 níveis: min 10, max 320, passo 10, tudo em décimos.
    val usesTenths = maxRaw >= 50
    val divisor = if (usesTenths) 10.0 else 1.0
    return ResistanceRange(
        minRaw = minRaw,
        maxRaw = maxRaw,
        stepRaw = stepRaw,
        usesTenths = usesTenths,
        minLevel = (minRaw / divisor).toInt().coerceAtLeast(0),
        maxLevel = (maxRaw / divisor).toInt().coerceAtLeast(1),
        stepLevel = (stepRaw / divisor).toInt().coerceAtLeast(1),
    )
}

fun resistanceToLevel(raw: Double, range: ResistanceRange?): Int {
    val maxLevel = range?.maxLevel
    val converted = when {
        range?.usesTenths == true && maxLevel != null && raw > maxLevel + 0.51 -> raw / 10.0
        range == null && raw > 40.0 -> raw / 10.0
        else -> raw
    }
    return converted.toInt().let { truncated ->
        if (converted - truncated >= 0.5) truncated + 1 else truncated
    }.coerceAtLeast(0)
}

fun resistanceFormatsToTry(
    range: ResistanceRange?,
    override: ResistanceCommandFormat?,
): List<ResistanceCommandFormat> {
    if (override != null) return listOf(override)
    return if (range?.usesTenths != false) {
        listOf(
            ResistanceCommandFormat.TENTHS_SINT16,
            ResistanceCommandFormat.LEVEL_UINT8,
            ResistanceCommandFormat.LEVEL_SINT16,
        )
    } else {
        listOf(
            ResistanceCommandFormat.LEVEL_SINT16,
            ResistanceCommandFormat.LEVEL_UINT8,
            ResistanceCommandFormat.TENTHS_SINT16,
        )
    }
}

fun encodeSetResistance(level: Int, format: ResistanceCommandFormat): ByteArray {
    val safe = level.coerceIn(0, 250)
    return when (format) {
        ResistanceCommandFormat.TENTHS_SINT16 -> {
            val tenths = (safe * 10).coerceIn(0, 32767)
            byteArrayOf(OP_SET_RESISTANCE.toByte(), (tenths and 0xFF).toByte(), (tenths shr 8 and 0xFF).toByte())
        }
        ResistanceCommandFormat.LEVEL_SINT16 ->
            byteArrayOf(OP_SET_RESISTANCE.toByte(), (safe and 0xFF).toByte(), (safe shr 8 and 0xFF).toByte())
        ResistanceCommandFormat.LEVEL_UINT8 ->
            byteArrayOf(OP_SET_RESISTANCE.toByte(), (safe and 0xFF).toByte())
    }
}

/**
 * Aviso da bike quando a marcha muda nela, inclusive pelas borboletas do guidão.
 * O opcode 0x07 traz o novo nível: 1 byte cru, ou 2 bytes em décimos.
 */
fun parseTargetResistance(data: ByteArray): Double? {
    if (data.isEmpty() || (data[0].toInt() and 0xFF) != STATUS_TARGET_RESISTANCE_CHANGED) return null
    return when {
        data.size >= 3 -> s16(data, 1).toDouble()
        data.size >= 2 -> (data[1].toInt() and 0xFF).toDouble()
        else -> null
    }
}

fun parseControlResponse(data: ByteArray): ControlResponse? {
    if (data.size < 3) return null
    if ((data[0].toInt() and 0xFF) != OP_RESPONSE) return null
    return ControlResponse(data[1].toInt() and 0xFF, data[2].toInt() and 0xFF)
}

fun parseIndoorBikeData(data: ByteArray): IndoorBikeSample? {
    if (data.size < 2) return null
    val flags = u16(data, 0)
    var index = 2
    var speed: Double? = null
    var cadence: Double? = null
    var distance: Int? = null
    var resistance: Double? = null
    var power: Int? = null
    var heartRate: Int? = null
    var elapsed: Int? = null

    fun take(size: Int): Boolean = index + size <= data.size

    // Bit 0 invertido: 0 significa que a velocidade instantânea está no pacote.
    if (flags and 0x0001 == 0 && take(2)) {
        val raw = u16(data, index)
        if (raw != 0xFFFF) speed = raw / 100.0
        index += 2
    }
    if (flags and 0x0002 != 0 && take(2)) index += 2
    if (flags and 0x0004 != 0 && take(2)) {
        val raw = u16(data, index)
        if (raw != 0xFFFF) cadence = raw / 2.0
        index += 2
    }
    if (flags and 0x0008 != 0 && take(2)) index += 2
    if (flags and 0x0010 != 0 && take(3)) {
        distance = u24(data, index)
        index += 3
    }
    if (flags and 0x0020 != 0) {
        val width = resistanceWidth(flags, data.size - index)
        if (width == 2 && take(2)) {
            val raw = s16(data, index)
            if (raw != 0x7FFF) resistance = raw.toDouble()
            index += 2
        } else if (width == 1 && take(1)) {
            resistance = (data[index].toInt() and 0xFF).toDouble()
            index += 1
        }
    }
    if (flags and 0x0040 != 0 && take(2)) {
        power = s16(data, index)
        index += 2
    }
    if (flags and 0x0080 != 0 && take(2)) index += 2
    if (flags and 0x0100 != 0 && take(5)) index += 5
    if (flags and 0x0200 != 0 && take(1)) {
        val bpm = data[index].toInt() and 0xFF
        if (bpm in 1..240) heartRate = bpm
        index += 1
    }
    if (flags and 0x0400 != 0 && take(1)) index += 1
    if (flags and 0x0800 != 0 && take(2)) {
        elapsed = u16(data, index)
        index += 2
    }
    return IndoorBikeSample(
        speedKmh = speed,
        cadenceRpm = cadence,
        distanceMeters = distance,
        resistanceRaw = resistance,
        powerWatts = power,
        heartRate = heartRate,
        elapsedSeconds = elapsed,
    )
}

/**
 * O campo de carga já foi publicado como sint16 e como uint8. A largura certa é a que
 * fecha a conta com o restante do pacote (potência, energia, FC, tempo).
 */
internal fun resistanceWidth(flags: Int, available: Int): Int {
    val tail = tailAfterResistance(flags)
    val remainderAsInt16 = available - 2 - tail
    val remainderAsUint8 = available - 1 - tail
    return when {
        remainderAsInt16 == 0 -> 2
        remainderAsUint8 == 0 -> 1
        remainderAsInt16 > 0 && remainderAsUint8 > 0 -> 2
        remainderAsInt16 >= 0 -> 2
        remainderAsUint8 >= 0 -> 1
        else -> 0
    }
}

private fun tailAfterResistance(flags: Int): Int {
    var size = 0
    if (flags and 0x0040 != 0) size += 2
    if (flags and 0x0080 != 0) size += 2
    if (flags and 0x0100 != 0) size += 5
    if (flags and 0x0200 != 0) size += 1
    if (flags and 0x0400 != 0) size += 1
    if (flags and 0x0800 != 0) size += 2
    if (flags and 0x1000 != 0) size += 2
    return size
}

fun ByteArray.toHex(): String = joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }

private fun u16(data: ByteArray, offset: Int): Int =
    (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)

private fun s16(data: ByteArray, offset: Int): Int {
    val value = u16(data, offset)
    return if (value and 0x8000 != 0) value - 0x10000 else value
}

private fun u24(data: ByteArray, offset: Int): Int =
    (data[offset].toInt() and 0xFF) or
        ((data[offset + 1].toInt() and 0xFF) shl 8) or
        ((data[offset + 2].toInt() and 0xFF) shl 16)
