package io.mindspice.simplypages.charts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable named scatter series.
 * @param name non-null series name
 * @param points non-null points, copied into an unmodifiable list
 */
public record ScatterSeries(String name, List<DataPoint> points) {
    /** Copies the points and rejects nulls. */
    public ScatterSeries {
        name = ChartValidation.requireText(name, "name");
        Objects.requireNonNull(points, "points cannot be null");
        List<DataPoint> copy = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            copy.add(Objects.requireNonNull(points.get(i), "points[" + i + "] cannot be null"));
        }
        points = List.copyOf(copy);
    }
}
