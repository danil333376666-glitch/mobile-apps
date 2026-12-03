package com.cnc.calculator.logic

import com.cnc.calculator.data.CncControllerBrand
import com.cnc.calculator.data.CncControllersDatabase
import com.cnc.calculator.data.WorkshopReferenceData
import com.cnc.calculator.data.HaasDatabase
import com.cnc.calculator.data.MaterialsDatabase
import org.junit.Assert.*
import org.junit.Test

class WorkshopEnginesTest {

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
        assertEquals(12, QuickCalcMode.entries.size)
        assertEquals(40, WeightBadgeTier.entries.size)
        assertEquals(WeightBadgeTier.FEATHER, WeightBadgeTier.forWeightKg(0.005))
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
}
