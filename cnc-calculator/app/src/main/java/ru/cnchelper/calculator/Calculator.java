package ru.cnchelper.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

final class Calculator {
    static final MathContext PRECISION = new MathContext(28, RoundingMode.HALF_EVEN);
    private static final MathContext DISPLAY = new MathContext(18, RoundingMode.HALF_EVEN);
    private static final MathContext SCIENTIFIC = new MathContext(15, RoundingMode.HALF_EVEN);
    private static final MathContext SQRT_PRECISION = new MathContext(34, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final String expression;
    private final boolean degrees;
    private int position;

    private Calculator(String expression, boolean degrees) {
        this.expression = expression.replace(',', '.').replace('−', '-')
                .replace('×', '*').replace('÷', '/').replace(" ", "");
        this.degrees = degrees;
    }

    static BigDecimal evaluate(String expression, boolean degrees) {
        Calculator parser = new Calculator(expression, degrees);
        BigDecimal result = parser.sum().value();
        if (parser.position != parser.expression.length()) {
            throw new IllegalArgumentException("Проверьте выражение");
        }
        return result;
    }

    static String display(BigDecimal value) {
        return number(value, DISPLAY).replace('.', ',').replace('-', '−');
    }

    static String input(BigDecimal value) {
        return number(value, PRECISION).replace('.', ',').replace('-', '−');
    }

    private static String number(BigDecimal value, MathContext precision) {
        BigDecimal trimmed = value.round(precision).stripTrailingZeros();
        int exponent = trimmed.precision() - trimmed.scale() - 1;
        if (trimmed.signum() != 0 && (exponent > 17 || exponent < -9)) {
            return trimmed.scaleByPowerOfTen(-exponent).toPlainString() + "E" + exponent;
        }
        return trimmed.toPlainString();
    }

    private record Term(BigDecimal raw, boolean percent) {
        Term(BigDecimal raw) {
            this(raw, false);
        }

        BigDecimal value() {
            return percent ? raw.divide(HUNDRED, PRECISION) : raw;
        }

        BigDecimal amountRelativeTo(BigDecimal base) {
            return percent ? value().multiply(base, PRECISION) : raw;
        }
    }

    private Term sum() {
        Term left = product();
        while (true) {
            boolean add = match('+');
            if (!add && !match('-')) return left;
            BigDecimal base = left.value();
            BigDecimal right = product().amountRelativeTo(base);
            left = new Term(add ? base.add(right, PRECISION) : base.subtract(right, PRECISION));
        }
    }

    private Term product() {
        Term left = signed();
        while (true) {
            if (match('*') || peek() == '(' || peek() == 'π' || Character.isLowerCase(peek())
                    || peek() == '√' || peek() == '∛') {
                left = new Term(left.value().multiply(signed().value(), PRECISION));
            } else if (match('/')) {
                left = new Term(left.value().divide(signed().value(), PRECISION));
            } else {
                return left;
            }
        }
    }

    private Term signed() {
        if (match('+')) return signed();
        if (match('-')) {
            Term operand = signed();
            return new Term(operand.raw().negate(), operand.percent());
        }
        return power();
    }

    private Term power() {
        Term base = primary();
        boolean percent = match('%');
        if (!match('^')) return new Term(base.raw(), percent || base.percent());
        BigDecimal value = new Term(base.raw(), percent || base.percent()).value();
        BigDecimal exponent = signed().value();
        try {
            int integer = exponent.intValueExact();
            if (integer >= -999 && integer <= 999) {
                return new Term(value.pow(integer, PRECISION));
            }
        } catch (ArithmeticException ignored) {
            // Дробная степень вычисляется ниже.
        }
        return new Term(finite(Math.pow(value.doubleValue(), exponent.doubleValue())));
    }

    private Term primary() {
        if (match('(')) {
            Term inside = sum();
            require(')');
            return inside;
        }
        if (match('π')) return new Term(BigDecimal.valueOf(Math.PI));
        if (match('√')) return function("sqrt");
        if (match('∛')) return function("cbrt");
        if (Character.isLowerCase(peek())) {
            int start = position;
            while (Character.isLowerCase(peek())) position++;
            String name = expression.substring(start, position);
            if (name.equals("e")) return new Term(BigDecimal.valueOf(Math.E));
            return function(name);
        }
        int start = position;
        boolean dot = false;
        while (digit(peek()) || (!dot && peek() == '.')) {
            if (peek() == '.') dot = true;
            position++;
        }
        if (position == start) throw new IllegalArgumentException("Проверьте выражение");
        if (match('E')) {
            if (!match('+')) match('-');
            while (digit(peek())) position++;
        }
        return new Term(new BigDecimal(expression.substring(start, position), PRECISION));
    }

    private Term function(String name) {
        require('(');
        BigDecimal value = sum().value();
        require(')');
        double x = value.doubleValue();
        double angle = degrees ? Math.toRadians(x) : x;
        double result = switch (name) {
            case "sin" -> Math.sin(angle);
            case "cos" -> Math.cos(angle);
            case "tan" -> Math.abs(Math.cos(angle)) < 1e-15 ? Double.NaN : Math.tan(angle);
            case "asin" -> degrees ? Math.toDegrees(Math.asin(x)) : Math.asin(x);
            case "acos" -> degrees ? Math.toDegrees(Math.acos(x)) : Math.acos(x);
            case "atan" -> degrees ? Math.toDegrees(Math.atan(x)) : Math.atan(x);
            case "ln" -> Math.log(x);
            case "log" -> Math.log10(x);
            case "exp" -> Math.exp(x);
            case "powten" -> Math.pow(10, x);
            case "cbrt" -> Math.cbrt(x);
            default -> Double.NaN;
        };
        return switch (name) {
            case "sqrt" -> new Term(squareRoot(value));
            case "abs" -> new Term(value.abs());
            case "inv" -> new Term(BigDecimal.ONE.divide(value, PRECISION));
            case "sin", "cos" -> new Term(finite(Math.abs(result) < 1e-15
                    && angle != 0 && Math.IEEEremainder(angle, Math.PI / 2) == 0 ? 0 : result));
            default -> new Term(finite(result));
        };
    }

    private static BigDecimal squareRoot(BigDecimal value) {
        if (value.signum() < 0) throw new ArithmeticException("Корень из отрицательного числа");
        if (value.signum() == 0) return BigDecimal.ZERO;
        int exponent = value.precision() - value.scale() - 1;
        int rootExponent = Math.floorDiv(exponent, 2);
        BigDecimal scaled = value.scaleByPowerOfTen(-2 * rootExponent);
        BigDecimal estimate = BigDecimal.valueOf(Math.sqrt(scaled.doubleValue()));
        // Уточняем результат после приближения с плавающей точкой.
        for (int i = 0; i < 2; i++) {
            estimate = estimate.add(scaled.divide(estimate, SQRT_PRECISION), SQRT_PRECISION)
                    .divide(BigDecimal.valueOf(2), SQRT_PRECISION);
        }
        return estimate.scaleByPowerOfTen(rootExponent).round(PRECISION);
    }

    private static BigDecimal finite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("Недопустимое значение");
        return BigDecimal.valueOf(value).round(SCIENTIFIC);
    }

    private static boolean digit(char character) {
        return character >= '0' && character <= '9';
    }

    private char peek() {
        return position == expression.length() ? '\0' : expression.charAt(position);
    }

    private boolean match(char expected) {
        if (peek() != expected) return false;
        position++;
        return true;
    }

    private void require(char expected) {
        if (!match(expected)) throw new IllegalArgumentException("Закройте скобки");
    }
}
