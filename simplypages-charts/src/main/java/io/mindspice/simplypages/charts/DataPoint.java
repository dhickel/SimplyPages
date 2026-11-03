package io.mindspice.simplypages.charts;

/**
 * A finite numeric point for a scatter chart.
 * @param x finite horizontal coordinate
 * @param y finite vertical coordinate
 */
public record DataPoint(double x, double y) {
    /** Rejects nonfinite coordinates. */
    public DataPoint {
        x = ChartValidation.finite(x, "x");
        y = ChartValidation.finite(y, "y");
    }
}
