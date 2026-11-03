package io.mindspice.simplypages.charts;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

record ChartAppearance(List<String> colors, boolean legend, boolean grid, boolean points) {
    private static final Pattern COLOR = Pattern.compile("#(?:[0-9A-Fa-f]{3,4}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})");
    private static final List<String> DEFAULT_COLORS = List.of(
        "#2563eb", "#dc2626", "#059669", "#d97706", "#7c3aed",
        "#0891b2", "#db2777", "#65a30d", "#4f46e5", "#c2410c");

    static final ChartAppearance DEFAULT = new ChartAppearance(DEFAULT_COLORS, true, true, true);

    ChartAppearance {
        Objects.requireNonNull(colors, "colors cannot be null");
        if (colors.isEmpty()) {
            throw new IllegalArgumentException("colors cannot be empty");
        }
        for (int i = 0; i < colors.size(); i++) {
            String color = Objects.requireNonNull(colors.get(i), "colors[" + i + "] cannot be null");
            if (!COLOR.matcher(color).matches()) {
                throw new IllegalArgumentException("invalid chart color: " + color);
            }
        }
        colors = List.copyOf(colors);
    }

    ChartAppearance withColors(String... colors) {
        Objects.requireNonNull(colors, "colors cannot be null");
        return new ChartAppearance(List.of(Arrays.copyOf(colors, colors.length)), legend, grid, points);
    }

    ChartAppearance withLegend(boolean value) {
        return new ChartAppearance(colors, value, grid, points);
    }

    ChartAppearance withGrid(boolean value) {
        return new ChartAppearance(colors, legend, value, points);
    }

    ChartAppearance withPoints(boolean value) {
        return new ChartAppearance(colors, legend, grid, value);
    }

    String color(int index) {
        return "var(--sp-chart-color-" + index + ", " + colors.get(Math.floorMod(index, colors.size())) + ")";
    }
}
