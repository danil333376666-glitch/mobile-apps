package com.cnc.calculator.data

import java.time.ZoneId
import java.util.Locale

internal data class ClockCity(val name: String, val zoneId: ZoneId, val countryCode: String) {
    val countryName: String = Locale.Builder().setRegion(countryCode).build().getDisplayCountry(russian)
}

private val russian = Locale.forLanguageTag("ru-RU")

internal object WorldClockCities {
    val defaults = listOf("Москва", "Лондон", "Нью-Йорк", "Токио")
    val cities = listOf(
        city("Москва", "Europe/Moscow", "RU"), city("Санкт-Петербург", "Europe/Moscow", "RU"),
        city("Калининград", "Europe/Kaliningrad", "RU"), city("Казань", "Europe/Moscow", "RU"),
        city("Самара", "Europe/Samara", "RU"), city("Екатеринбург", "Asia/Yekaterinburg", "RU"),
        city("Тюмень", "Asia/Yekaterinburg", "RU"), city("Челябинск", "Asia/Yekaterinburg", "RU"),
        city("Уфа", "Asia/Yekaterinburg", "RU"), city("Пермь", "Asia/Yekaterinburg", "RU"),
        city("Омск", "Asia/Omsk", "RU"), city("Новосибирск", "Asia/Novosibirsk", "RU"),
        city("Красноярск", "Asia/Krasnoyarsk", "RU"), city("Иркутск", "Asia/Irkutsk", "RU"),
        city("Якутск", "Asia/Yakutsk", "RU"), city("Хабаровск", "Asia/Vladivostok", "RU"),
        city("Владивосток", "Asia/Vladivostok", "RU"), city("Магадан", "Asia/Magadan", "RU"),
        city("Петропавловск-Камчатский", "Asia/Kamchatka", "RU"), city("Минск", "Europe/Minsk", "BY"),
        city("Киев", "Europe/Kyiv", "UA"), city("Рига", "Europe/Riga", "LV"),
        city("Таллин", "Europe/Tallinn", "EE"), city("Вильнюс", "Europe/Vilnius", "LT"),
        city("Тбилиси", "Asia/Tbilisi", "GE"), city("Ереван", "Asia/Yerevan", "AM"),
        city("Баку", "Asia/Baku", "AZ"), city("Астана", "Asia/Almaty", "KZ"),
        city("Алматы", "Asia/Almaty", "KZ"), city("Ташкент", "Asia/Tashkent", "UZ"),
        city("Бишкек", "Asia/Bishkek", "KG"), city("Душанбе", "Asia/Dushanbe", "TJ"),
        city("Стамбул", "Europe/Istanbul", "TR"), city("Афины", "Europe/Athens", "GR"),
        city("Берлин", "Europe/Berlin", "DE"), city("Париж", "Europe/Paris", "FR"),
        city("Лондон", "Europe/London", "GB"), city("Дублин", "Europe/Dublin", "IE"),
        city("Рим", "Europe/Rome", "IT"), city("Мадрид", "Europe/Madrid", "ES"),
        city("Лиссабон", "Europe/Lisbon", "PT"), city("Варшава", "Europe/Warsaw", "PL"),
        city("Прага", "Europe/Prague", "CZ"), city("Вена", "Europe/Vienna", "AT"),
        city("Стокгольм", "Europe/Stockholm", "SE"), city("Хельсинки", "Europe/Helsinki", "FI"),
        city("Осло", "Europe/Oslo", "NO"), city("Амстердам", "Europe/Amsterdam", "NL"),
        city("Цюрих", "Europe/Zurich", "CH"), city("Дубай", "Asia/Dubai", "AE"),
        city("Эр-Рияд", "Asia/Riyadh", "SA"), city("Тегеран", "Asia/Tehran", "IR"),
        city("Иерусалим", "Asia/Jerusalem", "IL"), city("Нью-Дели", "Asia/Kolkata", "IN"),
        city("Мумбаи", "Asia/Kolkata", "IN"), city("Катманду", "Asia/Kathmandu", "NP"),
        city("Дакка", "Asia/Dhaka", "BD"), city("Бангкок", "Asia/Bangkok", "TH"),
        city("Ханой", "Asia/Ho_Chi_Minh", "VN"), city("Сингапур", "Asia/Singapore", "SG"),
        city("Джакарта", "Asia/Jakarta", "ID"), city("Гонконг", "Asia/Hong_Kong", "HK"),
        city("Пекин", "Asia/Shanghai", "CN"), city("Шанхай", "Asia/Shanghai", "CN"),
        city("Сеул", "Asia/Seoul", "KR"), city("Токио", "Asia/Tokyo", "JP"),
        city("Манила", "Asia/Manila", "PH"), city("Каир", "Africa/Cairo", "EG"),
        city("Кейптаун", "Africa/Johannesburg", "ZA"), city("Найроби", "Africa/Nairobi", "KE"),
        city("Касабланка", "Africa/Casablanca", "MA"), city("Нью-Йорк", "America/New_York", "US"),
        city("Вашингтон", "America/New_York", "US"), city("Майами", "America/New_York", "US"),
        city("Торонто", "America/Toronto", "CA"), city("Чикаго", "America/Chicago", "US"),
        city("Денвер", "America/Denver", "US"), city("Лос-Анджелес", "America/Los_Angeles", "US"),
        city("Ванкувер", "America/Vancouver", "CA"), city("Мехико", "America/Mexico_City", "MX"),
        city("Анкоридж", "America/Anchorage", "US"), city("Гонолулу", "Pacific/Honolulu", "US"),
        city("Богота", "America/Bogota", "CO"), city("Лима", "America/Lima", "PE"),
        city("Сан-Паулу", "America/Sao_Paulo", "BR"), city("Буэнос-Айрес", "America/Argentina/Buenos_Aires", "AR"),
        city("Сантьяго", "America/Santiago", "CL"), city("Сидней", "Australia/Sydney", "AU"),
        city("Мельбурн", "Australia/Melbourne", "AU"), city("Аделаида", "Australia/Adelaide", "AU"),
        city("Перт", "Australia/Perth", "AU"), city("Окленд", "Pacific/Auckland", "NZ")
    ).filterNotNull()

    val byName = cities.associateBy { it.name }

    private fun city(name: String, id: String, country: String): ClockCity? {
        val zone = runCatching { ZoneId.of(id) }.getOrNull()
            ?: if (id == "Europe/Kyiv") runCatching { ZoneId.of("Europe/Kiev") }.getOrNull() else null
        return zone?.let { ClockCity(name, it, country) }
    }
}
