package io.mindspice.simplypages.charts;

/**
 * An immutable pie slice.
 * @param label non-null slice label
 * @param value finite, nonnegative value
 */
public record PieSlice(String label, double value) {
    /** Rejects a null label or a negative or nonfinite value. */
    public PieSlice {
        label = ChartValidation.requireText(label, "label");
        value = ChartValidation.finite(value, "value");
        if (value < 0) {
            throw new IllegalArgumentException("value cannot be negative");
        }
    }
}
