package com.appbike.painel.ftms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtmsProtocolTest {
    @Test
    fun readsSpeedCadenceAndPower() {
        val packet = byteArrayOf(
            0x44, 0x00,
            0xC4.toByte(), 0x09,
            0xB4.toByte(), 0x00,
            0xC8.toByte(), 0x00,
        )
        val sample = parseIndoorBikeData(packet)!!
        assertEquals(25.0, sample.speedKmh!!, 0.001)
        assertEquals(90.0, sample.cadenceRpm!!, 0.001)
        assertEquals(200, sample.powerWatts)
        assertNull(sample.resistanceRaw)
    }

    @Test
    fun readsResistanceAsTwoBytesWhenThePacketCloses() {
        val packet = byteArrayOf(
            0x20, 0x00,
            0xE8.toByte(), 0x03,
            0x0C, 0x00,
        )
        val sample = parseIndoorBikeData(packet)!!
        assertEquals(10.0, sample.speedKmh!!, 0.001)
        assertEquals(12.0, sample.resistanceRaw!!, 0.001)
    }

    @Test
    fun readsResistanceAsOneByteWhenPowerFollows() {
        val packet = byteArrayOf(
            0x60, 0x00,
            0xE8.toByte(), 0x03,
            0x0C,
            0x2C, 0x01,
        )
        val sample = parseIndoorBikeData(packet)!!
        assertEquals(12.0, sample.resistanceRaw!!, 0.001)
        assertEquals(300, sample.powerWatts)
    }

    @Test
    fun skipsSpeedWhenMoreDataBitIsSet() {
        val packet = byteArrayOf(0x05, 0x00, 0xB4.toByte(), 0x00)
        val sample = parseIndoorBikeData(packet)!!
        assertNull(sample.speedKmh)
        assertEquals(90.0, sample.cadenceRpm!!, 0.001)
    }

    @Test
    fun readsDistance() {
        val packet = byteArrayOf(
            0x10, 0x00,
            0xE8.toByte(), 0x03,
            0x39, 0x30, 0x00,
        )
        val sample = parseIndoorBikeData(packet)!!
        assertEquals(12345, sample.distanceMeters)
    }

    @Test
    fun decodesThirtyTwoLevelRangeInTenths() {
        val range = parseResistanceRange(byteArrayOf(0x0A, 0x00, 0x40, 0x01, 0x0A, 0x00))!!
        assertTrue(range.usesTenths)
        assertEquals(1, range.minLevel)
        assertEquals(32, range.maxLevel)
        assertEquals(1, range.stepLevel)
    }

    @Test
    fun convertsReportedResistanceIntoALevel() {
        val range = parseResistanceRange(byteArrayOf(0x0A, 0x00, 0x40, 0x01, 0x0A, 0x00))!!
        assertEquals(18, resistanceToLevel(18.0, range))
        assertEquals(18, resistanceToLevel(180.0, range))
        assertEquals(18, resistanceToLevel(18.0, null))
        assertEquals(18, resistanceToLevel(180.0, null))
    }

    @Test
    fun encodesTargetResistanceTheWayA32LevelBikeExpects() {
        assertEquals(
            byteArrayOf(0x04, 0x64, 0x00).toList(),
            encodeSetResistance(10, ResistanceCommandFormat.TENTHS_SINT16).toList(),
        )
        assertEquals(
            byteArrayOf(0x04, 0x40, 0x01).toList(),
            encodeSetResistance(32, ResistanceCommandFormat.TENTHS_SINT16).toList(),
        )
        assertEquals(
            byteArrayOf(0x04, 0x08).toList(),
            encodeSetResistance(8, ResistanceCommandFormat.LEVEL_UINT8).toList(),
        )
    }

    @Test
    fun triesTenthsFirstForThisBike() {
        val range = parseResistanceRange(byteArrayOf(0x0A, 0x00, 0x40, 0x01, 0x0A, 0x00))
        val formats = resistanceFormatsToTry(range, null)
        assertEquals(ResistanceCommandFormat.TENTHS_SINT16, formats.first())
        assertEquals(
            listOf(ResistanceCommandFormat.LEVEL_UINT8),
            resistanceFormatsToTry(range, ResistanceCommandFormat.LEVEL_UINT8),
        )
    }

    @Test
    fun readsResistanceChangedOnTheBikeShifter() {
        assertEquals(12.0, parseTargetResistance(byteArrayOf(0x07, 0x0C))!!, 0.001)
        val range = parseResistanceRange(byteArrayOf(0x0A, 0x00, 0x40, 0x01, 0x0A, 0x00))!!
        val raw = parseTargetResistance(byteArrayOf(0x07, 0x40, 0x01))!!
        assertEquals(32, resistanceToLevel(raw, range))
        assertNull(parseTargetResistance(byteArrayOf(0x04)))
    }

    @Test
    fun readsControlPointSuccess() {
        val response = parseControlResponse(byteArrayOf(0x80.toByte(), 0x04, 0x01))!!
        assertEquals(0x04, response.requestOp)
        assertEquals(0x01, response.result)
    }
}
