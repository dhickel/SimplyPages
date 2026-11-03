package io.mindspice.simplypages.charts;

import java.util.List;

/**
 * Immutable named categorical series.
 * @param name non-null series name
 * @param values non-null finite values, copied into an unmodifiable list
 */
public record ChartSeries(String name, List<Double> values) {
    /** Copies the values and rejects nulls and nonfinite numbers. */
    public ChartSeries {
        name = ChartValidation.requireText(name, "name");
        values = ChartValidation.finiteValues(values, "values");
    }
}
