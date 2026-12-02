package org.vetalguru.balcalc

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.getOrNull
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import org.vetalguru.balcalc.core.desktopSeed

/**
 * Google Play's pictures, into fastlane/metadata/android/<locale>/images:
 * phone screenshots (1080 x 2160, 411 x 823 dp) of the main screens in each
 * language, and the feature graphic (1024 x 500). Runs only when asked:
 * ./gradlew :shared:desktopTest --tests '*StoreAssetsTest*' -PstoreAssets=<fastlane/metadata/android>
 */
@OptIn(ExperimentalTestApi::class)
class StoreAssetsTest {
    private val out = System.getProperty("balcalc.storeAssets")?.let(::File)

    /** Play's locale folder, the language as the settings list names it ("" = the system's: English here), the banner's words. */
    private class Locale(val folder: String, val language: String, val tagline: String, val features: String)

    private val locales = listOf(
        Locale("en-US", "", "Ballistic calculator for long range", "Corrections · Reticle holds · Wind · Tools · Offline"),
        Locale("ru-RU", "Русский", "Баллистический калькулятор для дальней стрельбы", "Поправки · Удержание по сетке · Ветер · Инструменты · Без сети"),
        Locale("uk", "Українська", "Балістичний калькулятор для дальньої стрільби", "Поправки · Утримання за сіткою · Вітер · Інструменти · Без мережі"),
    )

    /** The window as a 24-bit PNG: Play takes no alpha in screenshots and the feature graphic. */
    private fun ComposeUiTest.save(dir: File, name: String) {
        dir.mkdirs()
        waitForIdle()
        val argb = onRoot().captureToImage().toAwtImage()
        val rgb = java.awt.image.BufferedImage(argb.width, argb.height, java.awt.image.BufferedImage.TYPE_INT_RGB)
        rgb.createGraphics().apply { color = java.awt.Color.WHITE; fillRect(0, 0, argb.width, argb.height); drawImage(argb, 0, 0, null); dispose() }
        ImageIO.write(rgb, "png", File(dir, "$name.png"))
    }

    private fun ComposeUiTest.firstWithTagPrefix(prefix: String) = onAllNodes(SemanticsMatcher("tag $prefix*") {
        it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }).onFirst()

    @Test
    fun phoneScreenshots() {
        val root = out ?: return
        for (l in locales) runDesktopComposeUiTest(1080, 2160) {
            val db = File.createTempFile("balcalc-store", ".db").apply { delete(); deleteOnExit() }
            val api = testApi()
            setContent {
                // A phone 411 x 823 dp at 2.625 px per dp: 1080 x 2160 pixels (Play's longest, 2:1).
                CompositionLocalProvider(LocalDensity provides Density(2.625f, 1f)) {
                    BalCalcApp(api, startup = { start(db.path) { desktopSeed() } }, platform = FakePlatform(), greeting = false)
                }
            }
            waitUntil(timeoutMillis = 30_000) { exists("sample") }
            onNodeWithTag("sample").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("elevation") }
            if (l.language.isNotEmpty()) {
                openSettings()
                waitUntil(timeoutMillis = 10_000) { exists("language") }
                onNodeWithTag("language").performClick()
                onAllNodesWithText(l.language).onLast().performClick()
                waitUntil(timeoutMillis = 10_000) { exists("toolsBack") }
                onNodeWithTag("toolsBack").performClick()
            }
            // A shot worth showing: 600 m, wind 4 m/s from 2 o'clock.
            onNodeWithTag("navSolution").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("elevation") }
            type("range", "600")
            type("windSpeed", "4")
            // From 2 o'clock: a tap on the ring there.
            onNodeWithTag("windDial").performTouchInput {
                val r = minOf(width, height) / 2f - 32.dp.toPx()
                val a = Math.toRadians(60.0)
                click(Offset(width / 2f + r * kotlin.math.sin(a).toFloat(), height / 2f - r * kotlin.math.cos(a).toFloat()))
            }
            val dir = File(root, "${l.folder}/images/phoneScreenshots")
            waitForIdle()
            save(dir, "1-solution")

            onNodeWithTag("navTable").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("tableTab") || exists("hitTab") }
            save(dir, "2-table")

            onNodeWithTag("navArmory").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("new") }
            firstWithTagPrefix("edit:").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("rifleDiagram") }
            save(dir, "3-rifle")
            onNodeWithTag("navConditions").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("temperature") }
            save(dir, "4-conditions")

            onNodeWithTag("navTools").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("toolRanging") }
            save(dir, "5-tools")
            onNodeWithTag("toolRanging").performClick()
            waitUntil(timeoutMillis = 10_000) { exists("rangingReading") }
            onNodeWithTag("preset:chest").performClick()
            type("rangingReading", "0.8")
            waitUntil(timeoutMillis = 10_000) { shown("rangingResult") != "—" }
            save(dir, "6-ranging")
            db.delete()
        }
    }

    @Test
    fun featureGraphic() {
        val root = out ?: return
        val icon = ImageIO.read(File("../icons/balcalc.png")).toComposeImageBitmap()
        for (l in locales) runDesktopComposeUiTest(1024, 500) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    Box(
                        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF1B1F24), Color(0xFF3A2A1E)))),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(Modifier.padding(horizontal = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                            Image(BitmapPainter(icon), null, Modifier.size(260.dp).clip(RoundedCornerShape(48.dp)))
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("Holdmark", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold)
                                Text(l.tagline, color = Color(0xFFF2B48A), fontSize = 30.sp, lineHeight = 36.sp)
                                Text(l.features, color = Color(0xFFD0D4DA), fontSize = 20.sp, lineHeight = 26.sp)
                            }
                        }
                    }
                }
            }
            save(File(root, "${l.folder}/images"), "featureGraphic")
        }
        // The app icon, 512 x 512, as Play wants it.
        for (l in locales) File("../icons/balcalc.png").copyTo(File(root, "${l.folder}/images/icon.png"), overwrite = true)
    }
}
