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

import android.content.Context
import org.breezyweather.domain.settings.ConfigStore

/**
 * User-adjustable appearance of the Breathe Weather widget.
 * Stored globally (all Breathe widget instances share it), like the other widgets
 * of the app store their configuration.
 */
data class BreatheWidgetPreferences(
    val fontScale: Int = DEFAULT_FONT_SCALE,
    val bold: Boolean = false,
    val glass: Boolean = false,
    val blur: Int = DEFAULT_BLUR,
    val glassOpacity: Int = DEFAULT_GLASS_OPACITY,
) {
    companion object {
        const val MIN_FONT_SCALE = 80
        const val DEFAULT_FONT_SCALE = 100
        const val MAX_FONT_SCALE = 140

        const val MIN_BLUR = 0
        const val DEFAULT_BLUR = 55
        const val MAX_BLUR = 100

        const val MIN_GLASS_OPACITY = 20
        const val DEFAULT_GLASS_OPACITY = 75
        const val MAX_GLASS_OPACITY = 100
    }
}

object BreatheWidgetSettings {

    private const val STORE_NAME = "breathe_widget_settings"
    private const val KEY_FONT_SCALE = "font_scale"
    private const val KEY_BOLD = "bold"
    private const val KEY_GLASS = "glass"
    private const val KEY_BLUR = "glass_blur"
    private const val KEY_GLASS_OPACITY = "glass_opacity"

    fun read(context: Context): BreatheWidgetPreferences {
        val store = ConfigStore(context, STORE_NAME)
        return BreatheWidgetPreferences(
            fontScale = store.getInt(KEY_FONT_SCALE, BreatheWidgetPreferences.DEFAULT_FONT_SCALE)
                .coerceIn(BreatheWidgetPreferences.MIN_FONT_SCALE, BreatheWidgetPreferences.MAX_FONT_SCALE),
            bold = store.getBoolean(KEY_BOLD, false),
            glass = store.getBoolean(KEY_GLASS, false),
            blur = store.getInt(KEY_BLUR, BreatheWidgetPreferences.DEFAULT_BLUR)
                .coerceIn(BreatheWidgetPreferences.MIN_BLUR, BreatheWidgetPreferences.MAX_BLUR),
            glassOpacity = store.getInt(KEY_GLASS_OPACITY, BreatheWidgetPreferences.DEFAULT_GLASS_OPACITY)
                .coerceIn(BreatheWidgetPreferences.MIN_GLASS_OPACITY, BreatheWidgetPreferences.MAX_GLASS_OPACITY)
        )
    }

    fun write(context: Context, preferences: BreatheWidgetPreferences) {
        ConfigStore(context, STORE_NAME).edit()
            .putInt(
                KEY_FONT_SCALE,
                preferences.fontScale.coerceIn(
                    BreatheWidgetPreferences.MIN_FONT_SCALE,
                    BreatheWidgetPreferences.MAX_FONT_SCALE
                )
            )
            .putBoolean(KEY_BOLD, preferences.bold)
            .putBoolean(KEY_GLASS, preferences.glass)
            .putInt(
                KEY_BLUR,
                preferences.blur.coerceIn(
                    BreatheWidgetPreferences.MIN_BLUR,
                    BreatheWidgetPreferences.MAX_BLUR
                )
            )
            .putInt(
                KEY_GLASS_OPACITY,
                preferences.glassOpacity.coerceIn(
                    BreatheWidgetPreferences.MIN_GLASS_OPACITY,
                    BreatheWidgetPreferences.MAX_GLASS_OPACITY
                )
            )
            .apply()
    }
}
