package io.github.sharadritu.flashstrip

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

internal val Shell = Color(0xFFF6E7EB)
internal val Paper = Color(0xFFFFF9F5)
internal val Ink = Color(0xFF392832)
internal val Cherry = Color(0xFFAA3454)
internal val Muted = Color(0xFF806773)
internal val Rim = Color(0xFFD8B9C5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0xFFF6E7EB.toInt(), 0xFFF6E7EB.toInt()),
            navigationBarStyle = SystemBarStyle.light(0xFFF6E7EB.toInt(), 0xFFF6E7EB.toInt()),
        )
        val font =
            FontFamily(
                Font(R.font.outfit_regular, FontWeight.Normal),
                Font(R.font.outfit_semibold, FontWeight.SemiBold),
            )
        setContent {
            MaterialTheme(
                colorScheme =
                    lightColorScheme(
                        primary = Cherry,
                        onPrimary = Color.White,
                        surface = Paper,
                        onSurface = Ink,
                        background = Shell,
                        secondaryContainer = Color(0xFFEBD0D9),
                        onSecondaryContainer = Ink,
                        surfaceVariant = Color(0xFFF0DCE3),
                        onSurfaceVariant = Muted,
                        outline = Rim,
                        outlineVariant = Rim,
                    ),
                typography =
                    Typography(
                        headlineSmall =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        titleLarge =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        titleMedium =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        titleSmall =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        bodyLarge = TextStyle(fontFamily = font, fontSize = 16.sp),
                        bodyMedium = TextStyle(fontFamily = font, fontSize = 14.sp),
                        bodySmall = TextStyle(fontFamily = font, fontSize = 12.sp),
                        labelLarge =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        labelMedium = TextStyle(fontFamily = font, fontSize = 12.sp),
                        labelSmall = TextStyle(fontFamily = font, fontSize = 11.sp),
                    ),
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Shell) {
                    Box(Modifier.safeDrawingPadding()) { FlashstripApp() }
                }
            }
        }
    }
}
