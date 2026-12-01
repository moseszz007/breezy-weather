/*
 * This file is part of Breathe Weather.
 *
 * Breathe Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breathe Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breathe Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.remoteviews.config

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.remoteviews.presenters.BreatheWidgetIMP
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Configuration screen of the Breathe Weather widget: text size, bold text and
 * the frosted-glass background. Opened when the widget is added, and again when
 * the user long-presses the widget and chooses “Edit” (reconfigurable widget).
 */
@AndroidEntryPoint
class BreatheWidgetConfigActivity : BreezyActivity() {

    @Inject
    lateinit var locationRepository: LocationRepository

    @Inject
    lateinit var weatherRepository: WeatherRepository

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Widget is not added unless the user taps “Done”
        setResult(RESULT_CANCELED)

        val initialPreferences = BreatheWidgetSettings.read(this)
        setContent {
            BreezyWeatherTheme {
                BreatheWidgetConfigScreen(
                    initial = initialPreferences,
                    onCancel = { finish() },
                    onDone = { preferences -> saveAndApply(preferences) }
                )
            }
        }
    }

    private fun saveAndApply(preferences: BreatheWidgetPreferences) {
        BreatheWidgetSettings.write(this, preferences)
        lifecycleScope.launch {
            val location = locationRepository.getFirstLocation(withParameters = false)
            val locationWithWeather = if (location != null) {
                location.copy(
                    weather = weatherRepository.getWeatherByLocationId(
                        location.formattedId,
                        withDaily = true,
                        withHourly = true,
                        withMinutely = false,
                        withAlerts = false,
                        withNormals = false
                    )
                )
            } else {
                null
            }
            BreatheWidgetIMP.updateWidgetView(this@BreatheWidgetConfigActivity, locationWithWeather)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}

@Composable
private fun BreatheWidgetConfigScreen(
    initial: BreatheWidgetPreferences,
    onCancel: () -> Unit,
    onDone: (BreatheWidgetPreferences) -> Unit,
) {
    var fontScale by remember { mutableFloatStateOf(initial.fontScale.toFloat()) }
    var bold by remember { mutableStateOf(initial.bold) }
    var glass by remember { mutableStateOf(initial.glass) }
    var blur by remember { mutableFloatStateOf(initial.blur.toFloat()) }
    var glassOpacity by remember { mutableFloatStateOf(initial.glassOpacity.toFloat()) }
    val blurRange = BreatheWidgetPreferences.MIN_BLUR.toFloat()..BreatheWidgetPreferences.MAX_BLUR.toFloat()
    val minOpacity = BreatheWidgetPreferences.MIN_GLASS_OPACITY.toFloat()
    val maxOpacity = BreatheWidgetPreferences.MAX_GLASS_OPACITY.toFloat()
    val glassOpacityRange = minOpacity..maxOpacity

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.widget_breathe),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.widget_breathe_config_preview),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WidgetMockPreview(
                scale = fontScale / 100f,
                bold = bold,
                glass = glass,
                opacity = glassOpacity
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                val minScale = BreatheWidgetPreferences.MIN_FONT_SCALE.toFloat()
                val maxScale = BreatheWidgetPreferences.MAX_FONT_SCALE.toFloat()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.widget_label_text_size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${fontScale.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = fontScale,
                    onValueChange = { fontScale = it },
                    valueRange = minScale..maxScale,
                    steps = 11
                )
            }
            OptionRow(
                title = stringResource(R.string.widget_breathe_config_bold),
                summary = stringResource(R.string.widget_breathe_config_bold_summary),
                checked = bold,
                onCheckedChange = { bold = it }
            )
            OptionRow(
                title = stringResource(R.string.widget_breathe_config_glass),
                summary = stringResource(R.string.widget_breathe_config_glass_summary),
                checked = glass,
                onCheckedChange = { glass = it }
            )
            GlassSlider(
                title = stringResource(R.string.widget_breathe_config_blur),
                value = blur,
                valueRange = blurRange,
                steps = 9,
                suffix = "%"
            ) { blur = it }
            GlassSlider(
                title = stringResource(R.string.widget_breathe_config_opacity),
                value = glassOpacity,
                valueRange = glassOpacityRange,
                steps = 7,
                suffix = "%"
            ) { glassOpacity = it }
            Text(
                text = stringResource(R.string.widget_breathe_config_reconfigure_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = {
                        onDone(
                            BreatheWidgetPreferences(
                                fontScale = fontScale.roundToInt(),
                                bold = bold,
                                glass = glass,
                                blur = blur.roundToInt(),
                                glassOpacity = glassOpacity.roundToInt()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_done))
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GlassSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    suffix: String,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${value.roundToInt()}$suffix",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}

@Composable
private fun WidgetMockPreview(
    scale: Float,
    bold: Boolean,
    glass: Boolean,
    opacity: Float = BreatheWidgetPreferences.DEFAULT_GLASS_OPACITY.toFloat(),
) {
    val background = if (glass) {
        val startAlpha = (opacity / 100f * 0x99).toInt().coerceIn(0, 255)
        val endAlpha = (opacity / 100f * 0x59).toInt().coerceIn(0, 255)
        Brush.verticalGradient(listOf(Color(15, 23, 42, startAlpha), Color(30, 41, 59, endAlpha)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF2B7DE9), Color(0xFF63B3ED)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(background)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(28.dp))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.widget_breathe_config_preview_city),
                color = Color(0xE6FFFFFF),
                fontSize = (13f * scale).sp,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium
            )
            Spacer(modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "22°",
                    color = Color.White,
                    fontSize = (50f * scale).sp,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Light
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "☀", fontSize = (34f * scale).sp)
            }
            Text(
                text = stringResource(R.string.widget_breathe_config_preview_condition),
                color = Color(0xD9FFFFFF),
                fontSize = (12f * scale).sp,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
            )
            Spacer(modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(Color(0x1FFFFFFF))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(Color(0xFF00E59B), CircleShape)
                    )
                    Text(
                        text = stringResource(R.string.widget_breathe_config_preview_aqi),
                        color = Color.White,
                        fontSize = (10f * scale).sp,
                        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(start = 5.dp)
                    )
                }
            }
        }
    }
}
