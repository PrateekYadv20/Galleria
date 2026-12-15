package com.prateek.galleria

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import com.prateek.galleria.ui.player.audioLabel
import com.prateek.galleria.ui.player.subtitleLabel
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TrackLabelsTest {

    @Before
    fun english() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun `audio tracks read as language over codec and channels`() {
        val trueHd = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_TRUEHD).setLanguage("eng").setChannelCount(8).build()
        assertEquals("English" to "TrueHD · 7.1", audioLabel(trueHd, 1))
        val commentary = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AC3).setLanguage("en").setLabel("Commentary").setChannelCount(2).build()
        assertEquals("Commentary" to "English · Dolby Digital · Stereo", audioLabel(commentary, 2))
        val unnamed = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_DTS_HD).setLanguage(C.LANGUAGE_UNDETERMINED).setChannelCount(6).build()
        assertEquals("Track 3" to "DTS-HD · 5.1", audioLabel(unnamed, 3))
    }

    @Test
    fun `subtitles read as language over format, forced ones marked`() {
        // Subtitles parsed while the file opens keep their original format in codecs.
        val srt = Format.Builder()
            .setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES)
            .setCodecs(MimeTypes.APPLICATION_SUBRIP)
            .setLanguage("fr")
            .build()
        assertEquals("French" to "SRT", subtitleLabel(srt, 1))
        val forced = Format.Builder()
            .setSampleMimeType(MimeTypes.APPLICATION_PGS)
            .setLanguage("eng")
            .setSelectionFlags(C.SELECTION_FLAG_FORCED)
            .build()
        assertEquals("English" to "PGS · Forced", subtitleLabel(forced, 2))
    }
}
