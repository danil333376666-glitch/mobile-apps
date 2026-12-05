package com.cnc.calculator.logic

import com.cnc.calculator.data.CncControllerBrand
import com.cnc.calculator.data.CncControllersDatabase
import com.cnc.calculator.data.WorkshopReferenceData
import com.cnc.calculator.data.HaasDatabase
import com.cnc.calculator.data.MaterialsDatabase
import com.cnc.calculator.data.SavedCurrencyRates
import com.cnc.calculator.data.parseCurrencyRates
import com.cnc.calculator.ui.screens.referenceFraction
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WorkshopEnginesTest {

    @Test fun batchTimeIncludesSetupOnceAndCountsOnlyCompleteCyclesPerShift() {
        val estimate = QuickCalcEngine.calcBatchTime(85.0, 15.0, 120, 25.0, "8".toBigDecimal())!!
        assertEquals(0, "13500".toBigDecimal().compareTo(estimate.totalSeconds))
        assertEquals("273".toBigInteger(), estimate.partsPerShift)
        assertEquals(36.0, estimate.partsPerHour, 0.0)

        val exact = QuickCalcEngine.calcBatchTime(0.1, 0.2, 1, 0.0, "0.001".toBigDecimal())!!
        assertEquals("12".toBigInteger(), exact.partsPerShift)
        val setupUsesWholeShift = QuickCalcEngine.calcBatchTime(60.0, 0.0, 1, 30.0, "0.5".toBigDecimal())!!
        assertEquals("0".toBigInteger(), setupUsesWholeShift.partsPerShift)
    }

    @Test fun barCutChargesEveryCutAndHandlesExactFitsAndPartialLastBars() {
        val bar = "1000".toBigDecimal()
        val piece = "97.5".toBigDecimal()
        val kerf = "2.5".toBigDecimal()
        val clamp = "100".toBigDecimal()
        val partial = BarCutEngine.calculate(bar, piece, kerf, clamp, 20)!!
        assertEquals("9".toBigInteger(), partial.piecesPerBar)
        assertEquals("3".toBigInteger(), partial.barsNeeded)
        assertEquals("2".toBigInteger(), partial.piecesOnLastBar)
        assertEquals(0, "700".toBigDecimal().compareTo(partial.lastBarFreeMm))
        assertEquals(0, partial.fullBarFreeMm.signum())

        val full = BarCutEngine.calculate(bar, piece, kerf, clamp, 18)!!
        assertEquals("2".toBigInteger(), full.barsNeeded)
        assertEquals("9".toBigInteger(), full.piecesOnLastBar)
        assertEquals(0, full.lastBarFreeMm.signum())
        assertNull(BarCutEngine.calculate(bar, bar, kerf, clamp, 1))
    }

    @Test fun g50CalcAndReversePickWorkAccurately() {
        val r = WorkshopG50Logic.calculate(maxRpm = 1200.0, targetVc = 240.0, diameterMm = 130.0)!!
        assertEquals(587.65, r.actualRpmAtD, 0.2)
        assertFalse(r.isClampedAtD)
        assertEquals(63.662, r.transitionDiameterMm, 0.02)

        val pick = WorkshopG50Logic.pickByTargetRpm(targetDiameterMm = 80.0, desiredRpm = 800.0, maxRpm = 1200.0)!!
        assertEquals(201.06, pick.requiredVc, 0.1)
        assertFalse(pick.isDesiredExceedingG50)
        assertEquals(800.0, pick.g50Summary.actualRpmAtD, 0.5)
    }

    @Test fun metricExternalAndInternalThreadsMatchAllReferenceScreenshots() {
        // M6 x 1 - 6h (external)
        val t6 = ThreadEngine.calculateMetric(ThreadKind.EXTERNAL, 6.0, 1.0, PitchGroup.COARSE, "6h")
        assertEquals(4.622, t6.rootDim.min, 0.001)
        assertEquals(4.762, t6.rootDim.avg, 0.001)
        assertEquals(4.901, t6.rootDim.max, 0.001)
        assertEquals(0.264, t6.cMax, 0.001)

        // M14 x 2 - 6h (external)
        val t14 = ThreadEngine.calculateMetric(ThreadKind.EXTERNAL, 14.0, 2.0, PitchGroup.COARSE, "6h")
        assertEquals(11.309, t14.rootDim.min, 0.001)
        assertEquals(11.544, t14.rootDim.avg, 0.001)
        assertEquals(11.780, t14.rootDim.max, 0.001)

        // M12 x 1.75 - 6g (external)
        val t12 = ThreadEngine.calculateMetric(ThreadKind.EXTERNAL, 12.0, 1.75, PitchGroup.COARSE, "6g")
        assertEquals(10.038, t12.minorDim.min, 0.001)
        assertEquals(10.055, t12.minorDim.avg, 0.001)
        assertEquals(10.072, t12.minorDim.max, 0.001)
        assertEquals(-0.034, t12.minorDim.upperDev, 0.001)
        assertEquals(-0.068, t12.minorDim.lowerDev, 0.001)
        assertEquals(9.601, t12.rootDim.min, 0.001)
        assertEquals(10.027, t12.rootDim.max, 0.001)

        // M18 x 2.5 - 6G (internal — screenshots 15478.jpg & 15480.jpg)
        val t18 = ThreadEngine.calculateMetric(ThreadKind.INTERNAL, 18.0, 2.5, PitchGroup.COARSE, "6G")
        assertEquals(1.353, t18.threadDepthMm, 0.001)
        assertEquals(15.294, t18.minorDim.nominal, 0.001)
        assertEquals(15.336, t18.minorDim.min, 0.001)
        assertEquals(15.561, t18.minorDim.avg, 0.001)
        assertEquals(15.786, t18.minorDim.max, 0.001)
        assertEquals(15.500, t18.recommendedDrillMm!!, 0.001)
        assertEquals(16.418, t18.pitchDim.min, 0.001)
        assertEquals(16.530, t18.pitchDim.avg, 0.001)
        assertEquals(16.642, t18.pitchDim.max, 0.001)
        assertEquals(18.042, t18.majorDim.min, 0.001)
        assertEquals(18.334, t18.majorDim.avg, 0.001)
        assertEquals(18.627, t18.majorDim.max, 0.001)
        assertEquals(0.3125, t18.cMin, 0.001)
        assertEquals(0.624, t18.cMax, 0.001)
        assertEquals(0.361, t18.rMax, 0.001)
        assertEquals(0.3125, t18.rMin, 0.001)
    }

    @Test fun knurlingTeethCountIs63ForD20P1() {
        val k = KnurlingEngine.calculate(KnurlPattern.STRAIGHT, KnurlMethod.FORMING, 20.0, 1.0, 30.0)!!
        assertEquals(63, k.idealVariant.teethCount)
        assertEquals(listOf(2, 1, 0, -1, -2, -3, -4, -5), k.variants.map { it.offsetSteps })
    }

    @Test fun quickCalcMassAndMaterialsChecks() {
        assertEquals(16, QuickCalcMode.entries.size)
        assertEquals(40, WeightBadgeTier.entries.size)
        assertEquals(WeightBadgeTier.FEATHER, WeightBadgeTier.forWeightKg(0.004999))
        assertEquals(WeightBadgeTier.WASHER, WeightBadgeTier.forWeightKg(0.005))
        assertEquals(WeightBadgeTier.DUMBBELL, WeightBadgeTier.forWeightKg(4.0))
        assertEquals(WeightBadgeTier.SEDAN_CAR, WeightBadgeTier.forWeightKg(1500.0))
        assertTrue(MaterialsDatabase.allMaterials.size >= 100)
        assertTrue(HaasDatabase.gCodes.size >= 35)
        assertTrue(HaasDatabase.mCodes.size >= 30)
        assertTrue(HaasDatabase.alarms.size >= 60)
        assertTrue(CncControllersDatabase.fanucGCodes.size >= 25)
        assertTrue(CncControllersDatabase.siemensGCodes.size >= 20)
        assertEquals(8, CncControllerBrand.entries.size)
        CncControllerBrand.entries.forEach { b ->
            assertTrue(CncControllersDatabase.gCodesFor(b).size >= 15)
            assertTrue(CncControllersDatabase.mCodesFor(b).size >= 8)
        }
        assertTrue(WorkshopReferenceData.items.size >= 20)
    }

    @Test fun iso286HoleK8AndM6SpecialValuesAreExact() {
        val k8 = ToleranceEngine.calculateHole(20.0, "K", 8)!!
        assertEquals(10.0, k8.upperDevUm, 0.01)
        assertEquals(-23.0, k8.lowerDevUm, 0.01)

        val m6 = ToleranceEngine.calculateHole(300.0, "M", 6)!!
        assertEquals(-9.0, m6.upperDevUm, 0.01)
        assertEquals(-41.0, m6.lowerDevUm, 0.01)
    }
    @Test fun triangleAcceptsAllThreeSetsOfInputsAndRejectsDegenerateCases() {
        val triangle = QuickCalcEngine.triangleFromSides(3.0, 4.0, 5.0)!!
        assertEquals(6.0, triangle.area, 1e-10)
        assertEquals(12.0, triangle.perimeter, 1e-10)
        assertEquals(90.0, triangle.gamma, 1e-10)
        assertEquals(5.0, QuickCalcEngine.triangleFromIncludedAngle(3.0, 4.0, 90.0)!!.c, 1e-10)
        assertEquals(4.0, QuickCalcEngine.triangleFromSideAndAngles(3.0, triangle.alpha, triangle.beta)!!.b, 1e-10)
        assertNull(QuickCalcEngine.triangleFromSides(1.0, 2.0, 3.0))
        assertNull(QuickCalcEngine.triangleFromSideAndAngles(3.0, 100.0, 80.0))
    }

    @Test fun additionalQuickCalculationsRejectInvalidInputs() {
        assertEquals(Math.PI * 50 * 1200 / 1000, QuickCalcEngine.cuttingSpeed(50.0, 1200.0)!!, 1e-10)
        assertEquals(240.0, QuickCalcEngine.convertFeed(0.2, 1200.0, true)!!, 1e-10)
        assertEquals(0.2, QuickCalcEngine.convertFeed(240.0, 1200.0, false)!!, 1e-10)
        assertEquals(-0.036, QuickCalcEngine.thermalExpansion(100.0, 12.0, -30.0)!!, 1e-10)
        assertEquals(4.5, QuickCalcEngine.threadLead(1.5, 3)!!, 1e-10)
        assertNull(QuickCalcEngine.convertFeed(240.0, 0.0, false))
        assertNull(QuickCalcEngine.threadLead(1.5, 0))
        assertNull(QuickCalcEngine.calcCuttingPower(50.0, 180.0, 2.0, 0.2, efficiency = 0.0))
    }

    @Test fun thinWallMassUsesSectionAreaWithoutSubtractingLargeRoundedSquares() {
        val mass = MassEngine.calculate(StockProfile.ROUND_TUBE, 7.85, 100.0, 1e-15, 0.0, 1000.0, 1)!!
        assertEquals(Math.PI * 100.0 * 1e-15 * 7.85 / 1000.0, mass.totalWeightKg, 1e-26)
        assertNull(MassEngine.calculate(StockProfile.ROUND_BAR, 7.85, Double.MAX_VALUE, 0.0, 0.0, 1000.0, 1))
    }

    @Test fun expandedMaterialsHaveUniqueIdsAndSearchHandlesGradeFormatting() {
        val all = MaterialsDatabase.allMaterials
        assertTrue(all.size >= 134)
        assertEquals(all.size, all.map { it.id }.distinct().size)
        assertTrue(MaterialsDatabase.search("12X18H10T").any { it.id == "12x18n10t" })
        assertEquals("16mncr5", MaterialsDatabase.search("16 MnCr-5").first().id)
        assertEquals(2.71, MaterialsDatabase.findById("aa6082").densityGcm3, 0.0)
    }

    @Test fun referenceSeparatesTopLevelFractionsWithoutChangingExpressionGrouping() {
        assertEquals(Triple("n =", "1000 × Vc", "π × D"), referenceFraction("n = (1000 × Vc) ÷ (π × D)"))
        assertEquals(Triple("h_конуса =", "D", "2 × tg(α ÷ 2)"), referenceFraction("h_конуса = D ÷ (2 × tg(α ÷ 2))"))
        assertNull(referenceFraction("h = R − √(R² − (L ÷ 2)²)"))
        assertNull(referenceFraction("Rz ≈ (f² ÷ (8 × R)) × 1000"))
    }

    @Test fun officialCurrencySnapshotUsesNominalAndDateForCrossRates() {
        val rows = listOf("USD" to "90,00", "EUR" to "100,00", "CNY" to "12,50", "GBP" to "115,00",
            "KZT" to "20,00", "BYN" to "28,00", "TRY" to "2,50", "AED" to "24,00")
        val xml = rows.joinToString("", prefix = "<ValCurs Date=\"04.12.2026\">", postfix = "</ValCurs>") { (code, value) ->
            val nominal = if (code == "KZT") 100 else 1
            "<Valute><CharCode>$code</CharCode><Nominal>$nominal</Nominal><Value>$value</Value></Valute>"
        }
        val rates = parseCurrencyRates(xml)
        assertEquals(LocalDate.of(2026, 12, 4), rates.date)
        assertEquals(20.0, rates.convert(100.0, "kzt", "rub")!!, 1e-10)
        assertEquals(9.0, rates.convert(10.0, "usd", "eur")!!, 1e-10)
        assertNull(rates.convert(10.0, "xxx", "rub"))
        assertTrue(SavedCurrencyRates(rates, 100L).isRecent(200L))
        assertFalse(SavedCurrencyRates(rates, 100L).isRecent(3_600_100L))
        assertThrows(IllegalArgumentException::class.java) {
            parseCurrencyRates("<!DOCTYPE ValCurs []>$xml")
        }
    }

}
