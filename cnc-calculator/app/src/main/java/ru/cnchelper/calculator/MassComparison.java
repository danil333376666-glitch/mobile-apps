package ru.cnchelper.calculator;

enum MassComparison {
    SPICE(.0002, R.drawable.mass_spice, "Щепотка специй"),
    FEATHER(.001, R.drawable.mass_feather, "Перо"),
    PAPERCLIP(.002, R.drawable.mass_paperclip, "Крупная скрепка"),
    COIN(.006, R.drawable.mass_coin, "Монета"),
    KEY(.012, R.drawable.mass_key, "Ключ от двери"),
    BATTERY(.024, R.drawable.mass_battery, "Батарейка АА"),
    EGG(.06, R.drawable.mass_egg, "Куриное яйцо"),
    SOAP(.1, R.drawable.mass_soap, "Кусок мыла"),
    APPLE(.18, R.drawable.mass_apple, "Яблоко"),
    PHONE(.22, R.drawable.mass_phone, "Смартфон"),
    MUG(.36, R.drawable.mass_mug, "Керамическая кружка"),
    HAMMER(.55, R.drawable.mass_hammer, "Небольшой молоток"),
    BOOK(.85, R.drawable.mass_book, "Книга в твёрдом переплёте"),
    KETTLE(1.05, R.drawable.mass_kettle, "Пустой электрочайник"),
    LAPTOP(1.7, R.drawable.mass_laptop, "Ноутбук"),
    VISE(2.5, R.drawable.mass_vise, "Мини-тиски"),
    BRICK(3.4, R.drawable.mass_brick, "Полнотелый кирпич"),
    DUMBBELL(4, R.drawable.mass_dumbbell, "Гантель 4 кг"),
    MONITOR(6, R.drawable.mass_monitor, "Монитор с подставкой"),
    TIRE(9, R.drawable.mass_tire, "Легковая шина"),
    MICROWAVE(11, R.drawable.mass_microwave, "Микроволновая печь"),
    BICYCLE(14, R.drawable.mass_bicycle, "Городской велосипед"),
    BAG(25, R.drawable.mass_bag, "Рюкзак с грузом"),
    ANVIL(37, R.drawable.mass_anvil, "Небольшая наковальня"),
    WORKBENCH(48, R.drawable.mass_workbench, "Верстак"),
    WASHER(65, R.drawable.mass_washer, "Стиральная машина"),
    FRIDGE(90, R.drawable.mass_fridge, "Двухкамерный холодильник"),
    SCOOTER(130, R.drawable.mass_scooter, "Мотороллер"),
    MOTOR(190, R.drawable.mass_motor, "Промышленный электродвигатель"),
    PIANO(280, R.drawable.mass_piano, "Пианино"),
    ENGINE(360, R.drawable.mass_engine, "Тяжёлый дизельный двигатель"),
    LATHE(650, R.drawable.mass_lathe, "Компактный токарный станок"),
    CAR(1500, R.drawable.mass_car, "Легковой автомобиль"),
    VAN(2800, R.drawable.mass_van, "Микроавтобус"),
    FORKLIFT(4500, R.drawable.mass_forklift, "Вилочный погрузчик"),
    HELICOPTER(6000, R.drawable.mass_helicopter, "Вертолёт среднего класса"),
    TRUCK(8000, R.drawable.mass_truck, "Грузовик"),
    BUS(13000, R.drawable.mass_bus, "Городской автобус"),
    EXCAVATOR(22000, R.drawable.mass_excavator, "Гусеничный экскаватор"),
    TRAIN(50000, R.drawable.mass_train, "Пассажирский вагон"),
    AIRPLANE(80000, R.drawable.mass_airplane, "Пассажирский самолёт"),
    LOCOMOTIVE(125000, R.drawable.mass_locomotive, "Локомотив"),
    SHIP(1000000, R.drawable.mass_ship, "Малое судно");

    private static final MassComparison[] EXAMPLES = values();
    final double kilograms;
    final int drawable;
    final String label;

    MassComparison(double kilograms, int drawable, String label) {
        this.kilograms = kilograms;
        this.drawable = drawable;
        this.label = label;
    }

    static MassComparison nearest(double kilograms) {
        MassComparison best = SPICE;
        double distance = Double.POSITIVE_INFINITY;
        for (MassComparison candidate : EXAMPLES) {
            double difference = Math.abs(Math.log(kilograms) - Math.log(candidate.kilograms));
            if (difference < distance) {
                best = candidate;
                distance = difference;
            }
        }
        return best;
    }
}
