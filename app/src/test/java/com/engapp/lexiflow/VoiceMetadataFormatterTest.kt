package com.engapp.lexiflow

import android.speech.tts.Voice
import com.engapp.lexiflow.domain.VoiceGender
import com.engapp.lexiflow.domain.VoiceMetadataFormatter
import com.engapp.lexiflow.ui.i18n.AppLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceMetadataFormatterTest {

    @Test
    fun knownGoogleUkUsPlVoices_resolveFriendlyNamesGenderAndQuality() {
        val emma = VoiceMetadataFormatter.describeVoice(
            rawName = "en-gb-x-gba-local",
            quality = Voice.QUALITY_VERY_HIGH,
            isNetworkRequired = false,
            accent = "UK",
            index = 0
        )
        assertEquals("♀ Emma (HD, Offline)", emma.label)
        assertEquals("♀ Emma", emma.displayName)
        assertEquals("HD · Offline · żeński", emma.subtitle(AppLang.PL))
        assertEquals("HD · Offline · female", emma.subtitle(AppLang.EN))
        assertEquals(VoiceGender.FEMALE, emma.gender)
        assertEquals("HD", emma.qualityLabel)
        assertTrue(emma.isOffline)
        assertEquals("UK", emma.accent)

        val oliver = VoiceMetadataFormatter.describeVoice(
            rawName = "en-gb-x-gbb-network",
            quality = Voice.QUALITY_HIGH,
            isNetworkRequired = true,
            accent = "UK",
            index = 1
        )
        assertEquals("♀ Oliver (High, Online)".replace("♀", "♂"), oliver.label)
        assertEquals("♂ Oliver", oliver.displayName)
        assertEquals("Wysoka · Online · męski", oliver.subtitle(AppLang.PL))
        assertEquals("High · Online · male", oliver.subtitle(AppLang.EN))
        assertEquals(VoiceGender.MALE, oliver.gender)
        assertFalse(oliver.isOffline)

        val liam = VoiceMetadataFormatter.describeVoice(
            rawName = "en-us-x-tpd-local",
            quality = Voice.QUALITY_VERY_HIGH,
            isNetworkRequired = false,
            accent = "US",
            index = 0
        )
        assertEquals("♂ Liam (HD, Offline)", liam.label)
        assertEquals("US", liam.accent)

        val anna = VoiceMetadataFormatter.describeVoice(
            rawName = "pl-pl-x-oda-local",
            quality = Voice.QUALITY_HIGH,
            isNetworkRequired = false,
            accent = "PL",
            index = 0
        )
        assertEquals("♀ Anna (High, Offline)", anna.label)
        assertEquals("PL", anna.accent)
    }

    @Test
    fun unknownVoices_useHeuristicsAndFallbackPrefix() {
        val fem = VoiceMetadataFormatter.describeVoice(
            rawName = "samsung-en-gb-female-1",
            quality = Voice.QUALITY_NORMAL,
            isNetworkRequired = false,
            accent = "UK",
            index = 2
        )
        assertEquals("♀ UK Voice 3 (Std, Offline)", fem.label)
        assertEquals(VoiceGender.FEMALE, fem.gender)

        val unk = VoiceMetadataFormatter.describeVoice(
            rawName = "custom-voice-xyz",
            quality = Voice.QUALITY_HIGH,
            isNetworkRequired = true,
            accent = "US",
            index = 0
        )
        assertEquals("US Voice 1 (High, Online)", unk.label)
        assertEquals("US Voice 1", unk.displayName)
        assertEquals("Głos US 1", unk.localizedDisplayName(AppLang.PL))
        assertEquals("US Voice 1", unk.localizedDisplayName(AppLang.EN))
        assertEquals("Wysoka · Online", unk.subtitle(AppLang.PL))
        assertEquals("High · Online", unk.subtitle(AppLang.EN))
        assertEquals(VoiceGender.UNKNOWN, unk.gender)
    }

    @Test
    fun engineLabelsAndSamsungDetection() {
        assertEquals("Google Speech", VoiceMetadataFormatter.formatEngineLabel("com.google.android.tts"))
        assertEquals("Samsung TTS", VoiceMetadataFormatter.formatEngineLabel("com.samsung.SMT"))
        assertEquals("System TTS", VoiceMetadataFormatter.formatEngineLabel(null))
        assertEquals("Systemowy TTS", VoiceMetadataFormatter.formatEngineLabel(null, AppLang.PL))
        assertTrue(VoiceMetadataFormatter.isSamsungEngine("com.samsung.SMT"))
        assertFalse(VoiceMetadataFormatter.isSamsungEngine("com.google.android.tts"))
    }
}
