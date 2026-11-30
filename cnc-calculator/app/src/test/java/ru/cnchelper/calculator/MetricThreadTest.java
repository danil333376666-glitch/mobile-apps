package ru.cnchelper.calculator;

import org.junit.Test;

import static org.junit.Assert.*;

public class MetricThreadTest {
    private static final double DISPLAY_TOLERANCE = 0.0005;

    @Test public void m8CoarseExternalMatchesReference() {
        var profile = WorkshopMath.thread(false, 8, 1.25);
        var limits = MetricThreadLimits.forSize(false, 8, 1.25, profile);
        assertNotNull(limits);
        assertEquals(0.767, profile.depth(), DISPLAY_TOLERANCE);
        assertEquals(7.188, profile.middle(), DISPLAY_TOLERANCE);
        assertEquals(6.647, profile.minor(), DISPLAY_TOLERANCE);
        assertEquals(6.466, profile.root(), DISPLAY_TOLERANCE);
        range(limits.major(), 7.788, 7.894, 8);
        range(limits.pitchDiameter(), 7.070, 7.129, 7.188);
        range(limits.root(), 6.300, 6.460, 6.619);
        assertEquals(+.153, limits.root().high() - profile.root(), DISPLAY_TOLERANCE);
        assertEquals(-.166, limits.root().low() - profile.root(), DISPLAY_TOLERANCE);
        assertTrue(Double.isNaN(limits.minor().low()));
        var rounding = MetricThreadLimits.RootGeometry.from(1.25, profile.triangle(), limits);
        assertEquals(.156, rounding.cMin(), DISPLAY_TOLERANCE);
        assertEquals(.316, rounding.cMax(), DISPLAY_TOLERANCE);
        assertEquals(.180, rounding.rMaxReference(), DISPLAY_TOLERANCE);
        assertEquals(.156, rounding.rMin(), DISPLAY_TOLERANCE);
    }

    @Test public void m6CoarseInternalMatchesTabulatedDiameters() {
        var profile = WorkshopMath.thread(true, 6, 1);
        var limits = MetricThreadLimits.forSize(true, 6, 1, profile);
        assertNotNull(limits);
        assertEquals(.541, profile.depth(), DISPLAY_TOLERANCE);
        range(limits.pitchDiameter(), 5.350, 5.425, 5.500);
        range(limits.minor(), 4.917, 5.035, 5.153);
        assertEquals(6, limits.major().low(), 0);
        assertTrue(Double.isNaN(limits.major().high()));
        assertEquals(.288, limits.maxRootTruncation(), DISPLAY_TOLERANCE);
    }

    @Test public void nonstandardPitchRetainsGeometryWithoutTabularLimits() {
        var profile = WorkshopMath.thread(false, 8, 1.27);
        assertNull(MetricThreadLimits.forSize(false, 8, 1.27, profile));
        assertTrue(profile.root() > 0);
        assertTrue(Double.isNaN(MetricThreadLimits.RootGeometry.from(1.27, profile.triangle(), null).cMax()));
    }

    @Test public void standardPitchTablesAndRootLimitsAreConsistent() {
        for (int index = 2; index <= 200; index++) {
            double diameter = index / 2.0;
            for (double pitch : MetricPitch.forDiameter(diameter)) {
                if (pitch <= 0) continue;
                var profile = WorkshopMath.thread(false, diameter, pitch);
                var limits = MetricThreadLimits.forSize(false, diameter, pitch, profile);
                if (limits == null) continue;
                assertTrue(limits.root().low() <= limits.root().high());
                assertTrue(limits.root().high() <= limits.minor().high());
                assertTrue(limits.pitchDiameter().low() <= limits.pitchDiameter().high());
            }
        }
    }

    @Test public void massExamplesCoverGramsAndTonnes() {
        assertEquals(MassComparison.SOAP, MassComparison.nearest(.1));
        assertEquals(MassComparison.DUMBBELL, MassComparison.nearest(4));
        assertEquals(MassComparison.CAR, MassComparison.nearest(1500));
        assertEquals(43, MassComparison.values().length);
    }

    private static void range(MetricThreadLimits.Range range, double low, double mean, double high) {
        assertEquals(low, range.low(), DISPLAY_TOLERANCE);
        assertEquals(mean, range.mean(), DISPLAY_TOLERANCE);
        assertEquals(high, range.high(), DISPLAY_TOLERANCE);
    }
}
