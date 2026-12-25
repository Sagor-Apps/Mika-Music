package dev.sagor.mika.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class LyricsBaseStyle(val label: String, val description: String) {
    OFF("Off", "Static crisp text with no motion effects"),
    CALM("Calm", "Subtle, relaxed transitions for comfortable reading"),
    DEFAULT("Default", "Balanced motion with smooth active-line emphasis"),
    FULL("Full", "Expressive layered motion with all visual depth effects")
}

@Serializable
enum class LyricsAnimationEffect(
    val label: String,
    val description: String,
    val supportsSimpleLine: Boolean
) {
    LINE_REVEAL(
        label = "Line reveal",
        description = "Smooth entrance transition when the active line changes",
        supportsSimpleLine = true
    ),
    ACCENT_TINT(
        label = "Accent tint",
        description = "Colors the active lyric phrase with your theme or track accent",
        supportsSimpleLine = true
    ),
    GLOW(
        label = "Glow",
        description = "Soft luminous halo behind the active lyric text",
        supportsSimpleLine = true
    ),
    WORD_BUMP(
        label = "Word bump",
        description = "Subtle scale lift on the currently sung word",
        supportsSimpleLine = true
    ),
    SHIMMER(
        label = "Shimmer",
        description = "Moving highlight sheen gliding across the active line",
        supportsSimpleLine = true
    ),
    SOFT_EDGE(
        label = "Soft edge",
        description = "Gentle edge fade around the lyric line boundaries",
        supportsSimpleLine = true
    ),
    FULL_LINE_SWEEP(
        label = "Full line sweep",
        description = "Continuous left-to-right progress sweep across the whole line",
        supportsSimpleLine = true
    ),
    FOCAL_SCALE(
        label = "Focal scale",
        description = "Enlarges the active line relative to surrounding lyrics",
        supportsSimpleLine = false
    ),
    DEPTH_BLUR(
        label = "Depth blur",
        description = "Softens distant inactive lines for visual hierarchy",
        supportsSimpleLine = false
    ),
    SPRING_POP(
        label = "Spring pop",
        description = "Bouncy spring settle when advancing to the next line",
        supportsSimpleLine = false
    ),
    INTERLUDE_DOTS(
        label = "Interlude dots",
        description = "Animated pulsing dots during instrumental breaks",
        supportsSimpleLine = false
    ),
    SEEK_GLIDE(
        label = "Seek glide",
        description = "Smooth scroll glide when lyrics jump or seek",
        supportsSimpleLine = false
    );

    companion object {
        val simpleLineEntries: List<LyricsAnimationEffect> =
            entries.filter { it.supportsSimpleLine }

        val fullViewEntries: List<LyricsAnimationEffect> = entries
    }
}

fun defaultLyricsEffectsFor(
    style: LyricsBaseStyle,
    isSimpleLine: Boolean
): Set<LyricsAnimationEffect> {
    val allowed = if (isSimpleLine) {
        LyricsAnimationEffect.simpleLineEntries.toSet()
    } else {
        LyricsAnimationEffect.fullViewEntries.toSet()
    }
    val raw = when (style) {
        LyricsBaseStyle.OFF -> emptySet()
        LyricsBaseStyle.CALM -> setOf(
            LyricsAnimationEffect.LINE_REVEAL,
            LyricsAnimationEffect.ACCENT_TINT,
            LyricsAnimationEffect.SOFT_EDGE,
            LyricsAnimationEffect.INTERLUDE_DOTS,
            LyricsAnimationEffect.SEEK_GLIDE
        )
        LyricsBaseStyle.DEFAULT -> setOf(
            LyricsAnimationEffect.LINE_REVEAL,
            LyricsAnimationEffect.ACCENT_TINT,
            LyricsAnimationEffect.GLOW,
            LyricsAnimationEffect.SOFT_EDGE,
            LyricsAnimationEffect.FULL_LINE_SWEEP,
            LyricsAnimationEffect.FOCAL_SCALE,
            LyricsAnimationEffect.INTERLUDE_DOTS,
            LyricsAnimationEffect.SEEK_GLIDE
        )
        LyricsBaseStyle.FULL -> LyricsAnimationEffect.entries.toSet()
    }
    return raw.intersect(allowed)
}

@Immutable
@Serializable
data class LyricsViewStyleConfig(
    val baseStyle: LyricsBaseStyle = LyricsBaseStyle.DEFAULT,
    val enabledEffects: Set<LyricsAnimationEffect> = defaultLyricsEffectsFor(
        style = LyricsBaseStyle.DEFAULT,
        isSimpleLine = false
    )
) {
    fun isEffectActive(effect: LyricsAnimationEffect): Boolean =
        baseStyle != LyricsBaseStyle.OFF && effect in enabledEffects

    fun intensityFactor(): Float = when (baseStyle) {
        LyricsBaseStyle.OFF -> 0f
        LyricsBaseStyle.CALM -> 0.55f
        LyricsBaseStyle.DEFAULT -> 0.85f
        LyricsBaseStyle.FULL -> 1.15f
    }

    fun sanitized(isSimpleLine: Boolean): LyricsViewStyleConfig {
        val allowed = if (isSimpleLine) {
            LyricsAnimationEffect.simpleLineEntries.toSet()
        } else {
            LyricsAnimationEffect.fullViewEntries.toSet()
        }
        return copy(enabledEffects = enabledEffects.intersect(allowed))
    }

    fun withBaseStyle(style: LyricsBaseStyle, isSimpleLine: Boolean): LyricsViewStyleConfig =
        LyricsViewStyleConfig(
            baseStyle = style,
            enabledEffects = defaultLyricsEffectsFor(style, isSimpleLine)
        )

    fun withToggledEffect(
        effect: LyricsAnimationEffect,
        enabled: Boolean,
        isSimpleLine: Boolean
    ): LyricsViewStyleConfig {
        val allowed = if (isSimpleLine) {
            LyricsAnimationEffect.simpleLineEntries.toSet()
        } else {
            LyricsAnimationEffect.fullViewEntries.toSet()
        }
        if (effect !in allowed) return this
        val nextEffects = if (enabled) enabledEffects + effect else enabledEffects - effect
        val nextBase = if (enabled && baseStyle == LyricsBaseStyle.OFF) {
            LyricsBaseStyle.CALM
        } else {
            baseStyle
        }
        return copy(
            baseStyle = nextBase,
            enabledEffects = nextEffects.intersect(allowed)
        )
    }
}

@Immutable
@Serializable
data class LyricsCustomizationConfig(
    val simpleLine: LyricsViewStyleConfig = LyricsViewStyleConfig(
        baseStyle = LyricsBaseStyle.DEFAULT,
        enabledEffects = defaultLyricsEffectsFor(LyricsBaseStyle.DEFAULT, isSimpleLine = true)
    ),
    val normalView: LyricsViewStyleConfig = LyricsViewStyleConfig(
        baseStyle = LyricsBaseStyle.DEFAULT,
        enabledEffects = defaultLyricsEffectsFor(LyricsBaseStyle.DEFAULT, isSimpleLine = false)
    ),
    val expandedView: LyricsViewStyleConfig = LyricsViewStyleConfig(
        baseStyle = LyricsBaseStyle.DEFAULT,
        enabledEffects = defaultLyricsEffectsFor(LyricsBaseStyle.DEFAULT, isSimpleLine = false)
    )
) {
    fun sanitized(): LyricsCustomizationConfig = copy(
        simpleLine = simpleLine.sanitized(isSimpleLine = true),
        normalView = normalView.sanitized(isSimpleLine = false),
        expandedView = expandedView.sanitized(isSimpleLine = false)
    )
}
