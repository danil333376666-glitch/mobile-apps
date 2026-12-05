package com.cnc.calculator.model

import androidx.annotation.DrawableRes
import com.cnc.calculator.R

enum class WorkshopModuleId {
    RPM_G50,
    THREAD,
    KNURLING,
    MASS,
    TOLERANCES,
    MATERIALS,
    QUICK_CALC,
    HAAS_ST10,
    BATCH_TIME,
    BAR_CUT,
    UNIT_PRICE,
    RENOVATION,
    DATES,
    TIMERS,
    TRIP_COST,
    PHOTO_PRINT,
    WORLD_TIME
}

enum class WorkshopBottomTab(val title: String) {
    HOME("Мастерская"),
    REFERENCE("Справочник"),
    CNC("ЧПУ"),
    FAVORITES("Избранное")
}

data class WorkshopModule(
    val id: WorkshopModuleId,
    val title: String,
    val subtitle: String,
    @DrawableRes val imageRes: Int
)

object WorkshopRegistry {
    val cncModules: List<WorkshopModule> = listOf(
        WorkshopModule(
            id = WorkshopModuleId.RPM_G50,
            title = "Обороты G50",
            subtitle = "Скорость резания Vc, обороты шпинделя и лимит G50",
            imageRes = R.drawable.ws_rpm_g50
        ),
        WorkshopModule(
            id = WorkshopModuleId.THREAD,
            title = "Резьба",
            subtitle = "Наружная и внутренняя резьба, шаги и проходы",
            imageRes = R.drawable.ws_thread
        ),
        WorkshopModule(
            id = WorkshopModuleId.KNURLING,
            title = "Накатка",
            subtitle = "Диаметр заготовки под прямую и сетчатую накатку",
            imageRes = R.drawable.ws_knurling
        ),
        WorkshopModule(
            id = WorkshopModuleId.MASS,
            title = "Масса",
            subtitle = "Расчёт веса кругляка, трубы, шестигранника и плиты",
            imageRes = R.drawable.ws_mass
        ),
        WorkshopModule(
            id = WorkshopModuleId.TOLERANCES,
            title = "Допуски",
            subtitle = "Допуски и посадки валов и отверстий (IT, H7/g6)",
            imageRes = R.drawable.ws_tolerances
        ),
        WorkshopModule(
            id = WorkshopModuleId.MATERIALS,
            title = "Материалы",
            subtitle = "Стали, нержавейка, латунь, бронза и алюминий",
            imageRes = R.drawable.ws_materials
        ),
        WorkshopModule(
            id = WorkshopModuleId.QUICK_CALC,
            title = "Быстрые расчеты",
            subtitle = "Фаски, конусы, подача, время цикла и формулы ЧПУ",
            imageRes = R.drawable.ws_quick_calc
        ),
        WorkshopModule(
            id = WorkshopModuleId.HAAS_ST10,
            title = "Haas ST10",
            subtitle = "Макросы, привязка щупом, G-коды и заметки станка",
            imageRes = R.drawable.ws_haas_st10
        ),
        WorkshopModule(
            id = WorkshopModuleId.BATCH_TIME,
            title = "Время партии",
            subtitle = "Длительность партии и выпуск за смену",
            imageRes = R.drawable.ws_batch_time
        ),
        WorkshopModule(
            id = WorkshopModuleId.BAR_CUT,
            title = "Раскрой прутка",
            subtitle = "Заготовки из прутка, расход и остаток",
            imageRes = R.drawable.ws_bar_cut
        )
    )

    val everydayModules = listOf(
        WorkshopModule(WorkshopModuleId.UNIT_PRICE, "Что дешевле?", "Сравнение цен за килограмм, литр или штуку", R.drawable.life_price),
        WorkshopModule(WorkshopModuleId.RENOVATION, "Ремонт", "Краска, обои и напольные покрытия", R.drawable.life_repair),
        WorkshopModule(WorkshopModuleId.DATES, "Даты и сроки", "Разница между датами и календарный сдвиг", R.drawable.life_dates),
        WorkshopModule(WorkshopModuleId.TIMERS, "Таймеры", "Несколько таймеров с названиями", R.drawable.life_timers),
        WorkshopModule(WorkshopModuleId.PHOTO_PRINT, "Фото для печати", "Формат, кадрирование и качество", R.drawable.life_print),
        WorkshopModule(WorkshopModuleId.WORLD_TIME, "Время в городах", "Сравнение времени в разных часовых поясах", R.drawable.life_world),
        WorkshopModule(WorkshopModuleId.TRIP_COST, "Расходы на поездку", "Топливо и стоимость на человека", R.drawable.life_trip)
    )

    val modules = cncModules + everydayModules
}
