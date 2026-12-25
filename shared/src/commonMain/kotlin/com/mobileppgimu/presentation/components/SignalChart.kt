package com.mobileppgimu.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mobileppgimu.domain.model.PpgSample

/**
 * Örnekleri 0–1 aralığındaki grafik noktalarına çevirir: x zaman, y kırmızı kanal (yukarısı parlak).
 *
 * Nabız dalgası ham sinyalin çok küçük bir kısmıdır, bu yüzden eksen en küçük ve en büyük değere göre
 * ölçeklenir. Neredeyse sabit sinyalde kamera gürültüsü dev dalgalar gibi görünmesin diye en az
 * [minRange] birimlik bir aralık kullanılır.
 */
fun toChartPoints(samples: List<PpgSample>, minRange: Double = 1.0): List<Offset> {
    if (samples.size < 2) return emptyList()
    val start = samples.first().timestampNanos
    val duration = (samples.last().timestampNanos - start).toDouble()
    val low = samples.minOf { it.red }
    val high = samples.maxOf { it.red }
    val range = (high - low).coerceAtLeast(minRange)
    val middle = (high + low) / 2
    return samples.map { sample ->
        Offset(
            x = ((sample.timestampNanos - start) / duration).toFloat(),
            y = (0.5 - (sample.red - middle) / range).toFloat(),
        )
    }
}

/** Değerleri eşit aralıklı noktalara çevirir. En az [minRange] birimlik dikey aralık kullanılır. */
fun valuesToChartPoints(values: List<Double>, minRange: Double): List<Offset> {
    if (values.size < 2) return emptyList()
    val range = (values.max() - values.min()).coerceAtLeast(minRange)
    val middle = (values.max() + values.min()) / 2
    return values.mapIndexed { i, value ->
        Offset(x = i.toFloat() / values.lastIndex, y = (0.5 - (value - middle) / range).toFloat())
    }
}

@Composable
fun SignalChart(samples: List<PpgSample>, description: String) {
    LineChart(remember(samples) { toChartPoints(samples) }, description)
}

/** 0–1 aralığındaki noktaları çizgiyle birleştirir. */
@Composable
fun LineChart(points: List<Offset>, description: String, showDots: Boolean = false) {
    val color = MaterialTheme.colorScheme.primary
    val path = remember { Path() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (showDots) 96.dp else 160.dp)
            .semantics { contentDescription = description },
    ) {
        val margin = 4.dp.toPx() // Uçtaki noktalar kesilmesin.
        path.reset()
        points.forEachIndexed { index, point ->
            val x = margin + point.x * (size.width - 2 * margin)
            val y = margin + point.y * (size.height - 2 * margin)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (showDots) drawCircle(color, radius = margin, center = Offset(x, y))
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}