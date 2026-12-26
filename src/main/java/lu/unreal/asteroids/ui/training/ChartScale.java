package lu.unreal.asteroids.ui.training;

/** Turns values from 0 to a highest one into positions on an axis. */
record ChartScale(double highest, double start, double end) {
    double position(double value) {
        return start + (end - start) * value / highest;
    }

    double value(double position) {
        return end == start ? 0 : (position - start) / (end - start) * highest;
    }

    /**
     * Returns the smallest round step that divides an axis into few enough parts: 1, 2 or 5 times a power of ten.
     *
     * @param highest the end of the axis, above 0
     * @param mostSteps the largest number of steps from 0 to the end
     */
    static double step(double highest, int mostSteps) {
        double exact = highest / Math.max(1, mostSteps);
        double power = Math.pow(10, Math.floor(Math.log10(exact)));
        for (int digit : new int[] {1, 2, 5}) {
            if (digit * power >= exact * (1 - 1e-9)) {
                return digit * power;
            }
        }
        return 10 * power;
    }
}
