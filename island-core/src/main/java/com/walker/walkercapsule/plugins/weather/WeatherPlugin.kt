package com.walker.walkercapsule.plugins.weather

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.walker.walkercapsule.data.IslandSettings
import com.walker.walkercapsule.model.CompactCell
import com.walker.walkercapsule.model.CompactPlacement
import com.walker.walkercapsule.model.ExpandedContent
import com.walker.walkercapsule.model.IslandItem
import com.walker.walkercapsule.model.IslandPriority
import com.walker.walkercapsule.model.LineContent
import com.walker.walkercapsule.plugins.BaseIslandPlugin
import com.walker.walkercapsule.ui.IslandTextStyles
import com.walker.walkercapsule.ui.components.CameraRow
import com.walker.walkercapsule.ui.components.RollingText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Weather from Walker Climate's shared provider (weather_json), like Walker Island.
 *  Publishes nothing when Climate isn't installed or its READ_WEATHER
 *  permission hasn't been granted. */
class WeatherPlugin : BaseIslandPlugin() {
    override val id = "weather"

    override val settingKeys = setOf(IslandSettings.KEY_ISLAND_SHOW_WEATHER)

    private var pollJob: Job? = null

    override fun onStart() {
        pollJob = ctx?.scope?.launch {
            while (true) {
                publishWeather()
                delay(15 * 60_000L)
            }
        }
    }

    override fun onStop() {
        pollJob?.cancel()
        pollJob = null
    }

    override fun refresh() {
        ctx?.scope?.launch { publishWeather() }
    }

    private fun loadClimateJson(): JSONObject? = runCatching {
        val bundle = context.contentResolver.call(
            Uri.parse("content://com.walker.walkerclimate.weather"), "weather_json", null, null
        ) ?: return null
        val text = bundle.getString("json") ?: return null
        JSONObject(text).takeIf { it.length() > 0 }
    }.getOrNull()

    private suspend fun publishWeather() {
        if (ctx == null || !settings.isIslandShowWeatherEnabled()) {
            publish(null)
            return
        }
        val root = withContext(Dispatchers.IO) { loadClimateJson() } ?: run {
            publish(null)
            return
        }
        val cur = root.optJSONObject("currently") ?: run {
            publish(null)
            return
        }
        val temp = cur.optString("temperature").toDoubleOrNull()
        val summary = cur.optString("summary").ifBlank { cur.optString("icon") }
        val emoji = weatherEmoji(cur.optString("icon"))
        val tempText = temp?.let { "${it.roundToInt()}°" } ?: "—"
        val place = root.optString("placeName")
        val daily0 = root.optJSONArray("daily")?.optJSONObject(0)
        val hl = daily0?.let { d ->
            val hi = if (d.isNull("tempHigh")) "—" else d.optDouble("tempHigh").roundToInt().toString()
            val lo = if (d.isNull("tempLow")) "—" else d.optDouble("tempLow").roundToInt().toString()
            "H $hi° L $lo°"
        } ?: ""
        val feels = cur.optString("apparentTemperature").toDoubleOrNull()
        val humidity = cur.optString("humidity").toDoubleOrNull()
        val hourlyLines = mutableListOf<String>()
        root.optJSONArray("hourly")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 6)) {
                val h = arr.optJSONObject(i) ?: continue
                val t = SimpleDateFormat("h a", Locale.getDefault())
                    .format(java.util.Date(h.optLong("epoch") * 1000))
                val ht = if (h.isNull("temperature")) "—" else "${h.optDouble("temperature").roundToInt()}°"
                val hRain = h.optString("precipProbability").toDoubleOrNull()
                    ?.let { " · ${(it * 100).roundToInt()}%" } ?: ""
                hourlyLines += "$t  ${weatherEmoji(h.optString("icon"))} $ht$hRain"
            }
        }
        val detailParts = mutableListOf<String>()
        if (cur.has("uvIndex") && !cur.isNull("uvIndex")) {
            detailParts += "UV ${cur.optDouble("uvIndex").roundToInt()}"
        }
        cur.optString("windSpeed").toDoubleOrNull()?.let { detailParts += "${(it * 3.6).roundToInt()} km/h" }
        cur.optString("precipProbability").toDoubleOrNull()?.let { detailParts += "${(it * 100).roundToInt()}% rain" }
        val sunFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        daily0?.optLong("sunriseEpoch")?.takeIf { it > 0 }?.let { epoch ->
            detailParts += "↑ ${sunFormat.format(java.util.Date(epoch * 1000))}"
        }
        daily0?.optLong("sunsetEpoch")?.takeIf { it > 0 }?.let { epoch ->
            detailParts += "↓ ${sunFormat.format(java.util.Date(epoch * 1000))}"
        }
        val detailLine = detailParts.joinToString(" · ")
        val alerts = mutableListOf<String>()
        root.optJSONArray("alerts")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("title")?.takeIf { it.isNotBlank() }?.let { alerts += it }
            }
        }
        val titleLine = listOf(place, summary).filter { it.isNotBlank() }.joinToString(" · ")
        publish(
            IslandItem(
                key = ITEM_KEY,
                priority = IslandPriority.WEATHER,
                placement = CompactPlacement.Dynamic,
                compact = listOf(
                    CompactCell("weather.icon") { Text(emoji, style = IslandTextStyles.compact) },
                    CompactCell("weather.temp") { RollingText(tempText) },
                ),
                line = LineContent(
                    icon = { Text(emoji, style = IslandTextStyles.compact) },
                    start = titleLine,
                    end = hl,
                ),
                expanded = ExpandedContent { scope ->
                    Column(
                        Modifier
                            .padding(scope.spec.expandedOutset)
                            .padding(top = scope.spec.expandedTopPadding, bottom = scope.spec.expandedBottomPadding)
                    ) {
                        scope.CameraRow(
                            start = { Text("$emoji $tempText", style = IslandTextStyles.title) },
                            end = { Text(hl, style = IslandTextStyles.body) },
                        )
                        Text(
                            titleLine.ifBlank { "Weather" },
                            style = IslandTextStyles.title,
                        )
                        Text(
                            tempText + (feels?.let { " · feels ${it.roundToInt()}°" } ?: "") +
                                (humidity?.let { " · ${(it * 100).toInt()}% humidity" } ?: ""),
                            style = IslandTextStyles.body,
                        )
                        if (detailLine.isNotBlank()) {
                            Text(detailLine, style = IslandTextStyles.body)
                        }
                        alerts.forEach { alert ->
                            Spacer(Modifier.height(6.dp))
                            Text("⚠️ $alert", style = IslandTextStyles.body.copy(color = Color(0xFFFF8A80)))
                        }
                        if (hourlyLines.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            hourlyLines.forEach { Text(it, style = IslandTextStyles.body) }
                        }
                    }
                },
                dismissible = false,
            ),
        )
    }

    companion object {
        const val ITEM_KEY = "weather"
    }
}

private fun weatherEmoji(icon: String): String = when (icon.lowercase(Locale.ROOT).replace('-', '_')) {
    "clear_day" -> "☀️"
    "clear_night" -> "🌙"
    "partly_cloudy_day" -> "⛅"
    "partly_cloudy_night" -> "☁️"
    "cloudy", "overcast" -> "☁️"
    "rain", "drizzle" -> "🌧️"
    "snow", "sleet", "hail" -> "❄️"
    "thunderstorm" -> "⛈️"
    "fog" -> "🌫️"
    "wind" -> "💨"
    else -> "🌡️"
}
