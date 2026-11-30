package ru.cnchelper.calculator;

final class WorkshopMath {
    private WorkshopMath() {}

    record Speed(double rpm, double crossover, boolean limited) {}
    record ThreadSize(double middle, double minor, double root, double depth, double triangle) {}
    record Knurl(double circularPitch, long nearest) {
        double diameter(long teeth) { return teeth * circularPitch / Math.PI; }
    }
    record Limits(double lowerDeviation, double upperDeviation) {}

    static double rpm(double cuttingSpeed, double diameter) {
        return 1000 * cuttingSpeed / (Math.PI * diameter);
    }

    static double cuttingSpeed(double rpm, double diameter) {
        return Math.PI * diameter * rpm / 1000;
    }

    static Speed speed(boolean css, double cap, double s, double diameter) {
        double requested = css ? rpm(s, diameter) : s;
        return new Speed(Math.min(cap, requested), css ? rpm(s, cap) : Double.NaN, requested >= cap);
    }

    static ThreadSize thread(boolean internal, double diameter, double pitch) {
        double h = Math.sqrt(3) * pitch / 2;
        double minor = diameter - 5 * h / 4;
        // Use the exact 17H/24 construction in ГОСТ 24705-2004, п. 4.2.
        // The decimal coefficient printed beside it does not reproduce table 1 at every pitch.
        double depth = internal ? 5 * h / 8 : 17 * h / 24;
        double root = internal ? diameter : diameter - 2 * depth;
        return new ThreadSize(diameter - 3 * h / 4, minor, root, depth, h);
    }

    static Knurl knurl(double diameter, double pitch, double angleToAxis) {
        double circular = pitch / Math.cos(Math.toRadians(angleToAxis));
        return new Knurl(circular, Math.max(1, Math.round(Math.PI * diameter / circular)));
    }

    static double roundArea(double diameter) { return Math.PI * diameter * diameter / 4; }
    static double tubeArea(double diameter, double wall) { return Math.PI * wall * (diameter - wall); }
    static double mass(double density, double area, double length) { return density * area * length / 1e9; }

    static int interval(double value, double[] upperBounds) {
        for (int i = 0; i < upperBounds.length; i++) {
            if (value <= upperBounds[i]) return i;
        }
        return -1;
    }
}
