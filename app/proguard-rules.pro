# Navigation routes and MediaSource are serialized with kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class com.prateek.galleria.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# NextLib's FFmpeg decoders: its native code finds these classes, methods and fields by name
# (FfmpegAudioDecoder.growOutputBuffer is only ever called from there), so R8 must leave them be.
-keep, includedescriptorclasses class io.github.anilbeesetti.nextlib.media3ext.ffdecoder.** { *; }
-keep class androidx.media3.decoder.SimpleDecoderOutputBuffer { *; }
-keep class androidx.media3.decoder.VideoDecoderOutputBuffer { *; }
