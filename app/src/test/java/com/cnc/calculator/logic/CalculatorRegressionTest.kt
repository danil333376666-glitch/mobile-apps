package com.cnc.calculator.logic

import com.cnc.calculator.model.ConverterCategory
import com.cnc.calculator.model.ToolId
import org.junit.Assert.*
import org.junit.Test

class CalculatorRegressionTest {
    private fun result(input: String) = MathEvaluator.evaluate(input, false) as EvalResult.Success

    @Test fun smallResultsCanBeUsedInTheNextCalculation() {
        val tiny = result("10^−18")
        assertEquals(1e-18, tiny.value, 1e-32)
        assertEquals(1.0, result(tiny.formatted + "×10^18").value, 1e-14)
    }

    @Test fun relativePercentAppliesOnlyToStandaloneTerms() {
        mapOf("200+10%" to 220.0, "200−10%" to 180.0, "200+10%×2" to 200.2,
            "100+2×10%" to 100.2, "200+(10%)" to 200.1,
            "200+(5+5)%" to 220.0, "200+−10%" to 180.0).forEach { (expression, expected) ->
            assertEquals(expression, expected, result(expression).value, 1e-12)
        }
    }

    @Test fun powerUnaryAndImplicitMultiplication() {
        assertEquals(512.0, result("2^3^2").value, 0.0)
        assertEquals(-4.0, result("−2^2").value, 0.0)
        assertEquals(2.125, result("2+2^−3").value, 0.0)
        assertEquals(14.0, result("2(3+4").value, 0.0)
        assertTrue(MathEvaluator.evaluate("1,2,3", false) is EvalResult.Error)
    }

    @Test fun nestedInputTerminates() {
        assertEquals(41.0, result("1+(".repeat(40) + "1" + ")".repeat(40)).value, 0.0)
        assertTrue(MathEvaluator.evaluate("√".repeat(600) + "1", false) is EvalResult.Error)
    }

    @Test fun clipboardPreservesFunctionsAndExponents() {
        val input = MathEvaluator.sanitizePastedExpression("sin(30) + 1.5E-3")
        assertEquals(0.5015, result(input).value, 1e-12)
        assertEquals("", MathEvaluator.sanitizePastedExpression("7kg"))
    }

    @Test fun binaryAndDecimalStorageHaveExplicitUnitsInBothConverters() {
        for (units in listOf(ConverterLogic.unitsFor(ConverterCategory.DATA), ToolsMathEngine.extendedUnitsFor(ToolId.UNIT_STORAGE)!!)) {
            val bytes = units.single { it.id == "b" }
            for ((id, expected) in mapOf("mb" to 1048576.0, "mb_si" to 1000000.0)) {
                val from = units.single { it.id == id }
                assertEquals(expected, ConverterLogic.convert(ConverterCategory.DATA, 1.0, from, bytes), 0.0)
                assertEquals(expected, ToolsMathEngine.convertExtended(ToolId.UNIT_STORAGE, 1.0, from, bytes), 0.0)
            }
        }
    }

    @Test fun factorsCoverLargePrimesAndSemiprimes() {
        val prime = 2305843009213693951L
        assertEquals(listOf(prime), ToolsMathEngine.primeFactors(prime))
        assertEquals(listOf(1000000007L, 1000000009L), ToolsMathEngine.primeFactors(1000000016000000063L))
        assertEquals(listOf(2L, 2L, 3L), ToolsMathEngine.primeFactors(12))
        assertEquals(emptyList<Long>(), ToolsMathEngine.primeFactors(1))
    }

    @Test fun gcdAndLcmHandleLongMinValue() {
        val magnitude = Long.MIN_VALUE.toBigInteger().abs()
        assertEquals(magnitude, ToolsMathEngine.gcd(Long.MIN_VALUE, 0L))
        assertEquals(magnitude * 3.toBigInteger(), ToolsMathEngine.lcm(Long.MIN_VALUE, 3L))
    }
}
