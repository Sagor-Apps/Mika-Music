package dev.sagor.mika

import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.CustomEqPreset
import dev.sagor.mika.model.EqBiquadMath
import dev.sagor.mika.model.EqChannelTarget
import dev.sagor.mika.model.EqFilterType
import dev.sagor.mika.model.ParametricEqBand
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.components.MikaVolumeBoostMath
import dev.sagor.mika.ui.screens.settings.buildSettingsHubRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MikaPart2BatchFixesUnitTest {

    @Test
    fun `default font and app icon scales are 0_90`() {
        val settings = AppSettings()
        assertEquals(0.90f, settings.fontScale, 0.0001f)
        assertEquals(0.90f, settings.appIconScale, 0.0001f)
    }

    @Test
    fun `settings registry is unified with 4 top shortcuts`() {
        val registry = buildSettingsHubRegistry(
            settings = AppSettings(),
            cacheSizeBytes = 0L,
            cacheBreakdown = CacheBreakdown(),
            isCacheLoading = false
        )
        assertEquals(
            listOf("Widget", "Statistics", "About", "Backup"),
            registry.shortcuts.map { it.title }
        )
        assertTrue(registry.unifiedGroup.isNotEmpty())
        assertTrue(registry.unifiedGroup.none { it.title in listOf("Widget", "Statistics", "About", "Backup") })
    }

    @Test
    fun `removed stats sections are absent from StatsSectionId`() {
        val names = StatsSectionId.entries.map { it.name }.toSet()
        assertTrue("OBSESSION" !in names)
        assertTrue("DISCOVERIES" !in names)
        assertTrue("COMPLETED_ALBUMS" !in names)
    }

    @Test
    fun `volume boost math maps 0 to 100 system and 101 to 200 preamp dB`() {
        assertEquals(0, MikaVolumeBoostMath.volumePctToSystemVolume(0, 15))
        assertEquals(15, MikaVolumeBoostMath.volumePctToSystemVolume(100, 15))
        assertEquals(15, MikaVolumeBoostMath.volumePctToSystemVolume(160, 15))
        assertEquals(0f, MikaVolumeBoostMath.volumePctToBoostPreAmpDb(100), 0.001f)
        assertEquals(6f, MikaVolumeBoostMath.volumePctToBoostPreAmpDb(150), 0.001f)
        assertEquals(12f, MikaVolumeBoostMath.volumePctToBoostPreAmpDb(200), 0.001f)
        assertEquals(150, MikaVolumeBoostMath.computeVolumePct(15, 15, true, 6f))
        assertEquals(53, MikaVolumeBoostMath.computeVolumePct(8, 15, false, 0f))
    }

    @Test
    fun `parametric eq biquad math evaluates peak, auto preamp, channel split, and json roundtrip`() {
        val peakBand = ParametricEqBand(
            id = 0,
            freqHz = 1000f,
            gainDb = 6f,
            q = 1.2f,
            filterType = EqFilterType.PEAK,
            channel = EqChannelTarget.LEFT
        )
        val atCenter = EqBiquadMath.bandMagnitudeDb(peakBand, 1000f)
        assertEquals(6f, atCenter, 0.35f)

        val leftResp = EqBiquadMath.combinedResponseDb(listOf(peakBand), 1000f, 0f, EqChannelTarget.LEFT)
        val rightResp = EqBiquadMath.combinedResponseDb(listOf(peakBand), 1000f, 0f, EqChannelTarget.RIGHT)
        assertTrue(leftResp > 5f)
        assertEquals(0f, rightResp, 0.05f)

        val autoPreamp = EqBiquadMath.computeAutoPreampDb(listOf(peakBand))
        assertTrue(autoPreamp < -5f && autoPreamp >= -7f)

        val templates = EqBiquadMath.studioTemplates()
        assertTrue(templates.size >= 8)

        val preset = CustomEqPreset(
            name = "Test Studio",
            bands = listOf(peakBand),
            preampDb = -2.5f,
            autoPreamp = false,
            limiterEnabled = true
        )
        val json = EqBiquadMath.encodePresetJson(preset)
        val decoded = EqBiquadMath.decodePresetJson(json)
        assertNotNull(decoded)
        assertEquals("Test Studio", decoded!!.name)
        assertEquals(1, decoded.bands.size)
        assertEquals(EqChannelTarget.LEFT, decoded.bands.first().channel)
        assertEquals(-2.5f, decoded.preampDb, 0.01f)
        assertNull(EqBiquadMath.decodePresetJson("{not valid json"))
    }
}
