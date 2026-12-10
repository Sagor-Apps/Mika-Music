package dev.sagor.mika.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R
import dev.sagor.mika.model.MikaFontOption

val LexendDecaFontFamily = FontFamily(
    Font(R.font.lexend_deca_regular, FontWeight.Normal),
    Font(R.font.lexend_deca_medium, FontWeight.Medium),
    Font(R.font.lexend_deca_semibold, FontWeight.SemiBold),
    Font(R.font.lexend_deca_bold, FontWeight.Bold)
)

val BrandDisplayFontFamily = FontFamily(
    Font(R.font.journal_bold, FontWeight.Normal),
    Font(R.font.journal_bold, FontWeight.Medium),
    Font(R.font.journal_bold, FontWeight.SemiBold),
    Font(R.font.journal_bold, FontWeight.Bold),
    Font(R.font.journal_bold, FontWeight.ExtraBold)
)

val QuicksandFontFamily = FontFamily(
    Font(R.font.quicksand_bold, FontWeight.Light),
    Font(R.font.quicksand_bold, FontWeight.Normal),
    Font(R.font.quicksand_bold, FontWeight.Medium),
    Font(R.font.quicksand_bold, FontWeight.SemiBold),
    Font(R.font.quicksand_bold, FontWeight.Bold),
    Font(R.font.quicksand_bold, FontWeight.ExtraBold)
)

val NunitoFontFamily = FontFamily(
    Font(R.font.nunito_extra_bold, FontWeight.Light),
    Font(R.font.nunito_extra_bold, FontWeight.Normal),
    Font(R.font.nunito_extra_bold, FontWeight.Medium),
    Font(R.font.nunito_extra_bold, FontWeight.SemiBold),
    Font(R.font.nunito_extra_bold, FontWeight.Bold),
    Font(R.font.nunito_extra_bold, FontWeight.ExtraBold)
)

val MeriendaFontFamily = FontFamily(
    Font(R.font.merienda_regular, FontWeight.Normal),
    Font(R.font.merienda_medium, FontWeight.Medium),
    Font(R.font.merienda_semibold, FontWeight.SemiBold),
    Font(R.font.merienda_bold, FontWeight.Bold)
)

val SourGummyFontFamily = FontFamily(
    Font(R.font.sour_gummy, FontWeight.Light),
    Font(R.font.sour_gummy, FontWeight.Normal),
    Font(R.font.sour_gummy, FontWeight.Medium),
    Font(R.font.sour_gummy, FontWeight.SemiBold),
    Font(R.font.sour_gummy, FontWeight.Bold),
    Font(R.font.sour_gummy, FontWeight.ExtraBold)
)

fun resolveMikaFontFamily(option: MikaFontOption): FontFamily = when (option) {
    MikaFontOption.LEXEND_DECA -> LexendDecaFontFamily
    MikaFontOption.JOURNAL -> BrandDisplayFontFamily
    MikaFontOption.QUICKSAND -> QuicksandFontFamily
    MikaFontOption.NUNITO -> NunitoFontFamily
    MikaFontOption.MERIENDA -> MeriendaFontFamily
    MikaFontOption.SOUR_GUMMY -> SourGummyFontFamily
    MikaFontOption.SYSTEM_DEFAULT -> FontFamily.Default
}

private fun TextUnit.scaled(factor: Float): TextUnit = (value * factor).sp

fun mikaTypography(
    scale: Float = 1.0f,
    generalFont: MikaFontOption = MikaFontOption.LEXEND_DECA,
    headingFont: MikaFontOption = MikaFontOption.LEXEND_DECA
): Typography {
    val f = scale.coerceIn(0.85f, 1.30f)
    val generalFamily = resolveMikaFontFamily(generalFont)
    val headingFamily = resolveMikaFontFamily(headingFont)
    return Typography(
        displaySmall = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 31.sp.scaled(f),
            lineHeight = 37.sp.scaled(f),
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp.scaled(f),
            lineHeight = 30.sp.scaled(f),
            letterSpacing = (-0.25).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp.scaled(f),
            lineHeight = 26.sp.scaled(f)
        ),
        titleLarge = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp.scaled(f),
            lineHeight = 24.sp.scaled(f)
        ),
        titleMedium = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp.scaled(f),
            lineHeight = 22.sp.scaled(f),
            letterSpacing = 0.05.sp
        ),
        titleSmall = TextStyle(
            fontFamily = headingFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp.scaled(f),
            lineHeight = 20.sp.scaled(f)
        ),
        bodyLarge = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp.scaled(f),
            lineHeight = 22.sp.scaled(f)
        ),
        bodyMedium = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.5.sp.scaled(f),
            lineHeight = 19.sp.scaled(f)
        ),
        bodySmall = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp.scaled(f),
            lineHeight = 16.sp.scaled(f)
        ),
        labelLarge = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp.scaled(f),
            lineHeight = 18.sp.scaled(f)
        ),
        labelMedium = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp.scaled(f),
            lineHeight = 16.sp.scaled(f)
        ),
        labelSmall = TextStyle(
            fontFamily = generalFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 10.sp.scaled(f),
            lineHeight = 12.sp.scaled(f),
            letterSpacing = 0.4.sp
        )
    )
}

val MikaTypography = mikaTypography(1.0f)
