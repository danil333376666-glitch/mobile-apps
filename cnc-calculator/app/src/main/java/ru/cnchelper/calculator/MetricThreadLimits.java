package ru.cnchelper.calculator;

final class MetricThreadLimits {
    // ГОСТ 16093-2004, таблицы 3–6: значения 6-го квалитета в мкм.
    private static final double[] PITCH = {.2, .25, .3, .35, .4, .45, .5, .6, .7, .75, .8, 1,
            1.25, 1.5, 1.75, 2, 2.5, 3, 3.5, 4, 4.5, 5, 5.5, 6, 8};
    private static final int[] EXTERNAL_MAJOR = {56, 67, 75, 85, 95, 100, 106, 125, 140, 140, 150,
            180, 212, 236, 265, 280, 335, 375, 425, 475, 500, 530, 560, 600, 710};
    private static final int[] INTERNAL_MINOR = {60, 71, 85, 100, 112, 125, 140, 160, 180, 190, 200,
            236, 265, 300, 335, 375, 450, 500, 560, 600, 670, 710, 750, 800, 1000};
    private static final double[] DIAMETER_MAX = {1.4, 2.8, 5.6, 11.2, 22.4, 45, 90, 180};
    private static final double[][] GROUP_PITCH = {
            {.2,.25,.3}, {.2,.25,.35,.4,.45}, {.25,.35,.5,.6,.7,.75,.8},
            {.25,.35,.5,.75,1,1.25,1.5}, {.35,.5,.75,1,1.25,1.5,1.75,2,2.5},
            {.5,.75,1,1.5,2,3,3.5,4,4.5}, {.5,.75,1,1.5,2,3,4,5,5.5,6},
            {.75,1,1.5,2,3,4,6,8}
    };
    private static final int[][] EXTERNAL_PITCH_DIAMETER = {
            {48,53,56}, {50,56,63,67,71}, {56,67,75,85,90,90,95},
            {63,71,85,100,112,118,132}, {75,90,106,118,132,140,150,160,170},
            {95,112,125,150,170,200,212,224,236}, {100,118,140,160,180,212,236,250,265,280},
            {125,150,170,190,224,250,300,335}
    };
    private static final int[][] INTERNAL_PITCH_DIAMETER = {
            {63,71,75}, {67,75,85,90,95}, {75,90,100,112,118,118,125},
            {85,95,112,132,150,160,180}, {100,118,140,160,180,190,200,212,224},
            {125,150,170,200,224,265,280,300,315}, {132,160,190,212,236,280,315,335,355,375},
            {170,200,224,250,300,335,400,450}
    };

    record Range(double low, double high) {
        double mean() { return (low + high) / 2; }
    }

    record Limits(Range major, Range pitchDiameter, Range minor, Range root, double maxRootTruncation) {}

    record RootGeometry(double cMin, double cMax, double rMaxReference, double rMin) {
        static RootGeometry from(double pitch, double h, Limits limits) {
            // H/6 gives the reference rounding of the nominal external root.
            return new RootGeometry(pitch / 8, limits == null ? Double.NaN : limits.maxRootTruncation(),
                    h / 6, pitch / 8);
        }
    }

    private MetricThreadLimits() {}

    static Limits forSize(boolean internal, double diameter, double pitch, WorkshopMath.ThreadSize geometry) {
        // Keep 6H/6h for tabulated standard combinations. ГОСТ recommends other internal grades up to M1.4.
        if (internal && diameter <= 1.4 || index(MetricPitch.forDiameter(diameter), pitch) < 0) return null;
        int group = WorkshopMath.interval(diameter, DIAMETER_MAX);
        if (group < 0) return null;
        int pitchInGroup = index(GROUP_PITCH[group], pitch);
        int pitchIndex = index(PITCH, pitch);
        if (pitchInGroup < 0 || pitchIndex < 0) return null;

        if (internal) {
            double pitchTolerance = INTERNAL_PITCH_DIAMETER[group][pitchInGroup] / 1000.0;
            double minorTolerance = INTERNAL_MINOR[pitchIndex] / 1000.0;
            return new Limits(new Range(diameter, Double.NaN),
                    new Range(geometry.middle(), geometry.middle() + pitchTolerance),
                    new Range(geometry.minor(), geometry.minor() + minorTolerance),
                    new Range(diameter, Double.NaN), rootTruncation(pitch, geometry.triangle(), pitchTolerance));
        }

        double pitchTolerance = EXTERNAL_PITCH_DIAMETER[group][pitchInGroup] / 1000.0;
        double majorTolerance = EXTERNAL_MAJOR[pitchIndex] / 1000.0;
        double radiusMin = pitch / 8;
        double h = geometry.triangle();
        double cMax = rootTruncation(pitch, h, pitchTolerance);
        double sharpRoot = diameter - 7 * h / 4 - pitchTolerance;
        // Геометрия впадины для профиля крепежа класса прочности 8.8 и выше (п. 9.2).
        return new Limits(new Range(diameter - majorTolerance, diameter),
                new Range(geometry.middle() - pitchTolerance, geometry.middle()),
                new Range(Double.NaN, geometry.minor()),
                new Range(sharpRoot + 2 * radiusMin, sharpRoot + 2 * cMax), cMax);
    }

    // Clause 9.2 is an external-fastener requirement. Applying the construction with
    // TD2 on the internal screen gives a geometrical comparison only.
    private static double rootTruncation(double pitch, double h, double pitchTolerance) {
        double radiusMin = pitch / 8;
        return h / 4 - radiusMin * (1 - Math.cos(Math.PI / 3
                - Math.acos(1 - pitchTolerance / (4 * radiusMin)))) + pitchTolerance / 2;
    }

    private static int index(double[] values, double target) {
        for (int i = 0; i < values.length; i++) if (values[i] == target) return i;
        return -1;
    }
}
