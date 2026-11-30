package ru.cnchelper.calculator;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Expression {
    private static final Pattern NUMBER = Pattern.compile("(?:[0-9]+(?:,[0-9]*)?|,[0-9]+)(?:E[+−]?[0-9]+)?$");
    private static final Pattern FUNCTION_START = Pattern.compile("(?:[a-z]+|√)\\($");
    private static final Pattern INPUT = Pattern.compile("[0-9a-zEπ√∛()+−×÷,/%^]*");
    static final int LIMIT = 180;

    static String normalizeInput(String text) {
        return text.replaceAll("[\\p{Z}\\s]", "").replace('.', ',').replace('-', '−')
                .replace('*', '×').replace("∛(", "cbrt(");
    }

    static boolean isInput(String text) {
        return text.length() <= LIMIT && INPUT.matcher(text).matches();
    }

    private Expression() {}

    static boolean endsWithValue(String value) {
        if (value.isEmpty()) return false;
        char last = value.charAt(value.length() - 1);
        return Character.isDigit(last) || last == ')' || last == '%' || last == 'π' || last == 'e';
    }

    static String appendNumber(String text, String digit) {
        if (text.endsWith("π") || text.endsWith("e") || text.endsWith(")") || text.endsWith("%")) {
            text += "×";
        }
        Matcher number = NUMBER.matcher(text);
        if (digit.equals(",")) {
            if (!number.find()) return text + "0,";
            return number.group().contains(",") || number.group().contains("E") ? text : text + ",";
        }
        if (number.find() && number.group().equals("0")) return text.substring(0, number.start()) + digit;
        return text + digit;
    }

    static String operator(String text, String operator) {
        if (text.isEmpty()) return operator.equals("−") ? operator : "0" + operator;
        if (text.endsWith(",")) text += "0";
        if (endsWithValue(text)) return text + operator;
        int end = text.length();
        while (end > 0 && "+−×÷^".indexOf(text.charAt(end - 1)) >= 0) end--;
        if (end == text.length() || end == 0 || text.charAt(end - 1) == '(') {
            return operator.equals("−") && !text.endsWith("−") ? text + "−" : text;
        }
        if (operator.equals("−") && (text.endsWith("×") || text.endsWith("÷") || text.endsWith("^"))) {
            return text + "−";
        }
        return text.substring(0, end) + operator;
    }

    static String bracket(String text) {
        if (endsWithValue(text)) return text + (openBrackets(text) > 0 ? ")" : "×(");
        return text + "(";
    }

    static String closeBrackets(String text) {
        StringBuilder result = new StringBuilder(text);
        int missing = openBrackets(text);
        for (int i = 0; i < missing; i++) result.append(')');
        return result.toString();
    }

    static String delete(String text) {
        if (text.isEmpty()) return text;
        Matcher function = FUNCTION_START.matcher(text);
        if (function.find()) return text.substring(0, function.start());
        return text.substring(0, text.length() - 1);
    }

    static String function(String text, String name) {
        int start = operandStart(text);
        return start < 0 ? text + name + "("
                : text.substring(0, start) + name + "(" + text.substring(start) + ")";
    }

    static String square(String text) {
        int start = operandStart(text);
        return start < 0 ? text : text.substring(0, start) + "(" + text.substring(start) + ")^2";
    }

    static String changeSign(String text) {
        if (text.endsWith("−")) return delete(text);
        int start = operandStart(text);
        if (start < 0) return text + "−";
        if (text.startsWith("(−", start) && text.endsWith(")")) {
            return text.substring(0, start) + text.substring(start + 2, text.length() - 1);
        }
        return text.substring(0, start) + "(−" + text.substring(start) + ")";
    }

    static String pretty(String text) {
        return text.replace("powten(", "10^(").replace("exp(", "e^(")
                .replace("cbrt(", "∛(").replace("inv(", "1/(");
    }

    private static int openBrackets(String text) {
        int open = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '(') open++;
            if (ch == ')') open--;
        }
        return open;
    }

    private static int operandStart(String text) {
        if (!endsWithValue(text)) return -1;
        int end = text.length();
        if (text.endsWith("%")) end--;
        char last = text.charAt(end - 1);
        if (last == 'π' || last == 'e') return end - 1;
        if (last != ')') {
            Matcher number = NUMBER.matcher(text.substring(0, end));
            return number.find() ? number.start() : -1;
        }
        int depth = 1;
        int start = end - 1;
        while (start > 0 && depth > 0) {
            char ch = text.charAt(--start);
            if (ch == ')') depth++;
            if (ch == '(') depth--;
        }
        while (start > 0 && ("abcdefghijklmnopqrstuvwxyz√".indexOf(text.charAt(start - 1)) >= 0)) start--;
        return start;
    }
}
