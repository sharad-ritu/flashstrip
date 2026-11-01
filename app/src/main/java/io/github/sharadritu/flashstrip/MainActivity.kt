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

internal val Shell = Color(0xFFE9E6F2)
internal val Paper = Color(0xFFFFFBF7)
internal val Ink = Color(0xFF292536)
internal val Violet = Color(0xFF7153C1)
internal val Muted = Color(0xFF696276)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0xFFE9E6F2.toInt(), 0xFFE9E6F2.toInt()),
            navigationBarStyle = SystemBarStyle.light(0xFFE9E6F2.toInt(), 0xFFE9E6F2.toInt()),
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
                        primary = Violet,
                        onPrimary = Color.White,
                        surface = Paper,
                        onSurface = Ink,
                        background = Shell,
                        secondaryContainer = Color(0xFFDDD5F4),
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
                        bodyLarge = TextStyle(fontFamily = font, fontSize = 16.sp),
                        bodyMedium = TextStyle(fontFamily = font, fontSize = 14.sp),
                        bodySmall = TextStyle(fontFamily = font, fontSize = 12.sp),
                        labelLarge =
                            TextStyle(
                                fontFamily = font,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                    ),
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Shell) {
                    Box(Modifier.safeDrawingPadding()) { FlashstripApp() }
                }
            }
        }
    }
}
