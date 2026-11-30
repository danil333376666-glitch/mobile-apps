package ru.cnchelper.calculator;

final class MetricPitch {
    private MetricPitch() {}

    // ГОСТ 8724-2002, таблица 1. Ноль обозначает отсутствие крупного шага.
    static double[] forDiameter(double diameter) {
        return switch ((int) (diameter * 2)) {
            case 2 -> new double[]{0.25, 0.2};
            case 4 -> new double[]{0.4, 0.25};
            case 5 -> new double[]{0.45, 0.35};
            case 6 -> new double[]{0.5, 0.35};
            case 7 -> new double[]{0.6, 0.35};
            case 8 -> new double[]{0.7, 0.5};
            case 9 -> new double[]{0.75, 0.5};
            case 10 -> new double[]{0.8, 0.5};
            case 11 -> new double[]{0, 0.5};
            case 12 -> new double[]{1, 0.75, 0.5};
            case 14 -> new double[]{1, 0.75, 0.5};
            case 16 -> new double[]{1.25, 1, 0.75, 0.5};
            case 18 -> new double[]{1.25, 1, 0.75, 0.5};
            case 20 -> new double[]{1.5, 1.25, 1, 0.75, 0.5};
            case 22 -> new double[]{1.5, 1, 0.75, 0.5};
            case 24 -> new double[]{1.75, 1.5, 1.25, 1, 0.75, 0.5};
            case 28 -> new double[]{2, 1.5, 1.25, 1, 0.75, 0.5};
            case 30 -> new double[]{0, 1.5, 1};
            case 32 -> new double[]{2, 1.5, 1, 0.75, 0.5};
            case 34 -> new double[]{0, 1.5, 1};
            case 36 -> new double[]{2.5, 2, 1.5, 1, 0.75, 0.5};
            case 40 -> new double[]{2.5, 2, 1.5, 1, 0.75, 0.5};
            case 44 -> new double[]{2.5, 2, 1.5, 1, 0.75, 0.5};
            case 48 -> new double[]{3, 2, 1.5, 1, 0.75};
            case 50 -> new double[]{0, 2, 1.5, 1};
            case 52 -> new double[]{0, 1.5};
            case 54 -> new double[]{3, 2, 1.5, 1, 0.75};
            case 56 -> new double[]{0, 2, 1.5, 1};
            case 60 -> new double[]{3.5, 3, 2, 1.5, 1, 0.75};
            case 64 -> new double[]{0, 2, 1.5};
            case 66 -> new double[]{3.5, 3, 2, 1.5, 1, 0.75};
            case 70 -> new double[]{0, 1.5};
            case 72 -> new double[]{4, 3, 2, 1.5, 1};
            case 76 -> new double[]{0, 1.5};
            case 78 -> new double[]{4, 3, 2, 1.5, 1};
            case 80 -> new double[]{0, 3, 2, 1.5};
            case 84 -> new double[]{4.5, 4, 3, 2, 1.5, 1};
            case 90 -> new double[]{4.5, 4, 3, 2, 1.5, 1};
            case 96 -> new double[]{5, 4, 3, 2, 1.5, 1};
            case 100 -> new double[]{0, 3, 2, 1.5};
            case 104 -> new double[]{5, 4, 3, 2, 1.5, 1};
            case 110 -> new double[]{0, 4, 3, 2, 1.5};
            case 112 -> new double[]{5.5, 4, 2, 1.5, 1};
            case 116 -> new double[]{0, 4, 3, 2, 1.5};
            case 120 -> new double[]{5.5, 4, 3, 2, 1.5, 1};
            case 124 -> new double[]{0, 4, 3, 2, 1.5};
            case 128 -> new double[]{6, 4, 3, 2, 1.5, 1};
            case 130 -> new double[]{0, 4, 3, 2, 1.5};
            case 136 -> new double[]{6, 4, 3, 2, 1.5, 1};
            case 140 -> new double[]{0, 6, 4, 3, 2, 1.5};
            case 144 -> new double[]{0, 4, 3, 2, 1.5, 1};
            case 150 -> new double[]{0, 4, 3, 2, 1.5};
            case 152 -> new double[]{0, 6, 4, 3, 2, 1.5, 1};
            case 156 -> new double[]{0, 2};
            case 160 -> new double[]{0, 6, 4, 3, 2, 1.5, 1};
            case 164 -> new double[]{0, 2};
            case 170 -> new double[]{0, 6, 4, 3, 2, 1.5};
            case 180 -> new double[]{0, 6, 4, 3, 2, 1.5};
            case 190 -> new double[]{0, 6, 4, 3, 2, 1.5};
            case 200 -> new double[]{0, 6, 4, 3, 2, 1.5};
            default -> new double[0];
        };
    }
}
