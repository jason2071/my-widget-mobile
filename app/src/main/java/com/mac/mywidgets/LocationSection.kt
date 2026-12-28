package com.mac.mywidgets

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class LocationSection(
    private val activity: Activity,
    initialLat: Double,
    initialLon: Double,
    initialName: String,
    private val onChanged: (lat: Double, lon: Double, name: String) -> Unit
) {
    var lat: Double = initialLat
        private set
    var lon: Double = initialLon
        private set
    var name: String = initialName
        private set

    private var label: TextView? = null

    fun build(): LinearLayout {
        val ctx = activity
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        label = ctx.textView("ตำแหน่ง: $name", 14.5f, AppColors.text, "sans-serif-medium")
        root.addView(label)

        val locBtn = ctx.secondaryPill("ใช้ตำแหน่งปัจจุบัน", 14f) { requestLocation() }
        root.addView(
            locBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = ctx.dp(10f) }
        )

        val searchRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val searchInput = EditText(ctx).apply {
            hint = "ค้นหาเมือง เช่น เชียงใหม่"
            setHintTextColor(AppColors.textTertiary)
            setTextColor(AppColors.text)
            textSize = 14f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            background = ctx.roundBg(AppColors.field, 14f, AppColors.fieldStroke, 1f)
            setPadding(ctx.dp(14f), ctx.dp(12f), ctx.dp(14f), ctx.dp(12f))
            includeFontPadding = false
        }
        val searchBtn = ctx.secondaryPill("ค้นหา", 14f) { doSearch(searchInput.text.toString()) }
        searchRow.addView(
            searchInput,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = ctx.dp(8f) }
        )
        searchRow.addView(
            searchBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        root.addView(
            searchRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = ctx.dp(10f) }
        )
        return root
    }

    fun onRequestPermissionsResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode != REQ_LOCATION) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            resolveLocation()
        } else {
            activity.toast("ไม่ได้รับอนุญาตให้ใช้ตำแหน่ง")
        }
    }

    private fun requestLocation() {
        if (activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            resolveLocation()
        } else {
            activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveLocation() {
        if (activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = activity.getSystemService(Activity.LOCATION_SERVICE) as LocationManager
        var best: Location? = null
        for (provider in listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            try {
                val l = lm.getLastKnownLocation(provider)
                if (l != null && (best == null || l.time > best.time)) best = l
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        if (best != null) {
            onLocationFound(best)
            return
        }
        activity.toast("กำลังค้นหาตำแหน่ง...")
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, activity.mainExecutor) { loc ->
                    if (loc != null) onLocationFound(loc)
                    else activity.toast("หาตำแหน่งไม่สำเร็จ ลองเปิด GPS หรือค้นหาเมืองแทน")
                }
            } catch (e: Exception) {
                activity.toast("หาตำแหน่งไม่สำเร็จ ลองค้นหาเมืองแทน")
            }
        } else {
            activity.toast("หาตำแหน่งไม่สำเร็จ ลองเปิด GPS แล้วลองใหม่")
        }
    }

    private fun onLocationFound(loc: Location) {
        val newLat = loc.latitude
        val newLon = loc.longitude
        Thread {
            val resolved = reverseName(newLat, newLon)
            activity.runOnUiThread {
                if (activity.isFinishing) return@runOnUiThread
                applyLocation(newLat, newLon, resolved, "ตำแหน่ง: $resolved")
                activity.toast("ใช้ตำแหน่ง: $resolved")
            }
        }.start()
    }

    private fun applyLocation(newLat: Double, newLon: Double, newName: String, labelText: String) {
        lat = newLat
        lon = newLon
        name = newName
        label?.text = labelText
        onChanged(newLat, newLon, newName)
    }

    private fun reverseName(lat: Double, lon: Double): String {
        return try {
            @Suppress("DEPRECATION")
            val list = Geocoder(activity, Locale("th", "TH")).getFromLocation(lat, lon, 1)
            val a = list?.firstOrNull()
            val raw = a?.subLocality ?: a?.subAdminArea ?: a?.locality ?: a?.adminArea
            cleanArea(raw) ?: "ตำแหน่งของฉัน"
        } catch (e: Exception) {
            "ตำแหน่งของฉัน"
        }
    }

    private fun cleanArea(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .removePrefix("เขต")
            .removePrefix("แขวง")
            .removePrefix("อำเภอ")
            .removePrefix("ตำบล")
            .removePrefix("จังหวัด")
            .trim()
        return cleaned.ifBlank { raw }
    }

    private fun doSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            activity.toast("พิมพ์ชื่อเมืองก่อน")
            return
        }
        activity.toast("กำลังค้นหา...")
        Thread {
            val results = WeatherRepository.search(q)
            activity.runOnUiThread {
                if (activity.isFinishing) return@runOnUiThread
                if (results.isEmpty()) {
                    activity.toast("ไม่พบเมืองนี้ ลองพิมพ์ชื่อจังหวัดหรือชื่อภาษาอังกฤษ")
                    return@runOnUiThread
                }
                val labels = results.map { it.label }.toTypedArray()
                AlertDialog.Builder(activity)
                    .setTitle("เลือกเมือง")
                    .setItems(labels) { _, which ->
                        val p = results[which]
                        applyLocation(p.lat, p.lon, p.name, "ตำแหน่ง: ${p.label}")
                    }
                    .show()
            }
        }.start()
    }

    private companion object {
        const val REQ_LOCATION = 41
    }
}
