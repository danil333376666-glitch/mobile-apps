package com.cnc.calculator.data

import com.cnc.calculator.data.MaterialGroupId.*

internal val additionalWorkshopMaterials = listOf(
    extraMaterial("c15e", CARBON_STEEL, "C15E", "1.1141 / EN 10084", 7.85, "Цементуемая сталь для пальцев и втулок."),
    extraMaterial("c35e", CARBON_STEEL, "C35E", "1.1181 / EN 10083", 7.85, "Среднеуглеродистая сталь для деталей общего машиностроения."),
    extraMaterial("16mncr5", CARBON_STEEL, "16MnCr5", "1.7131 / EN 10084", 7.85, "Цементуемая сталь для шестерён и валов."),
    extraMaterial("25crmo4", CARBON_STEEL, "25CrMo4", "1.7218 / EN 10083", 7.85, "Хромомолибденовая сталь для нагруженных деталей."),
    extraMaterial("duplex2205", STAINLESS_STEEL, "Duplex 2205", "1.4462 / UNS S32205", 7.8, "Дуплексная нержавеющая сталь для насосных и трубопроводных деталей."),
    extraMaterial("superduplex2507", STAINLESS_STEEL, "Super Duplex 2507", "1.4410 / UNS S32750", 7.8, "Супердуплексная сталь для агрессивных хлоридных сред."),
    extraMaterial("904l", STAINLESS_STEEL, "904L", "1.4539 / UNS N08904", 8.0, "Высоколегированная аустенитная сталь для химического оборудования."),
    extraMaterial("17_4ph", STAINLESS_STEEL, "17-4 PH", "1.4542 / UNS S17400 / AISI 630", 7.75, "Дисперсионно-твердеющая нержавеющая сталь. Режимы обработки зависят от состояния старения."),
    extraMaterial("a2", TOOL_STEEL, "AISI A2", "1.2363 / X100CrMoV5", 7.86, "Инструментальная сталь для штампов холодной работы."),
    extraMaterial("s7", TOOL_STEEL, "AISI S7", "UNS T41907", 7.8, "Ударостойкая инструментальная сталь для пуансонов и бойков."),
    extraMaterial("d3", TOOL_STEEL, "AISI D3", "1.2080 / X210Cr12", 7.7, "Высокоуглеродистая хромистая сталь для износостойкой оснастки."),
    extraMaterial("o1", TOOL_STEEL, "AISI O1", "1.2510 / 100MnCrW4", 7.85, "Маслозакаливаемая инструментальная сталь для калибров и оснастки."),
    extraMaterial("aa5052", ALUMINUM, "Алюминий 5052", "EN AW-5052 / AlMg2.5", 2.68, "Коррозионностойкий алюминиевый сплав для листовых деталей."),
    extraMaterial("aa6082", ALUMINUM, "Алюминий 6082", "EN AW-6082 / AlSi1MgMn", 2.71, "Термоупрочняемый сплав для фрезеруемых плит и профилей."),
    extraMaterial("aa6063", ALUMINUM, "Алюминий 6063", "EN AW-6063 / AlMg0.7Si", 2.70, "Алюминиевый сплав для прессованных профилей."),
    extraMaterial("aa7050", ALUMINUM, "Алюминий 7050", "AA 7050 / UNS A97050", 2.83, "Высокопрочный сплав для толстых плит и поковок."),
    extraMaterial("c10100", COPPER_BRASS_BRONZE, "Медь C10100", "OFE / UNS C10100", 8.94, "Бескислородная медь для электропроводящих деталей."),
    extraMaterial("c14500", COPPER_BRASS_BRONZE, "Медь C14500", "Tellurium Copper / UNS C14500", 8.95, "Теллуристая медь для точёных электрических контактов."),
    extraMaterial("c46400", COPPER_BRASS_BRONZE, "Латунь C46400", "Naval Brass / UNS C46400", 8.41, "Морская латунь для арматуры и втулок."),
    extraMaterial("c93200", COPPER_BRASS_BRONZE, "Бронза C93200", "SAE 660 / UNS C93200", 8.91, "Антифрикционная оловянно-свинцовая бронза для втулок и подшипников скольжения."),
    extraMaterial("inconel625", TITANIUM_HEAT, "Inconel 625", "UNS N06625 / 2.4856", 8.44, "Коррозионностойкий никелевый сплав для арматуры и нагруженных деталей."),
    extraMaterial("hastelloyc276", TITANIUM_HEAT, "Hastelloy C-276", "UNS N10276 / 2.4819", 8.89, "Никель-молибден-хромовый сплав для химической аппаратуры."),
    extraMaterial("ti_grade9", TITANIUM_HEAT, "Титан Grade 9", "Ti-3Al-2.5V / UNS R56320", 4.48, "Титановый сплав для тонкостенных труб и лёгких нагруженных деталей."),
    extraMaterial("nickel200", TITANIUM_HEAT, "Никель 200", "UNS N02200 / 2.4066", 8.89, "Технически чистый никель для коррозионностойких деталей и электротехники."),
    extraMaterial("en_gjl_350", CAST_IRON, "EN-GJL-350", "EN-JL1060 / EN 1561", 7.25, "Высокопрочный серый чугун с пластинчатым графитом."),
    extraMaterial("en_gjs_400_15", CAST_IRON, "EN-GJS-400-15", "EN-JS1030 / EN 1563", 7.1, "Ферритный чугун с шаровидным графитом для прочных литых корпусов."),
    extraMaterial("en_gjs_700_2", CAST_IRON, "EN-GJS-700-2", "EN-JS1070 / EN 1563", 7.2, "Высокопрочный чугун с шаровидным графитом для деталей с повышенной нагрузкой."),
    extraMaterial("en_gjv_450", CAST_IRON, "EN-GJV-450", "EN 16079 / CGI 450", 7.1, "Чугун с вермикулярным графитом для деталей двигателей."),
    extraMaterial("pet_p", POLYMERS, "ПЭТ-П", "PET-P / полиэтилентерефталат", 1.36, "Размеростабильный инженерный пластик для втулок и направляющих."),
    extraMaterial("pvdf", POLYMERS, "ПВДФ", "PVDF / поливинилиденфторид", 1.78, "Фторполимер для деталей химической аппаратуры."),
    extraMaterial("pps", POLYMERS, "ПФС", "PPS / полифениленсульфид (без наполнителя)", 1.35, "Термостойкий полимер для изоляторов и деталей насосов."),
    extraMaterial("uhmw_pe", POLYMERS, "СВМПЭ", "PE-UHMW / PE 1000", 0.94, "Сверхвысокомолекулярный полиэтилен для направляющих и накладок.")
)

private fun extraMaterial(
    id: String,
    group: MaterialGroupId,
    name: String,
    designation: String,
    density: Double,
    description: String
): MaterialInfo {
    val cutting = when (group) {
        STAINLESS_STEEL, TITANIUM_HEAT -> "Подбирайте пластину по фактической группе сплава. Избегайте остановки подачи с инструментом в резе."
        POLYMERS, ALUMINUM, COPPER_BRASS_BRONZE -> "Учитывайте склонность конкретной марки к налипанию и используйте геометрию, подходящую для данного материала."
        CAST_IRON -> "Учитывайте абразивность отливки и состояние литейной корки."
        else -> "Режим зависит от твёрдости и состояния поставки. Сверьте данные с каталогом инструмента."
    }
    return MaterialInfo(
        id = id,
        group = group,
        name = name,
        analogs = designation,
        densityGcm3 = density,
        meltingPointC = "По паспорту материала",
        weldability = "Зависит от состояния и технологии",
        weldabilityNote = "Для расчёта массы указана типовая плотность. Точный состав, плотность и условия соединения сверяйте по паспорту заготовки.",
        composition = emptyList(),
        turningTips = cutting,
        millingTips = "Учитывайте жёсткость установки, охлаждение и отвод стружки. Режимы подбирайте для фактической твёрдости заготовки.",
        drillingTips = "Для глубоких отверстий обеспечьте удаление стружки и выбирайте цикл по данным производителя сверла.",
        historyAndInfo = description
    )
}
