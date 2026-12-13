package si.farmshare.util

import android.content.Context
import android.location.Location
import android.view.View
import android.widget.Toast
import com.google.firebase.Timestamp
import si.farmshare.FarmShareApp
import si.farmshare.R
import si.farmshare.data.Units
import java.text.SimpleDateFormat
import java.util.Date

object Format {
    private val locale get() = AppLanguage.locale
    private val dateFmt get() = SimpleDateFormat(if (AppLanguage.isSlovenian) "d. M. yyyy" else "d MMM yyyy", locale)

    fun price(value: Double): String =
        if (AppLanguage.isSlovenian) String.format(locale, "%.2f €", value) else String.format(locale, "€%.2f", value)

    fun priceWhole(value: Double): String =
        if (AppLanguage.isSlovenian) String.format(locale, "%.0f €", value) else String.format(locale, "€%.0f", value)

    fun qty(value: Double): String {
        if (value % 1.0 == 0.0) return value.toLong().toString()
        val separator = if (AppLanguage.isSlovenian) ',' else '.'
        return String.format(locale, "%.2f", value).trimEnd('0').trimEnd(separator)
    }

    fun qty(value: Double, unit: String): String = "${qty(value)} ${unit(unit)}"

    fun unit(unit: String): String = Units.label(unit)

    fun date(ts: Timestamp?): String = ts?.let { dateFmt.format(it.toDate()) } ?: "–"

    fun date(date: Date): String = dateFmt.format(date)

    fun distance(meters: Float): String =
        if (meters < 1000) "${meters.toInt()} m" else String.format(locale, "%.1f km", meters / 1000f)

    fun distanceBetween(from: Location?, lat: Double?, lng: Double?): Float? {
        if (from == null || lat == null || lng == null) return null
        val out = FloatArray(1)
        Location.distanceBetween(from.latitude, from.longitude, lat, lng, out)
        return out[0]
    }

    fun stars(rating: Int): String {
        val r = rating.coerceIn(0, 5)
        return "★".repeat(r) + "☆".repeat(5 - r)
    }

    fun rating(value: Double): String = String.format(locale, "%.1f", value)

    fun monthShort(date: Date): String = SimpleDateFormat("LLL", locale).format(date)

    fun parseNumber(text: String?): Double? = text?.trim()?.replace(',', '.')?.toDoubleOrNull()
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun View.visible(show: Boolean) {
    visibility = if (show) View.VISIBLE else View.GONE
}

fun Throwable.userMessage(): String = message ?: FarmShareApp.strings.getString(R.string.err_generic)
