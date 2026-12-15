package com.prateek.galleria.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.SubtitleView
import com.prateek.galleria.ui.theme.accentOnDark
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMode
import java.util.Locale

/** The video player's panels from its ⋮ menu. */
enum class PlayerPanel { AUDIO, SUBTITLES, DECODER, INFO }

/** "Auto" in the audio and subtitle choices (the video's own pick); "Off" for subtitles. */
const val TRACK_AUTO = -1
const val TRACK_OFF = -2

/** One audio or subtitle track of the video, named for the panels. */
class TrackOption(
    val group: Tracks.Group,
    val index: Int,
    val title: String,
    val detail: String,
    /** The phone (or FFmpeg) can play it. */
    val supported: Boolean,
)

/** The video's tracks of [type] (C.TRACK_TYPE_AUDIO or C.TRACK_TYPE_TEXT), in its own order. */
fun trackOptions(tracks: Tracks, type: Int): List<TrackOption> {
    val options = ArrayList<TrackOption>()
    tracks.groups.filter { it.type == type }.forEach { group ->
        for (i in 0 until group.length) {
            val format = group.getTrackFormat(i)
            val number = options.size + 1
            val (title, detail) = if (type == C.TRACK_TYPE_AUDIO) audioLabel(format, number) else subtitleLabel(format, number)
            options += TrackOption(group, i, title, detail, group.isTrackSupported(i))
        }
    }
    return options
}

/** "English" over "TrueHD · 7.1" (a track's own name, if it has one, comes first). */
fun audioLabel(format: Format, number: Int): Pair<String, String> {
    val language = languageName(format.language)
    val label = format.label?.takeIf { it.isNotBlank() }
    val title = label ?: language ?: "Track $number"
    val detail = listOfNotNull(
        language.takeIf { label != null },
        audioCodecName(format.sampleMimeType),
        channelsLabel(format.channelCount),
    ).joinToString(" · ")
    return title to detail
}

/** "English" over "SRT · Forced". */
@OptIn(UnstableApi::class)
fun subtitleLabel(format: Format, number: Int): Pair<String, String> {
    val language = languageName(format.language)
    val label = format.label?.takeIf { it.isNotBlank() }
    val title = label ?: language ?: "Subtitles $number"
    // Subtitles read while the file is opened report their original format in codecs.
    val mime = if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs else format.sampleMimeType
    val detail = listOfNotNull(
        language.takeIf { label != null },
        subtitleFormatName(mime),
        "Forced".takeIf { format.selectionFlags and C.SELECTION_FLAG_FORCED != 0 },
    ).joinToString(" · ")
    return title to detail
}

/** "English" for "en" or "eng"; null when unknown ("und"). */
fun languageName(code: String?): String? {
    if (code.isNullOrBlank() || code == C.LANGUAGE_UNDETERMINED) return null
    val name = Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault())
    return name.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
        ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        ?: code
}

@OptIn(UnstableApi::class)
fun audioCodecName(mime: String?): String? = when (mime) {
    null -> null
    MimeTypes.AUDIO_TRUEHD -> "TrueHD"
    MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital Plus Atmos"
    MimeTypes.AUDIO_E_AC3 -> "Dolby Digital Plus"
    MimeTypes.AUDIO_AC3 -> "Dolby Digital"
    MimeTypes.AUDIO_AC4 -> "Dolby AC-4"
    MimeTypes.AUDIO_DTS -> "DTS"
    MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
    MimeTypes.AUDIO_DTS_EXPRESS -> "DTS Express"
    MimeTypes.AUDIO_DTS_X -> "DTS:X"
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_MPEG -> "MP3"
    MimeTypes.AUDIO_MPEG_L2 -> "MP2"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_ALAC -> "ALAC"
    MimeTypes.AUDIO_RAW -> "PCM"
    MimeTypes.AUDIO_AMR_NB, MimeTypes.AUDIO_AMR_WB -> "AMR"
    else -> mime.substringAfter('/').uppercase(Locale.ROOT)
}

fun subtitleFormatName(mime: String?): String? = when (mime) {
    null -> null
    MimeTypes.APPLICATION_SUBRIP -> "SRT"
    MimeTypes.TEXT_SSA -> "ASS"
    MimeTypes.TEXT_VTT -> "WebVTT"
    MimeTypes.APPLICATION_PGS -> "PGS"
    MimeTypes.APPLICATION_VOBSUB -> "VobSub"
    MimeTypes.APPLICATION_DVBSUBS -> "DVB"
    MimeTypes.APPLICATION_TTML -> "TTML"
    MimeTypes.APPLICATION_TX3G -> "TX3G"
    MimeTypes.APPLICATION_CEA608, MimeTypes.APPLICATION_CEA708 -> "Closed captions"
    else -> mime.substringAfter('/').removePrefix("x-").uppercase(Locale.ROOT)
}

fun channelsLabel(count: Int): String? = when {
    count == Format.NO_VALUE || count <= 0 -> null
    count == 1 -> "Mono"
    count == 2 -> "Stereo"
    count == 6 -> "5.1"
    count == 8 -> "7.1"
    else -> "$count channels"
}

/** The video decoder choices, with what each means. */
val VideoDecoderChoices: List<Triple<DecoderMode, String, String>> = listOf(
    Triple(DecoderMode.AUTO, "Auto", "Chooses Best on its own according to the video requirements"),
    Triple(DecoderMode.HARDWARE, "Hardware", "Device's Own Chip - Smoothest and Lightest on Processor and Battery"),
    Triple(DecoderMode.SOFTWARE, "Software", "Device's Own Software Decoders - Uses more Processor and Battery"),
    Triple(DecoderMode.FFMPEG, "FFmpeg", "Galleria's Inbuilt decoders - Heaviest on Processor but makes any video format run"),
)

/** The audio decoder choices. */
val AudioDecoderChoices: List<Triple<DecoderMode, String, String>> = listOf(
    Triple(DecoderMode.AUTO, "Auto", "Chooses Best decoder for the video"),
    Triple(DecoderMode.FFMPEG, "FFmpeg", "FFmpeg's decoders for everything"),
)

private val PanelShape = RoundedCornerShape(16.dp)
private val PanelEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Sideways: a column down the right side of the screen. */
private val SidePanelWidth = 340.dp

/** Upright: under the ⋮ button, like its menu. */
private val TopPanelWidth = 300.dp

/**
 * A glass panel on the right of the screen, where the ⋮ menu opens: sideways a column down the
 * right side, upright at the top right. Slides in from the right; a tap outside or back closes it.
 */
@Composable
fun BoxScope.SidePanel(
    visible: Boolean,
    sideways: Boolean,
    hazeSource: HazeState,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    if (visible) {
        Box(
            Modifier
                .matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + slideInHorizontally(tween(260, easing = PanelEasing)) { it / 3 },
        exit = fadeOut(tween(130)) + slideOutHorizontally(tween(180)) { it / 3 },
        modifier = Modifier
            .align(if (sideways) Alignment.CenterEnd else Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
            .padding(8.dp),
    ) {
        Column(
            Modifier
                .width(if (sideways) SidePanelWidth else TopPanelWidth)
                .then(if (sideways) Modifier.fillMaxHeight() else Modifier.heightIn(max = 560.dp))
                .clip(PanelShape)
                .hazeBlur(HazeInput.Sources(hazeSource), HazeMaterials.thin(Color.Black), HazePerformanceMode.Balanced)
                .border(1.dp, Color.White.copy(alpha = 0.1f), PanelShape)
                // Swallows taps on the panel so they don't close it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(vertical = 10.dp),
            content = content,
        )
    }
}

@Composable
fun PanelTitle(text: String) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 6.dp),
    )
}

@Composable
fun PanelSection(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.6f),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 2.dp),
    )
}

@Composable
fun PanelNote(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.6f),
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
    )
}

/** A choice: a round mark (filled when chosen), its name, and a line about it. */
@Composable
fun PanelOption(title: String, detail: String?, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val alpha = if (enabled) 1f else 0.4f
    // The panel is always dark glass: a near-black accent turns white on it.
    val accent = MaterialTheme.colorScheme.accentOnDark
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .border(2.dp, if (selected) accent else Color.White.copy(alpha = 0.6f * alpha), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(10.dp).background(accent, CircleShape))
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text(title, color = Color.White.copy(alpha = alpha), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            if (!detail.isNullOrEmpty()) {
                Text(detail, color = Color.White.copy(alpha = 0.6f * alpha), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Audio: the track (Auto, or one of the video's), and the decoder that plays it. */
@Composable
fun AudioPanelContent(
    tracks: List<TrackOption>,
    pick: Int,
    onPick: (Int) -> Unit,
    decoder: DecoderMode,
    onDecoder: (DecoderMode) -> Unit,
    decoderInUse: String?,
) {
    PanelTitle("Audio")
    PanelSection("Track")
    if (tracks.isEmpty()) {
        PanelNote("This video has no sound")
    } else {
        PanelOption("Auto", "Video's Main Track", pick == TRACK_AUTO) { onPick(TRACK_AUTO) }
        tracks.forEachIndexed { i, track ->
            val detail = if (track.supported) track.detail else listOf(track.detail, "Can't be played").filter { it.isNotEmpty() }.joinToString(" · ")
            PanelOption(track.title, detail, pick == i, enabled = track.supported) { onPick(i) }
        }
    }
    PanelSection("Decoder")
    AudioDecoderChoices.forEach { (mode, name, about) ->
        PanelOption(name, about, decoder == mode) { onDecoder(mode) }
    }
    decoderInUse?.let { PanelNote("Playing with $it") }
}

/** Subtitles: off, the video's own pick, or one of its subtitles. */
@Composable
fun SubtitlesPanelContent(tracks: List<TrackOption>, pick: Int, onPick: (Int) -> Unit) {
    PanelTitle("Subtitles")
    PanelOption("Off", "No subtitles", pick == TRACK_OFF) { onPick(TRACK_OFF) }
    PanelOption("Auto", "Video's default embedded or forced Subtitles", pick == TRACK_AUTO) { onPick(TRACK_AUTO) }
    if (tracks.isEmpty()) {
        PanelNote("This video has no subtitles of its own")
    } else {
        PanelSection("In this video")
        tracks.forEachIndexed { i, track ->
            PanelOption(track.title, track.detail, pick == i, enabled = track.supported) { onPick(i) }
        }
    }
}

/** Decoder: which kind of decoder plays the picture. */
@Composable
fun DecoderPanelContent(decoder: DecoderMode, onDecoder: (DecoderMode) -> Unit, decoderInUse: String?, fellBack: Boolean) {
    PanelTitle("Video decoder")
    VideoDecoderChoices.forEach { (mode, name, about) ->
        PanelOption(name, about, decoder == mode) { onDecoder(mode) }
    }
    decoderInUse?.let { PanelNote("Playing with $it") }
    if (fellBack) PanelNote("The phone's decoder couldn't play this video, so Auto moved on to FFmpeg.")
}

/**
 * The video's subtitles, drawn by Media3's SubtitleView in the phone's caption style (Settings ›
 * Accessibility › Captions). [lifted] raises them clear of the controls.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerSubtitles(player: ExoPlayer, lifted: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val view = remember(context) {
        SubtitleView(context).apply {
            setUserDefaultStyle()
            setUserDefaultTextSize()
        }
    }
    DisposableEffect(player, view) {
        view.setCues(player.currentCues.cues)
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                view.setCues(cueGroup.cues)
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    AndroidView(
        factory = { view },
        update = { it.setBottomPaddingFraction(if (lifted) LIFTED_SUBTITLES else SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION) },
        modifier = modifier,
    )
}

/** How far up the screen subtitles sit while the controls show. */
private const val LIFTED_SUBTITLES = 0.24f
