package io.github.uilens.kmp.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The colours every Acme component draws with. */
@Immutable
data class AcmeColors(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val onPrimary: Color,
    val text: Color,
    val muted: Color,
    val outline: Color,
    val error: Color,
) {
    companion object {
        val Light =
            AcmeColors(
                background = Color(0xFFF6F7F9),
                surface = Color(0xFFFFFFFF),
                primary = Color(0xFF3355FF),
                onPrimary = Color(0xFFFFFFFF),
                text = Color(0xFF14161A),
                muted = Color(0xFF6B7280),
                outline = Color(0xFFD5D9E0),
                error = Color(0xFFB3261E),
            )

        val Dark =
            AcmeColors(
                background = Color(0xFF101216),
                surface = Color(0xFF1B1E24),
                primary = Color(0xFF8FA2FF),
                onPrimary = Color(0xFF0B1033),
                text = Color(0xFFF1F3F6),
                muted = Color(0xFF9AA2B1),
                outline = Color(0xFF3A404B),
                error = Color(0xFFF2B8B5),
            )
    }
}

@Immutable
data class AcmeTypography(
    val title: TextStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    val body: TextStyle = TextStyle(fontSize = 15.sp),
    val label: TextStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

private val LocalColors = staticCompositionLocalOf { AcmeColors.Light }
private val LocalTypography = staticCompositionLocalOf { AcmeTypography() }

/** Where a component reads the theme from: `AcmeTheme.colors.primary`. */
object AcmeTheme {
    val colors: AcmeColors
        @Composable
        @ReadOnlyComposable
        get() = LocalColors.current

    val typography: AcmeTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalTypography.current
}

@Composable
fun AcmeTheme(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalColors provides if (dark) AcmeColors.Dark else AcmeColors.Light,
        LocalTypography provides AcmeTypography(),
        content = content,
    )
}

/** How much of a component shows through while it is disabled. */
internal const val DISABLED_ALPHA = 0.4f
