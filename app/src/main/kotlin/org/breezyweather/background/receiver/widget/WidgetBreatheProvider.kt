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

package org.breezyweather.background.receiver.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import breezyweather.data.location.LocationRepository
import breezyweather.data.weather.WeatherRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.breezyweather.remoteviews.presenters.BreatheWidgetIMP
import javax.inject.Inject

/**
 * Receives widget lifecycle events (and the system 30-minute tick), reads the
 * already cached weather from the local database and re-renders the widget.
 * No network access happens here.
 */
@AndroidEntryPoint
class WidgetBreatheProvider : AppWidgetProvider() {

    @Inject
    lateinit var locationRepository: LocationRepository

    @Inject
    lateinit var weatherRepository: WeatherRepository

    @OptIn(DelicateCoroutinesApi::class)
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        if (!BreatheWidgetIMP.isInUse(context)) return
        GlobalScope.launch(Dispatchers.IO) {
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
            BreatheWidgetIMP.updateWidgetView(context, locationWithWeather)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }
}
