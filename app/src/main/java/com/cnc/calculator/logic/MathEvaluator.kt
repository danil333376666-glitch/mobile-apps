package com.cnc.calculator.logic

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*

sealed class EvalResult {
    data class Success(val value: Double, val formatted: String) : EvalResult()
    data class Error(val message: String) : EvalResult()
    data object Empty : EvalResult()
}

data class FormattedMapping(
    val displayText: String,
    val rawToDisplay: IntArray,
    val displayToRaw: IntArray
) {
    fun toDisplayOffset(rawOffset: Int): Int {
        val clamped = rawOffset.coerceIn(0, rawToDisplay.lastIndex)
        return rawToDisplay[clamped]
    }

    fun toRawOffset(displayOffset: Int): Int {
        val clamped = displayOffset.coerceIn(0, displayToRaw.lastIndex)
        return displayToRaw[clamped]
    }
}

object MathEvaluator {

    const val MAX_EXPRESSION_LENGTH = 4096

    // Ordered longest-first so backspace & cursor snapping always match exact function prefixes
    val FUNCTION_TOKENS = listOf(
        "sinh⁻¹(", "cosh⁻¹(", "tanh⁻¹(",
        "sin⁻¹(", "cos⁻¹(", "tan⁻¹(",
        "sinh(", "cosh(", "tanh(",
        "sin(", "cos(", "tan(",
        "log(", "abs(", "ln(",
        "∛(", "√("
    )

    private val SCIENTIFIC_NUMBER_REGEX = Regex("^[−-]?\\d+(?:,\\d+)?E[+−-]?\\d+$")

    fun evaluate(rawExpression: String, isRadians: Boolean): EvalResult {
        if (rawExpression.length > MAX_EXPRESSION_LENGTH) return EvalResult.Error("Слишком длинное выражение")
        val cleaned = normalizeExpression(rawExpression)
        if (cleaned.isEmpty()) return EvalResult.Empty

        val balanced = autoCloseParentheses(cleaned)

        return try {
            val parser = Parser(balanced, isRadians)
            val result = parser.parseExpression()
            if (parser.pos < parser.input.length) {
                return EvalResult.Error("Ошибка")
            }
            if (result.isNaN()) {
                EvalResult.Error("Ошибка")
            } else if (result.isInfinite()) {
                EvalResult.Error("Слишком большое число")
            } else {
                EvalResult.Success(result, formatNumber(result))
            }
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Ошибка")
        } catch (_: Exception) {
            EvalResult.Error("Ошибка")
        }
    }

    fun hasOperatorsOrFunctions(expr: String): Boolean {
        val s = expr.replace(" ", "").replace("\u00A0", "")
        if (s.isEmpty()) return false
        // A single scientific-notation number (e.g. "1,5E+15" or "−2,3E−9") is already a plain number
        if (SCIENTIFIC_NUMBER_REGEX.matches(s)) return false
        val body = if (s.startsWith("-") || s.startsWith("−")) s.substring(1) else s
        return body.any {
            it in setOf('+', '-', '−', '×', '÷', '%', '^', '√', '∛', '!', 'π', 'e', '(') || it.isLetter()
        }
    }

    private fun normalizeExpression(expr: String): String {
        return expr
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", ".")
            .replace("−", "-")
            .replace("×", "*")
            .replace("÷", "/")
            // Replace inverse hyperbolic BEFORE inverse trig!
            .replace("sinh⁻¹", "asinh")
            .replace("cosh⁻¹", "acosh")
            .replace("tanh⁻¹", "atanh")
            .replace("sin⁻¹", "asin")
            .replace("cos⁻¹", "acos")
            .replace("tan⁻¹", "atan")
            .trim()
    }

    private fun autoCloseParentheses(s: String): String {
        var open = 0
        for (c in s) {
            if (c == '(') open++
            else if (c == ')') open--
        }
        return if (open > 0) s + ")".repeat(open) else s
    }

    fun formatNumber(value: Double, maxFractionDigits: Int = 10): String {
        if (value.isNaN() || value.isInfinite()) return "Ошибка"
        if (value == 0.0) return "0"

        val absVal = abs(value)
        if (absVal >= 1e12 || (absVal > 0 && absVal < 1e-8)) {
            val bd = BigDecimal.valueOf(value).round(MathContext(15, RoundingMode.HALF_UP))
            val sci = bd.stripTrailingZeros().toString()
            return sci.replace(".", ",")
        }

        val bd = BigDecimal.valueOf(value)
            .setScale(maxFractionDigits, RoundingMode.HALF_UP)
            .stripTrailingZeros()

        val plain = bd.toPlainString()
        val isNeg = plain.startsWith("-")
        val unsigned = if (isNeg) plain.substring(1) else plain
        val parts = unsigned.split(".")
        val intPart = groupThousands(parts[0])
        val result = if (parts.size == 2 && parts[1].isNotEmpty()) {
            "$intPart,${parts[1]}"
        } else {
            intPart
        }
        return if (isNeg && result != "0") "-$result" else result
    }

    fun groupThousands(digits: String): String {
        if (digits.length <= 3) return digits
        val sb = StringBuilder()
        val rem = digits.length % 3
        if (rem > 0) {
            sb.append(digits.substring(0, rem))
        }
        var i = rem
        while (i < digits.length) {
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(digits.substring(i, i + 3))
            i += 3
        }
        return sb.toString()
    }

    fun formatExpressionForDisplay(raw: String): String {
        return formatExpressionWithMapping(raw).displayText
    }

    fun formatExpressionWithMapping(raw: String, groupDigits: Boolean = true): FormattedMapping {
        if (raw.isEmpty()) {
            return FormattedMapping(
                displayText = "",
                rawToDisplay = intArrayOf(0),
                displayToRaw = intArrayOf(0)
            )
        }

        val sb = StringBuilder(raw.length + 8)
        val rawToDisp = IntArray(raw.length + 1)
        val dispToRaw = ArrayList<Int>(raw.length + 10)

        rawToDisp[0] = 0
        dispToRaw.add(0)

        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c.isDigit()) {
                val start = i
                while (i < raw.length && raw[i].isDigit()) i++
                val isAfterComma = start > 0 && raw[start - 1] == ','
                val isExponentDigits =
                    (start > 0 && raw[start - 1] == 'E') ||
                        (start > 1 && raw[start - 2] == 'E' && raw[start - 1] in setOf('+', '-', '−'))
                val len = i - start

                if (!groupDigits || isAfterComma || isExponentDigits || len <= 3) {
                    for (k in start until i) {
                        sb.append(raw[k])
                        rawToDisp[k + 1] = sb.length
                        dispToRaw.add(k + 1)
                    }
                } else {
                    val rem = len % 3
                    val firstGroupEnd = if (rem == 0) 3 else rem
                    for (offset in 0 until len) {
                        if (offset >= firstGroupEnd && (offset - firstGroupEnd) % 3 == 0) {
                            sb.append(' ')
                            dispToRaw.add(start + offset)
                        }
                        sb.append(raw[start + offset])
                        rawToDisp[start + offset + 1] = sb.length
                        dispToRaw.add(start + offset + 1)
                    }
                }
            } else {
                sb.append(c)
                rawToDisp[i + 1] = sb.length
                dispToRaw.add(i + 1)
                i++
            }
        }

        return FormattedMapping(
            displayText = sb.toString(),
            rawToDisplay = rawToDisp,
            displayToRaw = dispToRaw.toIntArray()
        )
    }

    fun snapCursorOutOfFunctions(raw: String, index: Int): Int {
        val clamped = index.coerceIn(0, raw.length)
        var pos = 0
        while (pos < raw.length) {
            val matched = FUNCTION_TOKENS.firstOrNull { raw.startsWith(it, pos) }
            if (matched != null) {
                val end = pos + matched.length
                if (clamped > pos && clamped < end) {
                    return if (clamped - pos <= end - clamped) pos else end
                }
                pos = end
            } else {
                pos++
            }
        }
        return clamped
    }

    fun sanitizePastedExpression(clipboardText: String, maxDigitsPerNumber: Int = 15): String {
        if (clipboardText.length > MAX_EXPRESSION_LENGTH) return ""
        val normalized = clipboardText
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace("\n", "")
            .replace("\r", "")
            .replace(".", ",")
            .replace("-", "−")
            .replace("*", "×")
            .replace("/", "÷")
            .trim()

        val sb = StringBuilder()
        var currentDigits = 0
        var currentHasComma = false
        var index = 0
        while (index < normalized.length) {
            val token = FUNCTION_TOKENS.firstOrNull { normalized.startsWith(it, index) }
            if (token != null) {
                sb.append(token)
                index += token.length
                currentDigits = 0
                currentHasComma = false
                continue
            }
            val ch = normalized[index++]
            when {
                ch.isDigit() -> {
                    if (currentDigits < maxDigitsPerNumber) {
                        sb.append(ch)
                        currentDigits++
                    }
                }
                ch == ',' -> {
                    if (!currentHasComma && currentDigits < maxDigitsPerNumber) {
                        if (currentDigits == 0) sb.append('0')
                        sb.append(',')
                        currentHasComma = true
                    }
                }
                ch in setOf('+', '−', '×', '÷', '%', '^', '(', ')', 'π', 'e', 'E', '√', '∛', '!') -> {
                    sb.append(ch)
                    currentDigits = 0
                    currentHasComma = false
                }
                else -> return ""
            }
        }
        return sb.toString()
    }

    fun sanitizePastedNumber(
        clipboardText: String,
        allowNegative: Boolean,
        allowDecimal: Boolean,
        maxDigits: Int
    ): String {
        val cleaned = clipboardText
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace("\n", "")
            .replace("\r", "")
            .replace(".", ",")
            .replace("−", "-")
            .trim()

        val sb = StringBuilder()
        var digits = 0
        var hasComma = false
        var hasSign = false
        for (ch in cleaned) {
            when {
                ch == '-' && allowNegative && !hasSign && sb.isEmpty() -> {
                    sb.append('-')
                    hasSign = true
                }
                ch.isDigit() -> {
                    if (digits < maxDigits) {
                        sb.append(ch)
                        digits++
                    }
                }
                ch == ',' && allowDecimal && !hasComma -> {
                    if (digits == 0) {
                        sb.append('0')
                        digits = 1
                    }
                    sb.append(',')
                    hasComma = true
                }
            }
        }
        return sb.toString()
    }

    private fun computeFactorial(value: Double): Double {
        if (value < 0.0 || value.isNaN() || value.isInfinite()) {
            throw ArithmeticException("Ошибка")
        }
        val rounded = value.roundToInt()
        if (abs(value - rounded) > 1e-9) {
            throw ArithmeticException("Ошибка")
        }
        if (rounded > 170) {
            throw ArithmeticException("Слишком большое число")
        }
        var acc = 1.0
        for (i in 2..rounded) {
            acc *= i
        }
        return acc
    }

    private class Parser(val input: String, val isRadians: Boolean) {
        var pos = 0

        fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+', '-' -> {
                        val add = input[pos++] == '+'
                        val term = parseTerm()
                        val right = if (relativePercent) left * term else term
                        left = if (add) left + right else left - right
                    }
                    else -> break
                }
            }
            return left
        }

        // A single percentage term is relative to the left operand in addition/subtraction.
        private var relativePercent = false
        private var depth = 0

        private inline fun nested(block: () -> Double): Double {
            if (++depth > 64) throw ArithmeticException("Слишком глубокая вложенность")
            val value = block()
            depth--
            return value
        }

        private fun parseTerm(): Double {
            var left = parseUnary()
            while (pos < input.length) {
                val ch = input[pos]
                when {
                    ch == '*' -> {
                        pos++
                        left *= parseUnary()
                        relativePercent = false
                    }
                    ch == '/' -> {
                        pos++
                        val right = parseUnary()
                        if (right == 0.0) throw ArithmeticException("На 0 делить нельзя")
                        left /= right
                        relativePercent = false
                    }
                    // Implicit multiplication: 2(3), (2+3)5, 2π, π2, 2sin(30), 2√(9), 3!2
                    ch == '(' || ch == 'π' || ch == '√' || ch == '∛' || ch.isLetter() || ch.isDigit() -> {
                        left *= parseUnary()
                        relativePercent = false
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseUnary(): Double = nested {
            if (pos < input.length) {
                when (input[pos]) {
                    '+' -> {
                        pos++
                        return@nested parseUnary()
                    }
                    '-' -> {
                        pos++
                        return@nested -parseUnary()
                    }
                }
            }
            parsePower()
        }

        private fun parsePower(): Double {
            val base = parsePostfix()
            if (pos < input.length && input[pos] == '^') {
                pos++
                // Right-associative & supports negative exponents: 2^-3, 2^3^2
                val exponent = parseUnary()
                relativePercent = false
                return base.pow(exponent)
            }
            return base
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            relativePercent = false
            var postfixCount = 0
            while (pos < input.length) {
                when (input[pos]) {
                    '%' -> {
                        pos++
                        value /= 100.0
                        relativePercent = ++postfixCount == 1
                    }
                    '!' -> {
                        pos++
                        value = computeFactorial(value)
                        postfixCount++
                        relativePercent = false
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            if (pos >= input.length) throw IllegalStateException("Unexpected end")

            val ch = input[pos]

            if (ch == '(') {
                pos++
                val inner = parseExpression()
                if (pos < input.length && input[pos] == ')') {
                    pos++
                }
                return inner
            }

            if (ch == 'π') {
                pos++
                return PI
            }

            if (ch == '√') {
                pos++
                val arg = nested { parsePrimary() }
                if (arg < 0.0) throw IllegalArgumentException("Negative sqrt")
                return sqrt(arg)
            }

            if (ch == '∛') {
                pos++
                val arg = parseUnary()
                return cbrt(arg)
            }

            if (ch.isDigit() || ch == '.') {
                return parseNumber()
            }

            if (ch.isLetter()) {
                val start = pos
                while (pos < input.length && input[pos].isLetter()) {
                    pos++
                }
                val ident = input.substring(start, pos)
                if (ident == "e") {
                    return E
                }
                val arg = if (pos < input.length && input[pos] == '(') {
                    pos++
                    val inside = parseExpression()
                    if (pos < input.length && input[pos] == ')') pos++
                    inside
                } else {
                    parseUnary()
                }
                return applyFunction(ident, arg)
            }

            throw IllegalArgumentException("Unexpected char: $ch")
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < input.length) {
                val c = input[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos < input.length && (input[pos] == 'E')) {
                val ePos = pos
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                val expStart = pos
                while (pos < input.length && input[pos].isDigit()) pos++
                if (pos == expStart) pos = ePos
            }
            return input.substring(start, pos).toDouble()
        }

        private fun applyFunction(name: String, arg: Double): Double {
            val radArg = if (isRadians) arg else Math.toRadians(arg)
            return when (name) {
                "sin" -> {
                    if (radArg % PI == 0.0) 0.0 else sin(radArg)
                }
                "cos" -> {
                    val v = cos(radArg)
                    if (abs(v) < 1e-15) 0.0 else v
                }
                "tan" -> {
                    if (abs(cos(radArg)) < 1e-15) throw ArithmeticException("Ошибка")
                    tan(radArg)
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Ошибка")
                    val r = asin(arg)
                    if (isRadians) r else Math.toDegrees(r)
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Ошибка")
                    val r = acos(arg)
                    if (isRadians) r else Math.toDegrees(r)
                }
                "atan" -> {
                    val r = atan(arg)
                    if (isRadians) r else Math.toDegrees(r)
                }
                "sinh" -> sinh(arg)
                "cosh" -> cosh(arg)
                "tanh" -> tanh(arg)
                "asinh" -> asinh(arg)
                "acosh" -> {
                    if (arg < 1.0) throw ArithmeticException("Ошибка")
                    acosh(arg)
                }
                "atanh" -> {
                    if (arg <= -1.0 || arg >= 1.0) throw ArithmeticException("Ошибка")
                    atanh(arg)
                }
                "ln" -> {
                    if (arg <= 0.0) throw IllegalArgumentException("ln <= 0")
                    ln(arg)
                }
                "log" -> {
                    if (arg <= 0.0) throw IllegalArgumentException("log <= 0")
                    log10(arg)
                }
                "abs" -> abs(arg)
                "sqrt" -> {
                    if (arg < 0.0) throw IllegalArgumentException("sqrt < 0")
                    sqrt(arg)
                }
                "cbrt" -> cbrt(arg)
                "exp" -> exp(arg)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
        }
    }
}
