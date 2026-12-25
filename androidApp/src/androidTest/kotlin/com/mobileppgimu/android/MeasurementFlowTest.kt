package com.mobileppgimu.android

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.mobileppgimu.App
import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.createAppContainer
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test

/**
 * Uygulamayı baştan sona kullanır. Kamera ve sensörün yerine SENTETİK sinyal gelir ve kayıtlar yalnızca bellekte
 * tutulur. Bu test ekranların ve akışın çalıştığını gösterir, gerçek parmakla ölçümün doğruluğunu göstermez.
 */
class MeasurementFlowTest {
    @get:Rule
    val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun show(source: SyntheticSignal) {
        val recording = source.recording()
        val cameraTime = MutableStateFlow(Long.MIN_VALUE)
        val camera = object : PpgCamera {
            override val hasRearCamera = true
            override val hasFlash = true
            override fun setExposureLocked(locked: Boolean) = Unit

            // Gerçek zamandan hızlı oynatılır; ölçüm süresi zaman damgalarından hesaplandığı için sonuç değişmez.
            override fun frames(): Flow<PpgFrame> = flow {
                recording.samples.forEachIndexed { i, sample ->
                    cameraTime.value = sample.timestampNanos
                    emit(PpgFrame(sample, saturatedFraction = 0.0))
                    if (i % 4 == 0) delay(1)
                }
                awaitCancellation()
            }
        }
        val motion = object : MotionSensors {
            override val hasAccelerometer = true
            override val hasGyroscope = true
            override fun samples(): Flow<MotionSample> = flow {
                // Hareket örnekleri, gerçekte olduğu gibi kamerayla aynı zamanda ilerler.
                for (sample in recording.motion) {
                    cameraTime.first { it >= sample.timestampNanos }
                    emit(sample)
                }
            }
        }
        rule.runOnUiThread {
            val container = createAppContainer(
                rule.activity, camera = camera, motionSensors = motion, databaseName = null,
            )
            // Açılışta gerçek veritabanıyla kurulan ViewModel'ler atılır; yoksa test onları kullanmayı sürdürür.
            rule.activity.viewModelStore.clear()
            rule.activity.setContent { App(container) }
        }
    }

    private fun text(value: String): SemanticsNodeInteraction = rule.onAllNodesWithText(value).onFirst()

    private fun click(value: String) {
        text(value).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun waitFor(value: String) = rule.waitUntil(timeoutMillis = 20_000) {
        rule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty()
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        val folder = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("ekranlar")!!
        File(folder, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun measure(openFrom: String) {
        click(openFrom)
        click("Ölçüme Başla")
    }

    @Test
    fun measurementIsSavedShownInHistoryAndDeleted() {
        show(SyntheticSignal(heartHz = 1.2, seconds = 70, variability = 0.05))
        screenshot("1-ana-ekran")
        measure("Ölçümü Başlat")
        waitFor("Kaydet")
        text("72 BPM").assertIsDisplayed()
        text("Düşük").performScrollTo() // Hareket seviyesi: sensör verisi analize ulaşmış.
        text("72 BPM").performScrollTo()
        screenshot("2-sonuc")
        click("Kaydet")
        text("Kaydedildi").assertIsNotEnabled()
        click("Ana Sayfaya Dön")
        waitFor("72 BPM")

        click("Geçmiş Ölçümler")
        screenshot("3-gecmis")
        click("Ayrıntılar")
        waitFor("Ölçüm Sonucu")
        click("Bu Ölçümü Sil")
        text("Bu ölçüm kalıcı olarak silinsin mi?").assertIsDisplayed()
        rule.onNodeWithText("Sil").performClick()
        waitFor("Kayıt yok")
    }

    @Test
    fun threeRestMeasurementsCreateBaselineThatCanBeReset() {
        show(SyntheticSignal(heartHz = 1.0, seconds = 70, variability = 0.05))
        click("Kişisel Referans")
        repeat(3) {
            measure("Referans Ölçümü Al")
            waitFor("Kaydet")
            click("Kaydet")
            click("Ana Sayfaya Dön")
            click("Kişisel Referans")
        }
        waitFor("3 / 3")
        text("60 BPM").assertIsDisplayed()
        screenshot("4-referans")
        click("Referansı Sıfırla")
        rule.onAllNodesWithText("Referansı Sıfırla")[1].performClick()
        waitFor("0 / 3")
    }

    @Test
    fun methodsAreComparedOnMovingRecording() {
        show(
            SyntheticSignal(
                heartHz = 1.2, seconds = 70, acceleration = { 0.8 }, accelerationArtifact = 4.0,
                rotation = { 0.3 }, rotationArtifact = 1.0,
            ),
        )
        click("Yöntem Karşılaştırması")
        measure("Yeni Deney Kaydı")
        waitFor("Deneyi Kaydet")
        // Yalnızca hareket sensörünü kullanan yöntemler doğru nabzı bulabilir.
        text("72,0 BPM").performScrollTo()
        screenshot("5-deney-sonucu")
        rule.onNode(hasSetTextAction() and hasText("Nabız (BPM)")).performScrollTo().performTextInput("72")
        click("Deneyi Kaydet")
        click("Ana Sayfaya Dön")
        click("Yöntem Karşılaştırması")
        waitFor("Özet (1 deney)")
        text("Özet (1 deney)").performScrollTo()
        screenshot("6-deney-ozeti")
    }

    @Test
    fun noiseShowsReasonInsteadOfHeartRate() {
        show(SyntheticSignal(pulseAmplitude = 0.0, noise = 1.0, seconds = 70))
        measure("Ölçümü Başlat")
        waitFor("Güvenilir sonuç alınamadı")
        text("Ölçülemedi").performScrollTo().assertIsDisplayed()
        screenshot("7-gecersiz-sonuc")
    }
}