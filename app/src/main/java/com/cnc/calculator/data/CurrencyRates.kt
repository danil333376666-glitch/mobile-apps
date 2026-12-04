package com.cnc.calculator.data

import android.content.Context
import org.xml.sax.InputSource
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

private val cbrZone = ZoneId.of("Europe/Moscow")
private val requestDateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
private val responseDateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val currencyCode = Regex("[A-Z]{3}")

private fun cbrDate(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(cbrZone).toLocalDate()

internal data class CurrencyRates(val date: LocalDate, val rublesPerUnit: Map<String, Double>) {
    fun convert(amount: Double, from: String, to: String): Double? {
        val source = rublesPerUnit[from.uppercase(Locale.ROOT)] ?: return null
        val target = rublesPerUnit[to.uppercase(Locale.ROOT)] ?: return null
        return (amount * (source / target)).takeIf(Double::isFinite)
    }
}

internal data class SavedCurrencyRates(val rates: CurrencyRates, val fetchedAt: Long) {
    fun isRecent(now: Long): Boolean =
        now - fetchedAt in 0 until 60 * 60 * 1000L && cbrDate(now) == cbrDate(fetchedAt)
}

internal class CurrencyRateRepository(context: Context) {
    private val cache = context.getSharedPreferences("currency_rates_cbr", Context.MODE_PRIVATE)

    fun readCache(): SavedCurrencyRates? {
        val xml = cache.getString("response", null) ?: return null
        return runCatching { SavedCurrencyRates(parseCurrencyRates(xml), cache.getLong("fetched_at", 0L)) }
            .getOrNull()
    }

    fun refresh(): SavedCurrencyRates {
        val requestedAt = System.currentTimeMillis()
        val day = cbrDate(requestedAt)
        val connection = URL("https://www.cbr.ru/scripts/XML_daily.asp?date_req=${day.format(requestDateFormat)}")
            .openConnection() as HttpURLConnection
        val bytes = try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/xml, text/xml")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() + read > 256 * 1024) throw IOException("XML response is too large")
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }

        val header = bytes.copyOfRange(0, minOf(bytes.size, 160)).toString(Charsets.ISO_8859_1)
        val charset = if (header.contains("windows-1251", ignoreCase = true)) charset("windows-1251") else Charsets.UTF_8
        val xml = bytes.toString(charset)
        val rates = parseCurrencyRates(xml)
        require(!rates.date.isAfter(day))
        return synchronized(cache) {
            val existing = readCache()
            if (existing != null && rates.date.isBefore(existing.rates.date)) return@synchronized existing
            val saved = SavedCurrencyRates(rates, requestedAt)
            cache.edit().putString("response", xml).putLong("fetched_at", saved.fetchedAt).apply()
            saved
        }
    }
}

internal fun parseCurrencyRates(xml: String): CurrencyRates {
    require(!xml.contains("<!DOCTYPE", ignoreCase = true))
    val builder = DocumentBuilderFactory.newInstance().newDocumentBuilder()
    builder.setEntityResolver { _, _ -> throw IOException("External XML entity") }
    val root = builder.parse(InputSource(StringReader(xml.removePrefix("\uFEFF")))).documentElement
    require(root.tagName == "ValCurs")
    val date = LocalDate.parse(root.getAttribute("Date"), responseDateFormat)
    val rates = mutableMapOf("RUB" to 1.0)
    val entries = root.getElementsByTagName("Valute")
    for (index in 0 until entries.length) {
        val entry = entries.item(index) as org.w3c.dom.Element
        fun field(name: String): String = entry.getElementsByTagName(name).item(0)?.textContent?.trim().orEmpty()
        val code = field("CharCode")
        val nominal = field("Nominal").toIntOrNull() ?: continue
        val value = field("Value").replace(',', '.').toDoubleOrNull() ?: continue
        if (code.matches(currencyCode) && code != "RUB" && nominal > 0 && value.isFinite() && value > 0.0) {
            rates[code] = value / nominal
        }
    }
    require(listOf("USD", "EUR", "CNY", "GBP", "KZT", "BYN", "TRY", "AED").all(rates::containsKey))
    return CurrencyRates(date, rates.toMap())
}
