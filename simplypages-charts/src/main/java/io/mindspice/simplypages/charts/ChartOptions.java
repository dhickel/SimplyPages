package io.mindspice.simplypages.charts;

import java.util.Objects;

/**
 * Immutable chart presentation options. Text fields must be non-null; dimensions
 * must be at least 320 by 240. Empty text is permitted.
 *
 * @param title chart title
 * @param description accessible description, or empty for the generated default
 * @param width SVG view width, at least 320
 * @param height SVG view height, at least 240
 * @param xAxisLabel horizontal axis label
 * @param yAxisLabel vertical axis label
 */
public record ChartOptions(String title, String description, int width, int height,
                           String xAxisLabel, String yAxisLabel) {
    /** Validates the text and minimum dimensions. */
    public ChartOptions {
        title = Objects.requireNonNull(title, "title cannot be null");
        description = Objects.requireNonNull(description, "description cannot be null");
        xAxisLabel = Objects.requireNonNull(xAxisLabel, "xAxisLabel cannot be null");
        yAxisLabel = Objects.requireNonNull(yAxisLabel, "yAxisLabel cannot be null");
        if (width < 320 || height < 240) {
            throw new IllegalArgumentException("width must be at least 320 and height at least 240");
        }
    }

    /**
     * Creates options with a 720 by 400 view and empty description and axis labels.
     * @param title non-null title
     * @return default options
     */
    public static ChartOptions create(String title) {
        return new ChartOptions(title, "", 720, 400, "", "");
    }

    /** @param value non-null description
     * @return options with the replacement description
     */
    public ChartOptions withDescription(String value) {
        return new ChartOptions(title, value, width, height, xAxisLabel, yAxisLabel);
    }

    /** @param newWidth view width, at least 320
     * @param newHeight view height, at least 240
     * @return options with the replacement size
     */
    public ChartOptions withSize(int newWidth, int newHeight) {
        return new ChartOptions(title, description, newWidth, newHeight, xAxisLabel, yAxisLabel);
    }

    /** @param xLabel non-null horizontal label
     * @param yLabel non-null vertical label
     * @return options with the replacement labels
     */
    public ChartOptions withAxisLabels(String xLabel, String yLabel) {
        return new ChartOptions(title, description, width, height, xLabel, yLabel);
    }
}
