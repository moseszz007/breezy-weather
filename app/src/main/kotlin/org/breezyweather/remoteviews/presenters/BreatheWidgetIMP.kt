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

package org.breezyweather.remoteviews.presenters

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import breezyweather.domain.location.model.Location
import breezyweather.domain.weather.model.Weather
import breezyweather.domain.weather.reference.WeatherCode
import org.breezyweather.R
import org.breezyweather.background.receiver.widget.WidgetBreatheProvider
import org.breezyweather.common.extensions.formatMeasure
import org.breezyweather.common.extensions.formatPercent
import org.breezyweather.common.extensions.getFormattedDate
import org.breezyweather.common.extensions.is12Hour
import org.breezyweather.common.options.NotificationTextColor
import org.breezyweather.domain.location.model.getPlace
import org.breezyweather.domain.location.model.isDaylight
import org.breezyweather.domain.settings.SettingsManager
import org.breezyweather.domain.weather.model.getColor
import org.breezyweather.domain.weather.model.getIndex
import org.breezyweather.domain.weather.model.getName
import org.breezyweather.domain.weather.model.getTrendTemperature
import org.breezyweather.domain.weather.model.getWeek
import org.breezyweather.remoteviews.Widgets
import org.breezyweather.remoteviews.common.WallpaperGlass
import org.breezyweather.remoteviews.common.WidgetSize
import org.breezyweather.remoteviews.common.WidgetSizeUtils
import org.breezyweather.remoteviews.config.BreatheWidgetPreferences
import org.breezyweather.remoteviews.config.BreatheWidgetSettings
import org.breezyweather.ui.theme.resource.ResourceHelper
import org.breezyweather.ui.theme.resource.ResourcesProviderFactory
import org.breezyweather.unit.formatting.UnitWidth
import org.breezyweather.unit.temperature.TemperatureUnit
import java.util.Date

/**
 * “Breathe Weather” widget: an iOS/Apple Weather inspired widget with three
 * responsive sizes (2×2, 4×2, 4×4).
 *
 * The widget never performs network calls: it renders the weather that is
 * already cached in the app database (see [WidgetBreatheProvider]) and is
 * refreshed by the regular app refresh cycle
 * (`RefreshHelper.updateWidgetIfNecessary`) plus a lightweight system
 * `updatePeriodMillis` tick for when the app did not run for a while.
 */
class BreatheWidgetIMP : AbstractRemoteViewsPresenter() {

    companion object {

        // Size buckets, in dp. Keep in sync with res/xml/widget_breathe.xml
        private const val MEDIUM_MIN_WIDTH_DP = 220f
        private const val LARGE_MIN_WIDTH_DP = 340f
        private const val LARGE_MIN_HEIGHT_DP = 220f
        private const val SMALL_MIN_HEIGHT_DP = 118f
        private const val MEDIUM_MIN_HEIGHT_DP = 146f
        private const val LARGE_METRICS_MIN_HEIGHT_DP = 210f
        private const val LARGE_DAILY_MIN_HEIGHT_DP = 290f

        private const val MEDIUM_HOURS = 4
        private const val LARGE_HOURS = 5
        private const val LARGE_DAYS = 3

        /** Golden hour starts this long before sunset. */
        private const val GOLDEN_HOUR_WINDOW_MS = 90 * 60 * 1000L

        private val HOUR_TIME_IDS = intArrayOf(
            R.id.widget_breathe_hour_time_1,
            R.id.widget_breathe_hour_time_2,
            R.id.widget_breathe_hour_time_3,
            R.id.widget_breathe_hour_time_4,
            R.id.widget_breathe_hour_time_5
        )
        private val HOUR_ICON_IDS = intArrayOf(
            R.id.widget_breathe_hour_icon_1,
            R.id.widget_breathe_hour_icon_2,
            R.id.widget_breathe_hour_icon_3,
            R.id.widget_breathe_hour_icon_4,
            R.id.widget_breathe_hour_icon_5
        )
        private val HOUR_TEMP_IDS = intArrayOf(
            R.id.widget_breathe_hour_temp_1,
            R.id.widget_breathe_hour_temp_2,
            R.id.widget_breathe_hour_temp_3,
            R.id.widget_breathe_hour_temp_4,
            R.id.widget_breathe_hour_temp_5
        )
        private val DAY_LABEL_IDS = intArrayOf(
            R.id.widget_breathe_day_label_1,
            R.id.widget_breathe_day_label_2,
            R.id.widget_breathe_day_label_3
        )
        private val DAY_ICON_IDS = intArrayOf(
            R.id.widget_breathe_day_icon_1,
            R.id.widget_breathe_day_icon_2,
            R.id.widget_breathe_day_icon_3
        )
        private val DAY_TREND_IDS = intArrayOf(
            R.id.widget_breathe_day_trend_1,
            R.id.widget_breathe_day_trend_2,
            R.id.widget_breathe_day_trend_3
        )

        fun isInUse(context: Context): Boolean {
            return AppWidgetManager.getInstance(context).getAppWidgetIds(
                ComponentName(context, WidgetBreatheProvider::class.java)
            ).isNotEmpty()
        }

        fun updateWidgetView(context: Context, location: Location?) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            appWidgetManager.getAppWidgetIds(
                ComponentName(context, WidgetBreatheProvider::class.java)
            ).forEach { widgetId ->
                val views = WidgetSizeUtils.initializeRemoteViews(appWidgetManager, widgetId) { widgetSize ->
                    try {
                        getRemoteViews(context, location, widgetSize)
                    } catch (e: Exception) {
                        // Never let the launcher show “Can’t load widget”
                        e.printStackTrace()
                        RemoteViews(context.packageName, R.layout.widget_breathe_empty)
                    }
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        fun getRemoteViews(
            context: Context,
            location: Location?,
            widgetSize: WidgetSize,
        ): RemoteViews {
            val weather = location?.weather
            if (location == null || weather == null) {
                return RemoteViews(context.packageName, R.layout.widget_breathe_empty).also { views ->
                    views.setOnClickPendingIntent(
                        R.id.widget_breathe,
                        getWeatherPendingIntent(
                            context,
                            location,
                            Widgets.BREATHE_PENDING_INTENT_CODE_WEATHER
                        )
                    )
                }
            }

            val density = context.resources.displayMetrics.density
            val widthDp = widgetSize.widthPx / density
            val heightDp = widgetSize.heightPx / density

            val layoutId = when {
                widthDp >= LARGE_MIN_WIDTH_DP && heightDp >= LARGE_MIN_HEIGHT_DP -> R.layout.widget_breathe_large
                widthDp >= MEDIUM_MIN_WIDTH_DP -> R.layout.widget_breathe_medium
                else -> R.layout.widget_breathe_small
            }
            val views = RemoteViews(context.packageName, layoutId)
            val preferences = BreatheWidgetSettings.read(context)

            bindHeader(context, views, location, weather, preferences, widthDp, heightDp)

            when (layoutId) {
                R.layout.widget_breathe_medium -> {
                    views.setViewVisibility(
                        R.id.widget_breathe_hourly_container,
                        if (heightDp >= MEDIUM_MIN_HEIGHT_DP) View.VISIBLE else View.GONE
                    )
                    bindHourly(context, views, location, weather, MEDIUM_HOURS, preferences.bold)
                }
                R.layout.widget_breathe_large -> {
                    val showMetrics = heightDp >= LARGE_METRICS_MIN_HEIGHT_DP
                    val showDaily = heightDp >= LARGE_DAILY_MIN_HEIGHT_DP
                    views.setViewVisibility(
                        R.id.widget_breathe_metrics_container,
                        if (showMetrics) View.VISIBLE else View.GONE
                    )
                    views.setViewVisibility(
                        R.id.widget_breathe_daily_container,
                        if (showDaily) View.VISIBLE else View.GONE
                    )
                    if (showMetrics) bindMetrics(context, views, weather, preferences.bold)
                    bindHourly(context, views, location, weather, LARGE_HOURS, preferences.bold)
                    if (showDaily) bindDaily(context, views, location, weather, preferences.bold)
                }
                else -> {
                    views.setViewVisibility(
                        R.id.widget_breathe_trend,
                        if (heightDp >= SMALL_MIN_HEIGHT_DP) View.VISIBLE else View.GONE
                    )
                }
            }

            applyTextPreferences(views, layoutId, preferences)

            views.setOnClickPendingIntent(
                R.id.widget_breathe_root,
                getWeatherPendingIntent(context, location, Widgets.BREATHE_PENDING_INTENT_CODE_WEATHER)
            )
            return views
        }

        /**
         * Frosted glass: the wallpaper is blurred by [WallpaperGlass] and drawn by the
         * backdrop ImageView behind the translucent card. If the system does not allow
         * reading the wallpaper, the translucent glass drawable is used instead.
         */
        private fun bindCardBackground(
            context: Context,
            views: RemoteViews,
            location: Location,
            weather: Weather,
            preferences: BreatheWidgetPreferences,
            widthDp: Float,
            heightDp: Float,
        ) {
            if (!preferences.glass) {
                views.setViewVisibility(R.id.widget_breathe_backdrop, View.GONE)
                views.setInt(
                    R.id.widget_breathe,
                    "setBackgroundResource",
                    resolveBackground(location, weather)
                )
                return
            }

            val blurred = WallpaperGlass.getBlurredWallpaper(
                context = context,
                widthDp = widthDp,
                heightDp = heightDp,
                cornerRadiusDp = 28f,
                blurStrength = preferences.blur
            )
            if (blurred != null) {
                views.setImageViewBitmap(R.id.widget_breathe_backdrop, blurred)
                views.setViewVisibility(R.id.widget_breathe_backdrop, View.VISIBLE)
                views.setInt(
                    R.id.widget_breathe_backdrop,
                    "setImageAlpha",
                    (preferences.glassOpacity / 100.0 * 255).toInt()
                )
                views.setInt(
                    R.id.widget_breathe,
                    "setBackgroundResource",
                    R.drawable.widget_breathe_bg_transparent
                )
            } else {
                views.setViewVisibility(R.id.widget_breathe_backdrop, View.GONE)
                views.setInt(
                    R.id.widget_breathe,
                    "setBackgroundResource",
                    R.drawable.widget_breathe_bg_glass
                )
            }
        }

        /**
         * City, current temperature, condition, weather glyph and Breathe badge.
         * These views exist in the three sizes with identical ids.
         */
        private fun bindHeader(
            context: Context,
            views: RemoteViews,
            location: Location,
            weather: Weather,
            preferences: BreatheWidgetPreferences,
            widthDp: Float,
            heightDp: Float,
        ) {
            val provider = ResourcesProviderFactory.newInstance
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

            bindCardBackground(context, views, location, weather, preferences, widthDp, heightDp)

            views.setTextViewText(
                R.id.widget_breathe_city,
                styled(location.getPlace(context), preferences.bold)
            )
            views.setViewVisibility(
                R.id.widget_breathe_location,
                if (location.isCurrentPosition) View.VISIBLE else View.GONE
            )

            views.setTextViewText(
                R.id.widget_breathe_temperature,
                styled(
                    weather.current?.temperature?.temperature?.formatMeasure(
                        context,
                        temperatureUnit,
                        valueWidth = UnitWidth.NARROW,
                        unitWidth = UnitWidth.NARROW
                    ) ?: context.getString(R.string.null_data_text),
                    preferences.bold
                )
            )

            val weatherCode = weather.current?.weatherCode ?: weather.today?.day?.weatherCode
            views.setViewVisibility(
                R.id.widget_breathe_weather_icon,
                if (weatherCode != null) View.VISIBLE else View.GONE
            )
            if (weatherCode != null) {
                views.setImageViewUri(
                    R.id.widget_breathe_weather_icon,
                    ResourceHelper.getWidgetNotificationIconUri(
                        provider,
                        weatherCode,
                        location.isDaylight,
                        false,
                        NotificationTextColor.LIGHT
                    )
                )
            }

            views.setTextViewText(
                R.id.widget_breathe_condition,
                styled(
                    weather.current?.weatherText ?: weather.today?.day?.weatherText.orEmpty(),
                    preferences.bold
                )
            )

            views.setTextViewText(
                R.id.widget_breathe_trend,
                styled(buildHighLowText(context, weather, temperatureUnit).orEmpty(), preferences.bold)
            )

            bindBreatheBadge(context, views, weather, preferences.bold, widthDp < MEDIUM_MIN_WIDTH_DP)
        }

        private fun bindBreatheBadge(
            context: Context,
            views: RemoteViews,
            weather: Weather,
            bold: Boolean,
            compact: Boolean,
        ) {
            val airQuality = weather.current?.airQuality?.takeIf { it.isIndexValid }
            val aqi = airQuality?.getIndex()
            if (airQuality == null || aqi == null) {
                views.setViewVisibility(R.id.widget_breathe_aqi_container, View.GONE)
                return
            }
            views.setViewVisibility(R.id.widget_breathe_aqi_container, View.VISIBLE)
            views.setInt(R.id.widget_breathe_aqi_dot, "setColorFilter", airQuality.getColor(context))
            // On the small tile there is no room for the level name next to the min/max range,
            // so only the index is shown there; the coloured dot still conveys the level.
            val aqiText = if (compact) {
                context.getString(R.string.widget_breathe_aqi, aqi.toString())
            } else {
                context.getString(
                    R.string.widget_breathe_aqi_with_level,
                    aqi.toString(),
                    airQuality.getName(context).orEmpty()
                )
            }
            views.setTextViewText(R.id.widget_breathe_aqi_text, styled(aqiText, bold))
        }

        private fun bindMetrics(
            context: Context,
            views: RemoteViews,
            weather: Weather,
            bold: Boolean,
        ) {
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)

            val airQuality = weather.current?.airQuality?.takeIf { it.isIndexValid }
            val aqi = airQuality?.getIndex()
            if (airQuality != null && aqi != null) {
                views.setInt(
                    R.id.widget_breathe_metric_aqi_dot,
                    "setColorFilter",
                    airQuality.getColor(context)
                )
                views.setTextViewText(
                    R.id.widget_breathe_metric_aqi_value,
                    styled(aqi.toString(), bold)
                )
                views.setTextViewText(
                    R.id.widget_breathe_metric_aqi_name,
                    styled(airQuality.getName(context).orEmpty(), bold)
                )
            } else {
                views.setTextViewText(
                    R.id.widget_breathe_metric_aqi_value,
                    context.getString(R.string.null_data_text)
                )
                views.setTextViewText(R.id.widget_breathe_metric_aqi_name, "")
            }

            views.setTextViewText(
                R.id.widget_breathe_metric_humidity_value,
                styled(
                    weather.current?.relativeHumidity?.formatPercent(context, UnitWidth.NARROW)
                        ?: context.getString(R.string.null_data_text),
                    bold
                )
            )

            views.setTextViewText(
                R.id.widget_breathe_metric_feels_value,
                styled(
                    weather.current?.temperature?.feelsLikeTemperature?.formatMeasure(
                        context,
                        temperatureUnit,
                        valueWidth = UnitWidth.NARROW,
                        unitWidth = UnitWidth.NARROW
                    ) ?: context.getString(R.string.null_data_text),
                    bold
                )
            )
        }

        private fun bindHourly(
            context: Context,
            views: RemoteViews,
            location: Location,
            weather: Weather,
            hourCount: Int,
            bold: Boolean,
        ) {
            val provider = ResourcesProviderFactory.newInstance
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)
            val hours = weather.nextHourlyForecast

            for (index in 0 until hourCount) {
                val hour = hours.getOrNull(index)
                val timeId = HOUR_TIME_IDS[index]
                val iconId = HOUR_ICON_IDS[index]
                val tempId = HOUR_TEMP_IDS[index]
                if (hour == null) {
                    views.setViewVisibility(timeId, View.GONE)
                    views.setViewVisibility(iconId, View.GONE)
                    views.setViewVisibility(tempId, View.GONE)
                    continue
                }
                views.setTextViewText(timeId, styled(hourLabel(context, location, hour.date), bold))
                views.setTextViewText(
                    tempId,
                    styled(
                        hour.temperature?.temperature?.formatMeasure(
                            context,
                            temperatureUnit,
                            valueWidth = UnitWidth.NARROW,
                            unitWidth = UnitWidth.NARROW
                        ) ?: context.getString(R.string.null_data_text),
                        bold
                    )
                )
                val code = hour.weatherCode
                if (code != null) {
                    views.setImageViewUri(
                        iconId,
                        ResourceHelper.getWidgetNotificationIconUri(
                            provider,
                            code,
                            hour.isDaylight,
                            true,
                            NotificationTextColor.LIGHT
                        )
                    )
                } else {
                    views.setViewVisibility(iconId, View.GONE)
                }
            }
        }

        private fun bindDaily(
            context: Context,
            views: RemoteViews,
            location: Location,
            weather: Weather,
            bold: Boolean,
        ) {
            val provider = ResourcesProviderFactory.newInstance
            val temperatureUnit = SettingsManager.getInstance(context).getTemperatureUnit(context)
            val days = weather.dailyForecastStartingToday.drop(1).take(LARGE_DAYS)

            for (index in 0 until LARGE_DAYS) {
                val day = days.getOrNull(index)
                val labelId = DAY_LABEL_IDS[index]
                val iconId = DAY_ICON_IDS[index]
                val trendId = DAY_TREND_IDS[index]
                if (day == null) {
                    views.setViewVisibility(labelId, View.GONE)
                    views.setViewVisibility(iconId, View.GONE)
                    views.setViewVisibility(trendId, View.GONE)
                    continue
                }
                views.setTextViewText(labelId, styled(day.getWeek(location, context), bold))
                views.setTextViewText(
                    trendId,
                    styled(day.getTrendTemperature(context, temperatureUnit).orEmpty(), bold)
                )
                val code = day.day?.weatherCode
                if (code != null) {
                    views.setImageViewUri(
                        iconId,
                        ResourceHelper.getWidgetNotificationIconUri(
                            provider,
                            code,
                            true,
                            true,
                            NotificationTextColor.LIGHT
                        )
                    )
                } else {
                    views.setViewVisibility(iconId, View.GONE)
                }
            }
        }

        private fun buildHighLowText(
            context: Context,
            weather: Weather,
            temperatureUnit: TemperatureUnit,
        ): String? {
            val high = weather.today?.day?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            ) ?: return null
            val low = weather.today?.night?.temperature?.temperature?.formatMeasure(
                context,
                temperatureUnit,
                valueWidth = UnitWidth.NARROW,
                unitWidth = UnitWidth.NARROW
            ) ?: return null
            return context.getString(R.string.widget_breathe_high_low, high, low)
        }

        private fun hourLabel(context: Context, location: Location, date: Date): String {
            return if (context.is12Hour) {
                date.getFormattedDate("ha", location, context)
            } else {
                date.getFormattedDate("H", location, context)
            }
        }

        /**
         * Applies the user text size preference. Sizes here are the base sizes used in
         * the layouts and are scaled by [BreatheWidgetPreferences.fontScale].
         * Bold text is applied per text with [styled], see the note there.
         */
        private fun applyTextPreferences(
            views: RemoteViews,
            layoutId: Int,
            preferences: BreatheWidgetPreferences,
        ) {
            val baseSizes = when (layoutId) {
                R.layout.widget_breathe_small -> intArrayOf(44, 13, 13, 10)
                R.layout.widget_breathe_medium -> intArrayOf(30, 13, 11, 10)
                else -> intArrayOf(46, 14, 12, 10)
            }
            val textIds = intArrayOf(
                R.id.widget_breathe_temperature,
                R.id.widget_breathe_city,
                R.id.widget_breathe_condition,
                R.id.widget_breathe_aqi_text
            )

            val scale = preferences.fontScale / 100f
            if (scale != 1f) {
                textIds.forEachIndexed { index, viewId ->
                    views.setTextViewTextSize(
                        viewId,
                        TypedValue.COMPLEX_UNIT_SP,
                        baseSizes[index] * scale
                    )
                }
            }
        }

        /**
         * RemoteViews cannot call `TextView#setTextAppearance` (and most other setters):
         * only methods annotated with @RemotableViewMethod are allowed, otherwise the
         * launcher throws ActionException and shows “Can’t load widget”.
         * A StyleSpan survives the RemoteViews parcel, so bold is applied this way.
         */
        private fun styled(text: CharSequence, bold: Boolean): CharSequence {
            if (!bold || text.isEmpty()) return text
            return SpannableString(text).apply {
                setSpan(StyleSpan(Typeface.BOLD), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        /**
         * Apple Weather-like atmospheric background:
         * clear day / clear night / overcast / golden hour.
         */
        @DrawableRes
        private fun resolveBackground(location: Location, weather: Weather): Int {
            val weatherCode = weather.current?.weatherCode ?: weather.today?.day?.weatherCode
            val isClearSky = weatherCode == null ||
                weatherCode == WeatherCode.CLEAR ||
                weatherCode == WeatherCode.PARTLY_CLOUDY
            if (!isClearSky) {
                return R.drawable.widget_breathe_bg_cloudy
            }
            if (!location.isDaylight) {
                return R.drawable.widget_breathe_bg_clear_night
            }
            val sunset = weather.today?.sun?.setDate
            if (sunset != null) {
                val untilSunset = sunset.time - System.currentTimeMillis()
                if (untilSunset in 0..GOLDEN_HOUR_WINDOW_MS) {
                    return R.drawable.widget_breathe_bg_sunset
                }
            }
            return R.drawable.widget_breathe_bg_clear_day
        }
    }
}
