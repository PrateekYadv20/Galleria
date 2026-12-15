package com.prateek.galleria.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "App Font → Select font file": the picked TTF/OTF is copied into the app's own storage (the
 * picker's permission doesn't last), checked to really be a font, and used for every text style.
 */
object CustomFonts {
    /** A font copied in by [import]: its file in the app's font folder and its name as picked. */
    data class Imported(val file: String, val name: String)

    private fun folder(context: Context) = File(context.filesDir, "fonts")

    /** The imported font [file] (a name returned by [import]) if it is still there. */
    fun file(context: Context, file: String): File? =
        file.takeIf { it.isNotEmpty() }?.let { File(folder(context), it) }?.takeIf { it.isFile }

    /**
     * Copies the font at [uri] in; null when it can't be read or isn't a font. Every import gets a
     * new file name, so the theme never keeps showing a font cached under the old one, and older
     * imports are removed.
     */
    suspend fun import(context: Context, uri: Uri): Imported? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Font"
        val dir = folder(context).apply { mkdirs() }
        val extension = name.substringAfterLast('.', "ttf").lowercase().takeIf { it == "otf" } ?: "ttf"
        val target = File(dir, "custom-${System.currentTimeMillis()}.$extension")
        val copied = runCatching {
            resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } != null
        }.getOrDefault(false)
        // Android hands back its default typeface for a file it can't read as a font.
        val font = if (copied) runCatching { Typeface.createFromFile(target) }.getOrNull() else null
        if (font == null || font == Typeface.DEFAULT) {
            target.delete()
            return@withContext null
        }
        dir.listFiles()?.filter { it != target }?.forEach { it.delete() }
        Imported(target.name, name.substringBeforeLast('.'))
    }

    /** Material's type scale (with Galleria's 22sp dialog titles) set in the font at [file]. */
    fun typography(file: File, base: Typography): Typography {
        val family = FontFamily(Font(file))
        fun TextStyle.custom() = copy(fontFamily = family)
        return Typography(
            displayLarge = base.displayLarge.custom(),
            displayMedium = base.displayMedium.custom(),
            displaySmall = base.displaySmall.custom(),
            headlineLarge = base.headlineLarge.custom(),
            headlineMedium = base.headlineMedium.custom(),
            headlineSmall = base.headlineSmall.custom(),
            titleLarge = base.titleLarge.custom(),
            titleMedium = base.titleMedium.custom(),
            titleSmall = base.titleSmall.custom(),
            bodyLarge = base.bodyLarge.custom(),
            bodyMedium = base.bodyMedium.custom(),
            bodySmall = base.bodySmall.custom(),
            labelLarge = base.labelLarge.custom(),
            labelMedium = base.labelMedium.custom(),
            labelSmall = base.labelSmall.custom(),
        )
    }
}
