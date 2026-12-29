package dev.sagor.mika.ui.theme

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AccentPalette
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.ThemeMode

@Immutable
data class MikaExtendedColors(
    val isDark: Boolean,
    val usePitchBlack: Boolean,
    val accent: Color,
    val accentSecondary: Color,
    val surfaceDeep: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val gradientStyle: GradientStyle,
    val applyGradientToMiniPlayer: Boolean,
    val applyGradientToFullPlayer: Boolean,
    val applyGradientToSurfaces: Boolean,
    val applyColorOnApp: Boolean = true,
    val applyColorOnPlayer: Boolean = true,
    val playerAccent: Color = accent,
    val playerAccentSecondary: Color = accentSecondary,
    val cornerRadiusDp: Int = 12,
    val actionDialogSurface: Color = MikaCharcoalElevated,
    val actionDialogBorder: Color = MikaOutlineDark
) {
    fun surfaceBrush(
        baseColor: Color = surfaceCard,
        overrideStart: Color? = null,
        overrideEnd: Color? = null,
        alphaScale: Float = 1f
    ): Brush {
        val rawS = overrideStart ?: gradientStart
        val rawE = overrideEnd ?: gradientEnd
        // Never allow translucent override colors to drag an opaque baseColor toward transparency.
        val s = if (rawS.alpha < 1f && baseColor.alpha >= 1f) lerp(baseColor, rawS.copy(alpha = 1f), rawS.alpha) else rawS
        val e = if (rawE.alpha < 1f && baseColor.alpha >= 1f) lerp(baseColor, rawE.copy(alpha = 1f), rawE.alpha) else rawE
        return when (gradientStyle) {
            GradientStyle.NONE -> Brush.linearGradient(listOf(baseColor, baseColor))
            GradientStyle.SUBTLE_LINEAR -> Brush.linearGradient(
                colors = listOf(
                    lerp(baseColor, s, 0.56f * alphaScale),
                    lerp(baseColor, e, 0.46f * alphaScale)
                ),
                start = Offset.Zero,
                end = Offset(1000f, 900f)
            )
            GradientStyle.AURORA_DUAL -> Brush.linearGradient(
                colors = listOf(
                    lerp(baseColor, s, 0.62f * alphaScale),
                    lerp(baseColor, accent, 0.24f * alphaScale),
                    lerp(baseColor, e, 0.58f * alphaScale)
                ),
                start = Offset(0f, 0f),
                end = Offset(1200f, 1200f)
            )
        }
    }
}

val LocalMikaColors = compositionLocalOf {
    MikaExtendedColors(
        isDark = true,
        usePitchBlack = false,
        accent = Color(0xFF1E88FF),
        accentSecondary = Color(0xFF38BDF8),
        surfaceDeep = MikaDeepBlack,
        surfaceCard = MikaCharcoalDark,
        surfaceElevated = MikaCharcoalElevated,
        glassSurface = Color(0xFF242B3A).copy(alpha = 0.80f),
        glassBorder = Color.White.copy(alpha = 0.14f),
        gradientStart = Color(0xFF162238),
        gradientEnd = Color(0xFF243B64),
        gradientStyle = GradientStyle.AURORA_DUAL,
        applyGradientToMiniPlayer = true,
        applyGradientToFullPlayer = true,
        applyGradientToSurfaces = true,
        applyColorOnApp = true,
        applyColorOnPlayer = true,
        playerAccent = Color(0xFF1E88FF),
        playerAccentSecondary = Color(0xFF38BDF8),
        cornerRadiusDp = 12,
        actionDialogSurface = MikaCharcoalElevated,
        actionDialogBorder = Color.White.copy(alpha = 0.16f)
    )
}

val LocalMikaIconScale = compositionLocalOf { 0.95f }

val LocalMikaActualArtworkInLists = compositionLocalOf { false }

val LocalMikaGroupArtworkByAlbum = compositionLocalOf { false }

val LocalMikaActualArtworkRatio = compositionLocalOf { false }

val LocalMikaTrackSwipeEnabled = compositionLocalOf { false }

val LocalMikaPlayingHighlightStyle = compositionLocalOf { PlayingTrackHighlightStyle.AURORA_GLOW }

val LocalMikaSongTileStyle = compositionLocalOf { SongTileStyle.CLASSIC_ROW }

val LocalMikaHeadingFontFamily = compositionLocalOf { LexendDecaFontFamily }

@Immutable
data class MikaListArtworkGestures(
    val tapAction: ArtworkGestureAction = ArtworkGestureAction.NONE,
    val doubleTapAction: ArtworkGestureAction = ArtworkGestureAction.NONE,
    val longPressAction: ArtworkGestureAction = ArtworkGestureAction.ARTWORK_OPEN,
    val swipeAction: ArtworkGestureAction = ArtworkGestureAction.NONE
)

val LocalMikaListArtworkGestures = compositionLocalOf { MikaListArtworkGestures() }

val LocalMikaOnListArtworkGesture = compositionLocalOf<(Song, ArtworkGestureAction, Int) -> Unit> { { _, _, _ -> } }

@Immutable
data class MikaTrackTileConfig(
    val forceSquared: Boolean = false,
    val thumbnailSizeDp: Int = 0,
    val tileHeightDp: Int = 0
)

val LocalMikaTrackTileConfig = compositionLocalOf { MikaTrackTileConfig() }

@Immutable
data class MikaSubpageHeaderStyles(
    val album: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val artist: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val genre: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val playlist: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT
)

val LocalMikaSubpageHeaderStyles = compositionLocalOf { MikaSubpageHeaderStyles() }

@Composable
fun rememberIsAppForeground(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isForeground = true
                Lifecycle.Event.ON_STOP -> isForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isForeground
}

@Composable
fun mikaScaledIcon(base: Dp): Dp =
    (base.value * LocalMikaIconScale.current.coerceIn(0.80f, 1.30f)).dp

@Composable
fun mikaCornerRadius(scale: Float = 1f, minDp: Dp = 4.dp, maxDp: Dp = 32.dp): Dp {
    val base = LocalMikaColors.current.cornerRadiusDp.coerceIn(4, 28)
    return (base * scale).dp.coerceIn(minDp, maxDp)
}

@Composable
fun mikaRoundedShape(scale: Float = 1f, minDp: Dp = 4.dp, maxDp: Dp = 32.dp): RoundedCornerShape =
    RoundedCornerShape(mikaCornerRadius(scale = scale, minDp = minDp, maxDp = maxDp))

val MikaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

private fun extractWallpaperSeedColor(context: Context, isDark: Boolean): Color? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            return scheme.primary
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            colors?.primaryColor?.toArgb()?.let { Color(it) }
        } else {
            null
        }
    }.getOrNull()
}

@Composable
fun MikaTheme(
    settings: AppSettings,
    artworkAccentPair: Pair<Color, Color>? = null,
    autoAccentPair: Pair<Color, Color>? = null,
    songPlayerAccentOverride: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val wallpaperColor = remember(settings.pickColorsFromWallpaper, isDark) {
        if (settings.pickColorsFromWallpaper) extractWallpaperSeedColor(context, isDark) else null
    }

    val effectiveCustomArgb = if (isDark && settings.customDarkAccentArgb != 0L) {
        settings.customDarkAccentArgb
    } else {
        settings.customAccentArgb
    }
    val manualAccent = AccentPalette.resolve(settings.accentColorId, effectiveCustomArgb)
    val selectedSeed = when {
        settings.autoColoring && autoAccentPair != null -> autoAccentPair.first
        settings.pickColorsFromWallpaper && wallpaperColor != null -> wallpaperColor
        else -> manualAccent.color
    }
    val neutralSeed = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val appSeedColor = if (settings.applyColorOnApp) selectedSeed else neutralSeed
    val playerSeedColor = when {
        songPlayerAccentOverride != null -> songPlayerAccentOverride
        settings.applyColorOnPlayer -> selectedSeed
        else -> neutralSeed
    }

    val harmonicShades = AccentPalette.deriveHarmonicThemeColors(appSeedColor, isDark = isDark)
    val playerShades = AccentPalette.deriveHarmonicThemeColors(playerSeedColor, isDark = isDark)
    val onPrimaryContrast = if (harmonicShades.primary.luminance() > 0.56f) Color(0xFF0A0F1A) else Color.White

    // Smooth single-hue multi-shade gradients tailored for Light vs Dark mode
    val effectiveGradStart: Color
    val effectiveGradEnd: Color
    if ((settings.autoColoring && autoAccentPair != null) || (settings.pickColorsFromWallpaper && wallpaperColor != null)) {
        effectiveGradStart = harmonicShades.gradientStart
        effectiveGradEnd = harmonicShades.gradientEnd
    } else if (settings.gradientStyle != GradientStyle.NONE && artworkAccentPair != null && settings.applyGradientToSurfaces) {
        val artShades = AccentPalette.deriveHarmonicThemeColors(artworkAccentPair.second, isDark = isDark)
        effectiveGradStart = lerp(harmonicShades.gradientStart, artShades.gradientStart, 0.35f)
        effectiveGradEnd = lerp(harmonicShades.gradientEnd, artShades.gradientEnd, 0.35f)
    } else {
        effectiveGradStart = harmonicShades.gradientStart
        effectiveGradEnd = harmonicShades.gradientEnd
    }

    val darkBg = if (settings.usePitchBlack) Color.Black else lerp(MikaDeepBlack, harmonicShades.primary, 0.025f)
    val darkSurface = if (settings.usePitchBlack) Color(0xFF0B0D12) else lerp(MikaCharcoalDark, harmonicShades.primary, 0.04f)
    val darkElevated = if (settings.usePitchBlack) Color(0xFF141720) else lerp(MikaCharcoalElevated, harmonicShades.primary, 0.055f)
    val darkHigh = if (settings.usePitchBlack) Color(0xFF1E222E) else lerp(MikaCharcoalHigh, harmonicShades.primary, 0.075f)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = harmonicShades.primary,
            onPrimary = onPrimaryContrast,
            primaryContainer = lerp(darkElevated, harmonicShades.container, 0.68f),
            onPrimaryContainer = MikaTextPrimaryDark,
            secondary = harmonicShades.secondary,
            onSecondary = if (harmonicShades.secondary.luminance() > 0.56f) Color(0xFF0A0F1A) else Color.White,
            secondaryContainer = darkElevated,
            onSecondaryContainer = MikaTextPrimaryDark,
            background = darkBg,
            onBackground = MikaTextPrimaryDark,
            surface = darkSurface,
            onSurface = MikaTextPrimaryDark,
            surfaceVariant = darkElevated,
            onSurfaceVariant = MikaTextSecondaryDark,
            surfaceContainerLowest = darkBg,
            surfaceContainerLow = darkSurface,
            surfaceContainer = darkElevated,
            surfaceContainerHigh = darkHigh,
            outline = if (settings.usePitchBlack) Color(0xFF313748) else MikaOutlineDark,
            outlineVariant = if (settings.usePitchBlack) Color(0xFF202533) else lerp(Color(0xFF354057), harmonicShades.primary, 0.10f),
            error = Color(0xFFF87171),
            onError = Color(0xFF0A0F1A)
        )
    } else {
        val lightBg = lerp(MikaAlabasterLight, harmonicShades.primary, 0.035f)
        val lightSurfaceLowest = lerp(MikaSurfaceLight, harmonicShades.primary, 0.015f)
        val lightSurfaceLow = lerp(Color(0xFFF0F4FA), harmonicShades.primary, 0.04f)
        val lightSurface = lerp(MikaSurfaceElevatedLight, harmonicShades.primary, 0.055f)
        val lightSurfaceHigh = lerp(MikaSurfaceHighLight, harmonicShades.primary, 0.075f)
        val lightSurfaceHighest = lerp(Color(0xFFCAD4E4), harmonicShades.primary, 0.09f)
        val lightOutline = lerp(MikaOutlineLight, harmonicShades.primary, 0.14f)
        val lightOutlineVariant = lerp(Color(0xFFD6DEE9), harmonicShades.primary, 0.10f)
        lightColorScheme(
            primary = harmonicShades.primary,
            onPrimary = onPrimaryContrast,
            primaryContainer = lerp(lightSurfaceLow, harmonicShades.container, 0.56f),
            onPrimaryContainer = MikaTextPrimaryLight,
            secondary = harmonicShades.secondary,
            onSecondary = if (harmonicShades.secondary.luminance() > 0.56f) Color(0xFF0A0F1A) else Color.White,
            secondaryContainer = lerp(lightSurface, harmonicShades.secondary, 0.12f),
            onSecondaryContainer = MikaTextPrimaryLight,
            background = lightBg,
            onBackground = MikaTextPrimaryLight,
            surface = lightSurfaceLowest,
            onSurface = MikaTextPrimaryLight,
            surfaceVariant = lightSurface,
            onSurfaceVariant = MikaTextSecondaryLight,
            surfaceContainerLowest = lightSurfaceLowest,
            surfaceContainerLow = lightSurfaceLow,
            surfaceContainer = lightSurface,
            surfaceContainerHigh = lightSurfaceHigh,
            surfaceContainerHighest = lightSurfaceHighest,
            outline = lightOutline,
            outlineVariant = lightOutlineVariant,
            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }

    val radius = settings.cornerRadiusDp.coerceIn(4, 28)
    val dynamicShapes = remember(radius) {
        Shapes(
            extraSmall = RoundedCornerShape((radius * 0.5f).coerceAtLeast(4f).dp),
            small = RoundedCornerShape((radius * 0.75f).coerceAtLeast(6f).dp),
            medium = RoundedCornerShape(radius.dp),
            large = RoundedCornerShape((radius * 1.35f).coerceAtMost(32f).dp),
            extraLarge = RoundedCornerShape((radius * 1.65f).coerceAtMost(36f).dp)
        )
    }

    val lightBgResolved = lerp(MikaAlabasterLight, harmonicShades.primary, 0.035f)
    val lightCardResolved = lerp(Color(0xFFF3F6FB), harmonicShades.primary, 0.025f)
    val lightElevatedResolved = lerp(MikaSurfaceElevatedLight, harmonicShades.primary, 0.055f)
    val extended = MikaExtendedColors(
        isDark = isDark,
        usePitchBlack = settings.usePitchBlack && isDark,
        accent = harmonicShades.primary,
        accentSecondary = harmonicShades.secondary,
        surfaceDeep = if (isDark) darkBg else lightBgResolved,
        surfaceCard = if (isDark) darkSurface else lightCardResolved,
        surfaceElevated = if (isDark) darkElevated else lightElevatedResolved,
        glassSurface = if (isDark) {
            if (settings.usePitchBlack) {
                lerp(darkSurface, harmonicShades.gradientEnd, 0.22f).copy(alpha = 0.80f)
            } else {
                lerp(darkElevated, harmonicShades.gradientEnd, 0.26f).copy(alpha = 0.84f)
            }
        } else {
            lerp(Color(0xFFF4F7FC), harmonicShades.container, 0.22f).copy(alpha = 0.92f)
        },
        glassBorder = if (isDark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            lerp(Color(0xFFC5CFE0), harmonicShades.primary, 0.24f).copy(alpha = 0.65f)
        },
        gradientStart = effectiveGradStart,
        gradientEnd = effectiveGradEnd,
        gradientStyle = settings.gradientStyle,
        applyGradientToMiniPlayer = settings.applyGradientToMiniPlayer,
        applyGradientToFullPlayer = settings.applyGradientToFullPlayer,
        applyGradientToSurfaces = settings.applyGradientToSurfaces,
        applyColorOnApp = settings.applyColorOnApp,
        applyColorOnPlayer = settings.applyColorOnPlayer,
        playerAccent = playerShades.primary,
        playerAccentSecondary = playerShades.secondary,
        cornerRadiusDp = radius,
        actionDialogSurface = when {
            isDark && settings.usePitchBlack -> lerp(Color(0xFF0A0B0F), harmonicShades.primary, 0.09f)
            isDark -> lerp(darkSurface, harmonicShades.gradientEnd, 0.28f)
            else -> lerp(Color(0xFFE7ECF4), harmonicShades.container, 0.24f)
        },
        actionDialogBorder = when {
            isDark && settings.usePitchBlack -> lerp(Color(0xFF1F2430), harmonicShades.primary, 0.34f)
            isDark -> harmonicShades.primary.copy(alpha = 0.28f)
            else -> lerp(Color(0xFFBCC7D9), harmonicShades.primary, 0.32f).copy(alpha = 0.80f)
        }
    )

    val headingFontFamily = remember(settings.headingFont) {
        resolveMikaFontFamily(settings.headingFont)
    }

    val typography = remember(settings.generalFont, settings.headingFont) {
        mikaTypography(
            scale = 1.0f,
            generalFont = settings.generalFont,
            headingFont = settings.headingFont
        )
    }
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, settings.fontScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * settings.fontScale.coerceIn(0.85f, 1.30f)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, isDark, settings.hideStatusBar) {
            runCatching {
                val window = (view.context as? Activity)?.window
                if (window != null && view.isAttachedToWindow) {
                    val lp = window.attributes
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS) {
                            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            window.attributes = lp
                        }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            window.attributes = lp
                        }
                    }
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (settings.hideStatusBar) {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                    }
                }
            }
        }
    }

    val listArtworkGestures = remember(
        settings.listArtworkTapAction,
        settings.listArtworkDoubleTapAction,
        settings.listArtworkLongPressAction,
        settings.listArtworkSwipeAction
    ) {
        MikaListArtworkGestures(
            tapAction = settings.listArtworkTapAction,
            doubleTapAction = settings.listArtworkDoubleTapAction,
            longPressAction = settings.listArtworkLongPressAction,
            swipeAction = settings.listArtworkSwipeAction
        )
    }

    val trackTileConfig = remember(
        settings.forceSquaredTrackThumbnail,
        settings.trackThumbnailSizeDp,
        settings.trackTileHeightDp
    ) {
        MikaTrackTileConfig(
            forceSquared = settings.forceSquaredTrackThumbnail,
            thumbnailSizeDp = settings.trackThumbnailSizeDp,
            tileHeightDp = settings.trackTileHeightDp
        )
    }
    val subpageHeaderStyles = remember(
        settings.albumHeaderStyle,
        settings.artistHeaderStyle,
        settings.genreHeaderStyle,
        settings.playlistHeaderStyle
    ) {
        MikaSubpageHeaderStyles(
            album = settings.albumHeaderStyle,
            artist = settings.artistHeaderStyle,
            genre = settings.genreHeaderStyle,
            playlist = settings.playlistHeaderStyle
        )
    }

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalMikaColors provides extended,
        LocalMikaIconScale provides settings.appIconScale.coerceIn(0.80f, 1.30f),
        LocalMikaActualArtworkInLists provides settings.showActualArtworkInLists,
        LocalMikaGroupArtworkByAlbum provides settings.groupArtworkByAlbum,
        LocalMikaActualArtworkRatio provides settings.showActualArtworkRatio,
        LocalMikaTrackSwipeEnabled provides settings.trackSwipeEnabled,
        LocalMikaPlayingHighlightStyle provides settings.playingTrackHighlightStyle,
        LocalMikaSongTileStyle provides settings.songTileStyle,
        LocalMikaHeadingFontFamily provides headingFontFamily,
        LocalMikaListArtworkGestures provides listArtworkGestures,
        LocalMikaTrackTileConfig provides trackTileConfig,
        LocalMikaSubpageHeaderStyles provides subpageHeaderStyles,
        LocalMikaMiniPlayerBottomInset provides 0.dp,
        LocalMikaAppIconPreset provides settings.appIconPreset
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = dynamicShapes,
            content = content
        )
    }
}

val LocalMikaMiniPlayerBottomInset = compositionLocalOf { 0.dp }
val LocalMikaAppIconPreset = compositionLocalOf { AppIconPreset.DEFAULT }
val MikaPageSideMargin: Dp = 10.dp
