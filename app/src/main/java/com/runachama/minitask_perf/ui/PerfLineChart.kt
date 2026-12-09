package com.runachama.minitask_perf.ui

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

@Composable
fun PerfLineChart(
    data: List<Float>,
    modifier: Modifier = Modifier,
    color: Int = Color.parseColor("#4FC3F7"),
    maxValue: Float? = null,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(false)
                setPinchZoom(false)
                setDrawGridBackground(false)
                extraLeftOffset = 10f
                setDrawMarkers(false)
                axisRight.isEnabled = false
                axisLeft.apply {
                    axisMinimum = 0f
                    if (maxValue != null) {
                        axisMaximum = maxValue
                    }
                    granularity = 1f
                    gridColor = Color.parseColor("#33FFFFFF")
                    textColor = Color.parseColor("#AAAAAA")
                    textSize = 10f
                    setPosition(YAxis.YAxisLabelPosition.INSIDE_CHART)
                }
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    gridColor = Color.parseColor("#22FFFFFF")
                    textColor = Color.parseColor("#AAAAAA")
                    textSize = 10f
                    axisMinimum = 0f
                    labelCount = 4
                }
                legend.apply {
                    verticalAlignment = Legend.LegendVerticalAlignment.TOP
                    horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                    orientation = Legend.LegendOrientation.HORIZONTAL
                    form = Legend.LegendForm.NONE
                    textColor = Color.parseColor("#AAAAAA")
                    textSize = 10f
                }
                setNoDataText("データなし")
            }
        },
        update = { chart ->
            val entries = data.mapIndexed { index, value ->
                Entry(index.toFloat(), value)
            }
            val dataSet = LineDataSet(entries, "").apply {
                lineWidth = 2f
                setDrawCircles(false)
                setDrawCircleHole(false)
                this.color = color
                circleHoleColor = color
                mode = LineDataSet.Mode.LINEAR
            }
            chart.data = LineData(dataSet)
            chart.axisLeft.axisMaximum = maxValue ?: (data.maxOrNull() ?: 100f) * 1.1f
            chart.invalidate()
        },
    )
}
