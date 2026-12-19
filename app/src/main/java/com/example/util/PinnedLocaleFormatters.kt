package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Pins numeric formatting outputs to Latin ASCII digits ('0'..'9') and '.' decimal separators
 * under any active device/app locale (including plain "ar" or "ar_EG").
 * Month, weekday, and AM/PM names continue to follow the active UI locale.
 */
object PinnedLocaleFormatters {
    val NUMBER_LOCALE: Locale = Locale.US

    private val latinDecimalSymbols: DecimalFormatSymbols
        get() = DecimalFormatSymbols(NUMBER_LOCALE)

    fun formatNumber(pattern: String, vararg args: Any?): String =
        String.format(NUMBER_LOCALE, pattern, *args)

    fun formatInteger(value: Long): String =
        NumberFormat.getIntegerInstance(NUMBER_LOCALE).format(value)

    fun formatInteger(value: Int): String =
        NumberFormat.getIntegerInstance(NUMBER_LOCALE).format(value)

    fun formatDecimal(value: Double, decimals: Int, trimTrailingZero: Boolean = false): String {
        val pattern = if (decimals <= 0) {
            "0"
        } else {
            val frac = if (trimTrailingZero) "#".repeat(decimals) else "0".repeat(decimals)
            "0.$frac"
        }
        return DecimalFormat(pattern, latinDecimalSymbols).format(value)
    }

    fun formatDecimalFixed(value: Double, pattern: String): String =
        DecimalFormat(pattern, latinDecimalSymbols).format(value)

    fun dateOfPattern(pattern: String, displayLocale: Locale = AppLocaleHolder.current): DateTimeFormatter =
        DateTimeFormatter.ofPattern(pattern, displayLocale)
            .withDecimalStyle(DecimalStyle.STANDARD)

    fun localizedDate(dateStyle: FormatStyle, displayLocale: Locale = AppLocaleHolder.current): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(dateStyle)
            .withLocale(displayLocale)
            .withDecimalStyle(DecimalStyle.STANDARD)

    fun localizedDateTime(
        dateStyle: FormatStyle,
        timeStyle: FormatStyle,
        displayLocale: Locale = AppLocaleHolder.current
    ): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(dateStyle, timeStyle)
            .withLocale(displayLocale)
            .withDecimalStyle(DecimalStyle.STANDARD)
}
