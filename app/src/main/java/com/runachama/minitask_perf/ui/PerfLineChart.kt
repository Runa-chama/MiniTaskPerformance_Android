package com.runachama.minitask_perf.ui

import android.content.res.Configuration
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet

data class PerfChartSeries(
    val values: List<Float>,
    val color: Int,
    val label: String = "",
)

internal const val HISTORY_LIMIT = 120

internal fun chartAxisMaximum(series: List<List<Float>>, fixedMax: Float?): Float {
    if (fixedMax != null) return fixedMax
    val max = series.flatMap { it }.maxOrNull() ?: 0f
    return if (max > 0f) max * 1.15f else 1f
}

internal fun averageOrZero(values: List<Float>): Float {
    return if (values.isEmpty()) 0f else values.average().toFloat()
}

@Composable
fun PerfLineChart(
    series: List<PerfChartSeries>,
    modifier: Modifier = Modifier,
    maxValue: Float? = null,
    smoothing: Boolean = false,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                // ページの縦スクロールと競合しないようタッチ操作は受けない
                setTouchEnabled(false)
                isDragEnabled = false
                setScaleEnabled(false)
                setPinchZoom(false)
                setDrawGridBackground(false)
                extraLeftOffset = 10f
                setDrawMarkers(false)
                axisRight.isEnabled = false
                axisLeft.apply {
                    axisMinimum = 0f
                    gridColor = Color.parseColor("#33FFFFFF")
                    textColor = Color.parseColor("#AAAAAA")
                    textSize = 10f
                    setPosition(YAxis.YAxisLabelPosition.INSIDE_CHART)
                }
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    isEnabled = false
                    gridColor = Color.parseColor("#22FFFFFF")
                    axisMinimum = 0f
                    // X 軸を固定してデータが左から右に流れるようにする
                    axisMaximum = (HISTORY_LIMIT - 1).toFloat()
                    setLabelCount(1, false)
                }
                legend.apply {
                    verticalAlignment = Legend.LegendVerticalAlignment.TOP
                    horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                    orientation = Legend.LegendOrientation.HORIZONTAL
                    form = Legend.LegendForm.CIRCLE
                    textColor = Color.parseColor("#AAAAAA")
                    textSize = 10f
                }
                setNoDataText("データなし")
            }
        },
        update = { chart ->
            val isDark = (chart.context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            chart.axisLeft.textColor = if (isDark) {
                Color.parseColor("#AAAAAA")
            } else {
                Color.parseColor("#666666")
            }
            chart.axisLeft.gridColor = if (isDark) {
                Color.parseColor("#33FFFFFF")
            } else {
                Color.parseColor("#33000000")
            }
            chart.legend.textColor = if (isDark) {
                Color.parseColor("#AAAAAA")
            } else {
                Color.parseColor("#666666")
            }
            val dataSets = series.map { s ->
                val entries = s.values.mapIndexed { index, value ->
                    Entry(index.toFloat(), value)
                }
                LineDataSet(entries, s.label).apply {
                    lineWidth = 2f
                    setDrawCircles(false)
                    setDrawCircleHole(false)
                    setDrawValues(false)
                    this.color = s.color
                    circleHoleColor = s.color
                    mode = if (smoothing) LineDataSet.Mode.CUBIC_BEZIER else LineDataSet.Mode.LINEAR
                }
            }
            chart.data = LineData(dataSets)
            // X 軸は常に 0〜119 に固定し、データが左から右へ流れるようにする
            chart.xAxis.axisMinimum = 0f
            chart.xAxis.axisMaximum = (HISTORY_LIMIT - 1).toFloat()
            val axisMax = chartAxisMaximum(series.map { it.values }, maxValue)
            chart.axisLeft.axisMaximum = axisMax
            chart.axisLeft.granularity = (axisMax / 4f).coerceAtLeast(0.001f)
            chart.axisLeft.setLabelCount(5, false)
            chart.legend.isEnabled = series.any { it.label.isNotBlank() }
            chart.invalidate()
        },
    )
}
