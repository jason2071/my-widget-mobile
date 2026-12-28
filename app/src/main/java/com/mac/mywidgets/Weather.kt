package com.mac.mywidgets

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

enum class WeatherKind { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

object Wmo {
    fun kind(code: Int): WeatherKind = when (code) {
        0 -> WeatherKind.CLEAR
        1, 2 -> WeatherKind.PARTLY
        3 -> WeatherKind.CLOUDY
        45, 48 -> WeatherKind.FOG
        51, 53, 55, 56, 57 -> WeatherKind.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
        95, 96, 99 -> WeatherKind.STORM
        else -> WeatherKind.CLOUDY
    }

    fun desc(code: Int): String = when (code) {
        0 -> "แจ่มใส"
        1 -> "มีเมฆบางส่วน"
        2 -> "มีเมฆเป็นส่วนมาก"
        3 -> "เมฆมาก"
        45, 48 -> "มีหมอก"
        51, 53, 55, 56, 57 -> "ฝนปรอย"
        61 -> "ฝนตกเล็กน้อย"
        63 -> "ฝนตกปานกลาง"
        65 -> "ฝนตกหนัก"
        66, 67 -> "ฝนเยือกแข็ง"
        71, 73, 75, 77 -> "หิมะตก"
        80 -> "ฝนซู่เล็กน้อย"
        81 -> "ฝนซู่ปานกลาง"
        82 -> "ฝนซู่หนัก"
        85, 86 -> "หิมะตกหนัก"
        95 -> "พายุฟ้าคะนอง"
        96, 99 -> "พายุฝนฟ้าคะนอง"
        else -> "มีเมฆมาก"
    }
}

data class Place(
    val name: String,
    val label: String,
    val lat: Double,
    val lon: Double
)

data class DayForecast(
    val date: LocalDate,
    val code: Int,
    val hi: Int,
    val lo: Int,
    val rainProb: Int
)

data class WeeklyForecast(
    val current: WeatherNow,
    val feelsLike: Int,
    val humidity: Int,
    val windKmh: Double,
    val days: List<DayForecast>,
    val fetchedAt: Long
)

object WeeklyCodec {
    fun encode(w: WeeklyForecast): String {
        val root = JSONObject()
        root.put("fetchedAt", w.fetchedAt)
        root.put("feelsLike", w.feelsLike)
        root.put("humidity", w.humidity)
        root.put("wind", w.windKmh)
        root.put(
            "current",
            JSONObject()
                .put("temp", w.current.temp)
                .put("hi", w.current.hi)
                .put("lo", w.current.lo)
                .put("code", w.current.code)
                .put("isDay", w.current.isDay)
        )
        val arr = JSONArray()
        for (d in w.days) {
            arr.put(
                JSONObject()
                    .put("date", d.date.toString())
                    .put("code", d.code)
                    .put("hi", d.hi)
                    .put("lo", d.lo)
                    .put("rain", d.rainProb)
            )
        }
        root.put("days", arr)
        return root.toString()
    }

    fun decode(json: String?): WeeklyForecast? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            val cur = root.getJSONObject("current")
            val current = WeatherNow(
                temp = cur.getInt("temp"),
                hi = cur.getInt("hi"),
                lo = cur.getInt("lo"),
                code = cur.getInt("code"),
                isDay = cur.getBoolean("isDay")
            )
            val arr = root.getJSONArray("days")
            val days = ArrayList<DayForecast>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                days.add(
                    DayForecast(
                        date = LocalDate.parse(o.getString("date")),
                        code = o.getInt("code"),
                        hi = o.getInt("hi"),
                        lo = o.getInt("lo"),
                        rainProb = o.optInt("rain", 0)
                    )
                )
            }
            WeeklyForecast(
                current = current,
                feelsLike = root.optInt("feelsLike", current.temp),
                humidity = root.optInt("humidity", 0),
                windKmh = root.optDouble("wind", 0.0),
                days = days,
                fetchedAt = root.optLong("fetchedAt", 0L)
            )
        } catch (e: Exception) {
            null
        }
    }
}

object WeatherRepository {
    const val FRESH_MS = 20 * 60 * 1000L
    private const val AGENT = "MyWidgets/1.0 (Android)"

    fun refreshIfStale(context: Context, force: Boolean = false): Boolean {
        val store = WidgetStore(context)
        if (!force && store.hasWeather && store.weeklyJson != null &&
            System.currentTimeMillis() - store.weatherFetchedAt < FRESH_MS
        ) {
            return true
        }
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${store.lat}&longitude=${store.lon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=7"
        val body = httpGet(url) ?: return false
        return try {
            val root = JSONObject(body)
            val cur = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val times = daily.getJSONArray("time")
            val codes = daily.getJSONArray("weather_code")
            val maxs = daily.getJSONArray("temperature_2m_max")
            val mins = daily.getJSONArray("temperature_2m_min")
            val rains = daily.optJSONArray("precipitation_probability_max")
            val count = times.length()
            val days = ArrayList<DayForecast>(count)
            for (i in 0 until count) {
                days.add(
                    DayForecast(
                        date = LocalDate.parse(times.getString(i)),
                        code = codes.getInt(i),
                        hi = Math.round(maxs.getDouble(i)).toInt(),
                        lo = Math.round(mins.getDouble(i)).toInt(),
                        rainProb = rains?.optInt(i, 0) ?: 0
                    )
                )
            }
            if (days.isEmpty()) return false
            val current = WeatherNow(
                temp = Math.round(cur.getDouble("temperature_2m")).toInt(),
                hi = days[0].hi,
                lo = days[0].lo,
                code = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1
            )
            val now = System.currentTimeMillis()
            val weekly = WeeklyForecast(
                current = current,
                feelsLike = Math.round(cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m"))).toInt(),
                humidity = Math.round(cur.optDouble("relative_humidity_2m", 0.0)).toInt(),
                windKmh = cur.optDouble("wind_speed_10m", 0.0),
                days = days,
                fetchedAt = now
            )
            store.putWeather(current)
            store.weeklyJson = WeeklyCodec.encode(weekly)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun cachedWeekly(context: Context): WeeklyForecast? =
        WeeklyCodec.decode(WidgetStore(context).weeklyJson)

    fun search(query: String): List<Place> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        if (q.isEmpty()) return emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=th&format=json"
        val body = httpGet(url) ?: return emptyList()
        return try {
            val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
            val out = ArrayList<Place>(results.length())
            for (i in 0 until results.length()) {
                val o = results.getJSONObject(i)
                val name = o.getString("name")
                val admin = o.optString("admin1")
                val country = o.optString("country")
                val label = listOf(name, admin, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
                out.add(Place(name, label, o.getDouble("latitude"), o.getDouble("longitude")))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun httpGet(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                setRequestProperty("User-Agent", AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}
