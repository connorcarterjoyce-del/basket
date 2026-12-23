package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R
import com.example.data.model.UkSupermarket
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object BasketFormatters {
    fun gbp(amount: Double): String = String.format(Locale.UK, "£%.2f", amount)

    fun recipeDrawableRes(imageKey: String): Int = when (imageKey.lowercase()) {
        "curry" -> R.drawable.img_recipe_curry
        "salmon" -> R.drawable.img_recipe_salmon
        "pasta" -> R.drawable.img_recipe_pasta
        "ramen" -> R.drawable.img_recipe_ramen
        else -> R.drawable.img_hero_banner
    }

    fun currentWeekMondayIso(): String {
        val cal = Calendar.getInstance(Locale.UK)
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(cal.time)
    }

    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val dayFullLabels = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    fun todayDayIndex(): Int {
        val cal = Calendar.getInstance(Locale.UK)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun formatDateShort(ms: Long): String = SimpleDateFormat("d MMM", Locale.UK).format(Date(ms))

    fun daysUntil(expiryMs: Long): Long =
        TimeUnit.MILLISECONDS.toDays(expiryMs - System.currentTimeMillis())

    fun celsiusToFahrenheit(c: Int): Int = ((c * 9.0) / 5.0 + 32).toInt()

    fun sharePlainText(context: Context, title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun openSupermarketSearch(context: Context, store: UkSupermarket, query: String) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = String.format(store.searchUrlTemplate, encoded)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
