package io.mindspice.simplypages.charts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable categorical data for bar and line charts. Lists are copied and
 * cannot contain nulls; every series must have one value per category.
 *
 * @param categories category labels
 * @param series named series aligned with the categories
 */
public record CategoricalData(List<String> categories, List<ChartSeries> series) {
    /** Copies and validates both lists and their dimensions. */
    public CategoricalData {
        Objects.requireNonNull(categories, "categories cannot be null");
        List<String> categoryCopy = new ArrayList<>(categories.size());
        for (int i = 0; i < categories.size(); i++) {
            categoryCopy.add(ChartValidation.requireText(categories.get(i), "categories[" + i + "]"));
        }
        categories = List.copyOf(categoryCopy);

        Objects.requireNonNull(series, "series cannot be null");
        List<ChartSeries> seriesCopy = new ArrayList<>(series.size());
        for (int i = 0; i < series.size(); i++) {
            ChartSeries value = Objects.requireNonNull(series.get(i), "series[" + i + "] cannot be null");
            if (value.values().size() != categories.size()) {
                throw new IllegalArgumentException("series[" + i + "] dimension does not match categories");
            }
            seriesCopy.add(value);
        }
        series = List.copyOf(seriesCopy);
    }
}
