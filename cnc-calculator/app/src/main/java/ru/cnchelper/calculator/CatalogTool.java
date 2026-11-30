package ru.cnchelper.calculator;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

enum CatalogTool {
    PERCENT(form("Доля от числа", "Число", "Процент, %"), form("Сколько процентов", "Часть", "Целое"),
            form("Изменение в процентах", "Было", "Стало")),
    MEAN(form("Среднее и медиана", "Числа через пробел или «;»")),
    PROPORTION(form("a : b = c : x", "a", "b", "c")),
    RATIO(form("Сократить a : b", "a · целое", "b · целое")),
    EQUATION(form("ax² + bx + c = 0", "a", "b", "c")),
    GCD(form("Два целых числа", "Первое число", "Второе число")),
    COMBINATIONS(form("Сочетания и размещения", "Всего n", "Выбрано k")),
    PRIME(form("Проверка", "Целое число до 1 000 000 000")),
    RANDOM(form("Случайные целые числа", "От", "До", "Количество (1–100)")),
    SHAPES(form("Прямоугольник", "Ширина", "Высота"), form("Круг", "Радиус"), form("Треугольник", "Сторона a", "Сторона b", "Сторона c")),
    SOLIDS(form("Прямоугольный параллелепипед", "Длина", "Ширина", "Высота"),
            form("Цилиндр", "Радиус", "Высота"), form("Шар", "Радиус"), form("Конус", "Радиус", "Высота")),
    BASE(form("Из любой системы", "Число (0–9, A–Z)", "Исходное основание (2–36)", "Итоговое основание (2–36)")),
    RING(form("По диаметру", "Внутренний диаметр, мм"), form("По окружности", "Внутренняя окружность, мм")),
    ROMAN(form("В обе стороны", "Целое 1–3999 или римское число")),
    SHOE(form("По длине стопы", "Длина стопы, см")),
    CURRENCY(form("По указанному курсу", "Исходная сумма", "Курс за 1 единицу", "Код итоговой валюты, например RUB")),
    UNIT_PRICE(form("Цена за единицу", "Стоимость", "Количество")),
    TAX(form("Начислить налог", "Цена до налога", "Ставка, %"), form("Выделить налог", "Итоговая цена", "Ставка, %")),
    LOAN(form("Аннуитетный платёж", "Сумма кредита", "Годовая ставка, %", "Срок, месяцев")),
    INTEREST(form("Простые проценты", "Вклад", "Годовая ставка, %", "Срок, лет"),
            form("Ежемесячная капитализация", "Вклад", "Годовая ставка, %", "Срок, месяцев")),
    BMI(form("ИМТ для взрослых", "Вес, кг", "Рост, см")),
    CALORIES(form("Оценка по интенсивности MET", "Вес, кг", "Продолжительность, мин", "Интенсивность, MET")),
    FAT(form("Мужчины · оценка RFM", "Рост, см", "Обхват талии, см"),
            form("Женщины · оценка RFM", "Рост, см", "Обхват талии, см")),
    AGE(form("Возраст на дату", "Дата рождения", "На дату (пусто — сегодня)")),
    DATE_SHIFT(form("Сдвиг даты", "Дата", "Количество дней (можно со знаком минус)")),
    INTERVAL(form("Между двумя датами", "Начало", "Конец"),
            form("Между двумя моментами", "Начало · дата и время", "Конец · дата и время")),
    FUEL_TRIP(form("Расход по поездке", "Расстояние, км", "Потрачено топлива, л"),
            form("Топливо на поездку", "Расстояние, км", "Расход, л/100 км", "Цена за литр (необязательно)")),
    OHM(form("Напряжение U", "Ток I, А", "Сопротивление R, Ом"),
            form("Ток I", "Напряжение U, В", "Сопротивление R, Ом"),
            form("Сопротивление R", "Напряжение U, В", "Ток I, А"));

    record Form(String label, String[] fields) {}
    record Answer(String value, String detail) {}
    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu", RU).withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm", RU).withResolverStyle(ResolverStyle.STRICT);
    final Form[] forms;

    CatalogTool(Form... forms) { this.forms = forms; }
    private static Form form(String label, String... fields) { return new Form(label, fields); }

    boolean textField(int mode, int index) {
        return switch (this) {
            case MEAN, ROMAN, AGE, INTERVAL -> true;
            case BASE, DATE_SHIFT -> index == 0;
            case CURRENCY -> index == 2;
            default -> false;
        };
    }

    String hint(int mode, int index) {
        if (this == AGE || this == DATE_SHIFT && index == 0 || this == INTERVAL) {
            return this == INTERVAL && mode == 1 ? "ДД.ММ.ГГГГ ЧЧ:ММ" : "ДД.ММ.ГГГГ";
        }
        return this == MEAN ? "2,5; 8; 10" : "";
    }

    Answer evaluate(int mode, String[] values, LocalDate today) {
        return switch (this) {
            case PERCENT -> switch (mode) {
                case 0 -> answer(n(values, 0) * n(values, 1) / 100, "", "Значение указанной доли");
                case 1 -> answer(n(values, 0) / nonzero(n(values, 1)) * 100, "%", "Доля от целого");
                default -> answer((n(values, 1) - n(values, 0)) / nonzero(n(values, 0)) * 100, "%", "Изменение относительно начального значения");
            };
            case MEAN -> mean(values[0]);
            case PROPORTION -> answer(n(values, 1) * n(values, 2) / nonzero(n(values, 0)), "", "Неизвестное x");
            case RATIO, GCD -> integerPair(values);
            case EQUATION -> equation(n(values, 0), n(values, 1), n(values, 2));
            case COMBINATIONS -> combinations(values);
            case PRIME -> prime(values);
            case RANDOM -> random(values);
            case SHAPES -> shape(mode, values);
            case SOLIDS -> solid(mode, values);
            case BASE -> base(values);
            case RING -> {
                double given = positive(n(values, 0));
                double diameter = mode == 0 ? given : given / Math.PI;
                yield answer(diameter, "мм", "Внутренний диаметр · российский размер\n"
                        + "Окружность · европейский размер  " + fmt(Math.PI * diameter) + " мм");
            }
            case ROMAN -> roman(values[0]);
            case SHOE -> {
                double cm = positive(n(values, 0));
                require(cm <= 40, "Введите длину стопы в сантиметрах.");
                double eu = Math.round(3 * (cm + 1.5)) / 2.0;
                yield answer(10 * cm, "мм", "Длина стопы · Mondopoint\nEU ≈ " + fmt(eu)
                        + " при припуске 15 мм. Размер уточняйте по таблице производителя.");
            }
            case CURRENCY -> currency(values);
            case UNIT_PRICE -> money(nonnegative(n(values, 0)) / positive(n(values, 1)), "Стоимость одной единицы");
            case TAX -> {
                double price = nonnegative(n(values, 0)), rate = nonnegative(n(values, 1)) / 100;
                double tax = mode == 0 ? price * rate : price - price / (1 + rate);
                yield money(tax, mode == 0 ? "Итого с налогом  " + moneyFmt(price + tax)
                        : "Цена до налога  " + moneyFmt(price - tax));
            }
            case LOAN -> loan(values);
            case INTEREST -> interest(mode, values);
            case BMI -> {
                double meters = positive(n(values, 1)) / 100;
                yield answer(positive(n(values, 0)) / (meters * meters), "кг/м²", "ИМТ для взрослых");
            }
            case CALORIES -> answer(positive(n(values, 2)) * 3.5 * positive(n(values, 0))
                    * positive(n(values, 1)) / 200, "ккал", "Оценка общего расхода при указанной интенсивности MET");
            case FAT -> {
                double fat = (mode == 0 ? 64 : 76) - 20 * positive(n(values, 0)) / positive(n(values, 1));
                require(fat > 0 && fat < 100, "Проверьте рост и обхват талии в сантиметрах.");
                yield answer(fat, "%", "Оценка доли жира по формуле RFM для взрослых");
            }
            case AGE -> {
                LocalDate birth = date(values[0]);
                LocalDate end = values[1].trim().isEmpty() ? today : date(values[1]);
                require(!end.isBefore(birth), "Дата расчёта должна быть не раньше даты рождения.");
                Period age = Period.between(birth, end);
                yield new Answer(age.getYears() + " г. " + age.getMonths() + " мес. " + age.getDays() + " дн.", DATE.format(end));
            }
            case DATE_SHIFT -> new Answer(DATE.format(date(values[0]).plusDays(longValue(values[1], -3650000, 3650000))), "");
            case INTERVAL -> interval(mode, values);
            case FUEL_TRIP -> {
                double distance = positive(n(values, 0)), second = nonnegative(n(values, 1));
                if (mode == 0) yield answer(100 * second / distance, "л/100 км", "Средний расход топлива");
                double liters = distance * second / 100;
                yield answer(liters, "л", values[2].trim().isEmpty() ? "Топливо на поездку"
                        : "Стоимость  " + moneyFmt(liters * nonnegative(n(values, 2))));
            }
            case OHM -> {
                double a = nonnegative(n(values, 0));
                double b = mode == 0 ? nonnegative(n(values, 1)) : positive(n(values, 1));
                yield switch (mode) {
                    case 0 -> answer(a * b, "В", "Мощность  " + fmt(a * a * b) + " Вт");
                    case 1 -> answer(a / b, "А", "Мощность  " + fmt(a * a / b) + " Вт");
                    default -> answer(a / b, "Ом", "Мощность  " + fmt(a * b) + " Вт");
                };
            }
        };
    }

    private static Answer mean(String input) {
        String[] words = input.trim().split("[;\\s]+");
        require(words.length <= 200, "Можно ввести до 200 чисел.");
        double[] numbers = new double[words.length];
        double sum = 0;
        for (int i = 0; i < words.length; i++) { numbers[i] = n(words, i); sum += numbers[i]; }
        java.util.Arrays.sort(numbers);
        double median = (numbers[(numbers.length - 1) / 2] + numbers[numbers.length / 2]) / 2;
        return answer(sum / numbers.length, "", "Медиана  " + fmt(median) + "\nКоличество  " + numbers.length);
    }

    private Answer integerPair(String[] v) {
        BigInteger a = integer(v[0]), b = integer(v[1]), g = a.gcd(b);
        if (this == RATIO) {
            require(g.signum() != 0 && b.signum() != 0, "Вторая часть отношения должна отличаться от нуля.");
            if (b.signum() < 0) g = g.negate();
            return new Answer(a.divide(g) + " : " + b.divide(g), "Сокращённое отношение");
        }
        BigInteger lcm = g.signum() == 0 ? BigInteger.ZERO : a.divide(g).multiply(b).abs();
        return new Answer(g.toString(), "НОД\nНОК  " + lcm);
    }

    private static Answer equation(double a, double b, double c) {
        if (a == 0) {
            if (b == 0) return new Answer(c == 0 ? "Любое x" : "Решений нет", "");
            return answer(-c / b, "", "Линейное уравнение");
        }
        double scale = Math.max(Math.abs(a), Math.max(Math.abs(b), Math.abs(c)));
        a /= scale; b /= scale; c /= scale;
        double d = b * b - 4 * a * c;
        if (d < 0) return new Answer("Действительных корней нет", "");
        if (d == 0) return answer(-b / (2 * a), "", "Один действительный корень");
        double q = -.5 * (b + Math.copySign(Math.sqrt(d), b));
        double x = q / a, y = c / q;
        return new Answer(fmt(Math.min(x, y)) + "  ·  " + fmt(Math.max(x, y)), "Два действительных корня");
    }

    private static Answer combinations(String[] v) {
        int n = (int) longValue(v[0], 0, 2000), k = (int) longValue(v[1], 0, n);
        BigInteger choose = BigInteger.ONE, arrange = BigInteger.ONE;
        for (int i = 1; i <= k; i++) {
            BigInteger factor = BigInteger.valueOf(n - i + 1);
            arrange = arrange.multiply(factor);
            choose = choose.multiply(factor).divide(BigInteger.valueOf(i));
        }
        return new Answer(choose.toString(), "Сочетания C(n, k)\nРазмещения A(n, k)  " + arrange);
    }

    private static Answer prime(String[] v) {
        long n = longValue(v[0], -1_000_000_000L, 1_000_000_000L);
        if (n < 2) return new Answer("Не простое", "Простые числа начинаются с 2.");
        for (long divisor = 2; divisor * divisor <= n; divisor += divisor == 2 ? 1 : 2) {
            if (n % divisor == 0) return new Answer("Составное число", n + " = " + divisor + " × " + n / divisor);
        }
        return new Answer("Простое число", Long.toString(n));
    }

    private static Answer random(String[] v) {
        long min = longValue(v[0], -1_000_000_000L, 1_000_000_000L), max = longValue(v[1], min, 1_000_000_000L);
        int count = (int) longValue(v[2], 1, 100);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) result.append(" · ");
            result.append(ThreadLocalRandom.current().nextLong(min, max + 1));
        }
        return new Answer(result.toString(), "Границы включены. Возможны повторения.");
    }

    private static Answer shape(int mode, String[] v) {
        double a = positive(n(v, 0));
        if (mode == 1) return answer(Math.PI * a * a, "ед²", "Периметр  " + fmt(2 * Math.PI * a) + " ед");
        double b = positive(n(v, 1));
        if (mode == 0) return answer(a * b, "ед²", "Периметр  " + fmt(2 * (a + b)) + " ед");
        double c = positive(n(v, 2));
        double s = (a + b + c) / 2;
        require(s > Math.max(a, Math.max(b, c)), "Эти стороны не образуют треугольник.");
        return answer(Math.sqrt(s * (s - a) * (s - b) * (s - c)), "ед²", "Периметр  " + fmt(2 * s) + " ед");
    }

    private static Answer solid(int mode, String[] v) {
        double a = positive(n(v, 0));
        if (mode == 2) return answer(4 * Math.PI * a * a * a / 3, "ед³", "Площадь поверхности  " + fmt(4 * Math.PI * a * a) + " ед²");
        double b = positive(n(v, 1));
        if (mode == 0) {
            double c = positive(n(v, 2));
            return answer(a * b * c, "ед³", "Площадь поверхности  " + fmt(2 * (a*b + a*c + b*c)) + " ед²");
        }
        double area = Math.PI * a * a;
        if (mode == 1) return answer(area * b, "ед³", "Площадь поверхности  " + fmt(2 * area + 2 * Math.PI * a * b) + " ед²");
        return answer(area * b / 3, "ед³", "Площадь поверхности  " + fmt(area + Math.PI * a * Math.hypot(a, b)) + " ед²");
    }

    private static Answer base(String[] v) {
        int from = (int) longValue(v[1], 2, 36), to = (int) longValue(v[2], 2, 36);
        String input = v[0].trim().replace('−', '-');
        require(input.length() <= 128 && !input.isEmpty(), "Введите до 128 знаков.");
        try {
            BigInteger number = new BigInteger(input, from);
            return new Answer(number.toString(to).toUpperCase(Locale.ROOT), "Основание  " + to);
        } catch (NumberFormatException invalid) { throw new IllegalArgumentException("Проверьте цифры для исходного основания."); }
    }

    private static final String[] ROMAN_SYMBOLS = {"M","CM","D","CD","C","XC","L","XL","X","IX","V","IV","I"};
    private static final int[] ROMAN_VALUES = {1000,900,500,400,100,90,50,40,10,9,5,4,1};
    private static Answer roman(String value) {
        String input = value.trim().toUpperCase(Locale.ROOT);
        if (input.matches("[0-9]+")) return new Answer(romanText((int) longValue(input, 1, 3999)), "Римская запись");
        require(input.matches("[MDCLXVI]{1,15}"), "Введите число 1–3999 или римские цифры.");
        int total = 0, cursor = 0;
        for (int i = 0; i < ROMAN_SYMBOLS.length; i++) {
            while (input.startsWith(ROMAN_SYMBOLS[i], cursor)) {
                cursor += ROMAN_SYMBOLS[i].length();
                total += ROMAN_VALUES[i];
            }
        }
        require(total > 0 && total <= 3999 && romanText(total).equals(input), "Проверьте порядок римских цифр.");
        return new Answer(Integer.toString(total), "Десятичная запись");
    }

    private static String romanText(int value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < ROMAN_SYMBOLS.length; i++) {
            while (value >= ROMAN_VALUES[i]) { value -= ROMAN_VALUES[i]; out.append(ROMAN_SYMBOLS[i]); }
        }
        return out.toString();
    }

    private static Answer currency(String[] v) {
        String iso = v[2].trim().toUpperCase(Locale.ROOT);
        require(iso.matches("[A-Z]{3}"), "Введите трёхбуквенный код итоговой валюты.");
        java.util.Currency currency;
        try { currency = java.util.Currency.getInstance(iso); }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Неизвестный код валюты."); }
        BigDecimal rate = decimal(v[1]);
        require(rate.signum() > 0, "Курс должен быть больше нуля.");
        int digits = Math.max(0, currency.getDefaultFractionDigits());
        BigDecimal result = decimal(v[0]).multiply(rate).setScale(digits, RoundingMode.HALF_UP);
        return new Answer(result.toPlainString().replace('.', ',') + " " + iso, "По вашему курсу");
    }

    private static Answer loan(String[] v) {
        double amount = positive(n(v, 0)), monthly = nonnegative(n(v, 1)) / 1200;
        long months = longValue(v[2], 1, 1200);
        double payment = monthly == 0 ? amount / months : amount * monthly / -Math.expm1(-months * Math.log1p(monthly));
        return money(payment, "Платёж в месяц\nВсего  " + moneyFmt(payment * months)
                + "\nПереплата  " + moneyFmt(Math.max(0, payment * months - amount)));
    }

    private static Answer interest(int mode, String[] v) {
        double balance = nonnegative(n(v, 0)), rate = nonnegative(n(v, 1)) / 100;
        double gain = mode == 0 ? balance * rate * nonnegative(n(v, 2))
                : balance * Math.expm1(longValue(v[2], 0, 1200) * Math.log1p(rate / 12));
        return money(balance + gain, "Доход до налогов  " + moneyFmt(gain));
    }

    private static Answer interval(int mode, String[] v) {
        if (mode == 0) {
            LocalDate a = date(v[0]), b = date(v[1]);
            require(!b.isBefore(a), "Конец должен быть не раньше начала.");
            return new Answer(java.time.temporal.ChronoUnit.DAYS.between(a, b) + " дн.", "Разница календарных дат");
        }
        try {
            Duration d = Duration.between(LocalDateTime.parse(v[0].trim(), MOMENT), LocalDateTime.parse(v[1].trim(), MOMENT));
            require(!d.isNegative(), "Конец должен быть не раньше начала.");
            long minutes = d.toMinutes();
            return new Answer(minutes / 60 + " ч " + minutes % 60 + " мин", "Всего  " + minutes + " мин");
        } catch (DateTimeParseException invalid) { throw new IllegalArgumentException("Введите дату и время в формате ДД.ММ.ГГГГ ЧЧ:ММ."); }
    }

    private static LocalDate date(String text) {
        try { return LocalDate.parse(text.trim(), DATE); }
        catch (DateTimeParseException invalid) { throw new IllegalArgumentException("Проверьте дату в формате ДД.ММ.ГГГГ."); }
    }

    private static BigInteger integer(String text) {
        require(text.trim().matches("[+−-]?[0-9]{1,80}"), "Введите целое число.");
        return new BigInteger(text.trim().replace('−', '-'));
    }

    private static long longValue(String text, long min, long max) {
        BigInteger v = integer(text);
        require(v.compareTo(BigInteger.valueOf(min)) >= 0 && v.compareTo(BigInteger.valueOf(max)) <= 0,
                "Введите целое от " + min + " до " + max + ".");
        return v.longValue();
    }

    private static BigDecimal decimal(String text) {
        String value = text.trim().replace(',', '.').replace('−', '-');
        require(value.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)") && value.length() <= 35, "Проверьте введённые числа.");
        return new BigDecimal(value);
    }

    private static double n(String[] v, int i) { return decimal(v[i]).doubleValue(); }
    private static double positive(double n) { require(n > 0, "Значение должно быть больше нуля."); return n; }
    private static double nonnegative(double n) { require(n >= 0, "Проверьте отрицательные значения."); return n; }
    private static double nonzero(double n) { require(n != 0, "Делитель должен отличаться от нуля."); return n; }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalArgumentException(message); }

    private static Answer answer(double number, String unit, String detail) {
        return new Answer(fmt(number) + (unit.isEmpty() ? "" : " " + unit), detail);
    }

    private static Answer money(double number, String detail) { return new Answer(moneyFmt(number), detail); }
    private static String moneyFmt(double number) {
        require(Double.isFinite(number), "Результат выходит за допустимый диапазон.");
        NumberFormat format = NumberFormat.getNumberInstance(RU);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(number);
    }

    private static String fmt(double number) {
        require(Double.isFinite(number), "Результат выходит за допустимый диапазон.");
        if (number != 0 && (Math.abs(number) < .00000001 || Math.abs(number) > 1e14)) return String.format(RU, "%.8g", number);
        NumberFormat format = NumberFormat.getNumberInstance(RU);
        format.setMaximumFractionDigits(8);
        return format.format(number == 0 ? 0 : number);
    }
}
