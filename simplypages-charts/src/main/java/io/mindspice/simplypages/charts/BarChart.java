package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;

import java.util.Objects;

/**
 * Immutable grouped or stacked categorical bar chart rendered as responsive SVG and a
 * native disclosure table. Fluent controls return new charts with palette, legend,
 * grid or stacking changes. Compiled templates retain this live delegate.
 */
public final class BarChart implements Component {
    private final ChartOptions options;
    private final CategoricalData data;
    private final SlotKey<CategoricalData> slot;
    private final ChartAppearance appearance;
    private final boolean stacked;

    private BarChart(ChartOptions options, CategoricalData data, SlotKey<CategoricalData> slot,
                     ChartAppearance appearance, boolean stacked) {
        this.options = Objects.requireNonNull(options, "options cannot be null");
        this.data = data;
        this.slot = slot;
        this.appearance = Objects.requireNonNull(appearance, "appearance cannot be null");
        this.stacked = stacked;
    }

    /** Creates a chart from immutable direct data.
     * @param options non-null presentation options
     * @param data non-null categorical data
     * @return a bar chart
     */
    public static BarChart create(ChartOptions options, CategoricalData data) {
        return new BarChart(options, Objects.requireNonNull(data, "data cannot be null"), null,
            ChartAppearance.DEFAULT, false);
    }

    /** Creates a chart resolved from a categorical data slot at render time.
     * @param options non-null presentation options
     * @param slot non-null data key
     * @return a slot-driven bar chart
     */
    public static BarChart fromSlot(ChartOptions options, SlotKey<CategoricalData> slot) {
        return new BarChart(options, null, Objects.requireNonNull(slot, "slot cannot be null"),
            ChartAppearance.DEFAULT, false);
    }

    /** Returns a chart with a defensively copied palette, cycling by series ordinal.
     * Marks and legend entries share colors, with inherited CSS variable overrides.
     * @param colors non-null, nonempty palette of non-null #RGB, #RGBA, #RRGGBB or #RRGGBBAA colors
     * @return a new chart
     */
    public BarChart withColors(String... colors) {
        return new BarChart(options, data, slot, appearance.withColors(colors), stacked);
    }

    /** Returns a chart with the legend shown or hidden; table data remains.
     * @param value whether to show the legend
     * @return a new chart
     */
    public BarChart withLegend(boolean value) {
        return new BarChart(options, data, slot, appearance.withLegend(value), stacked);
    }

    /** Returns a chart with the grid shown or hidden; axes and baseline remain.
     * @param value whether to show the grid
     * @return a new chart
     */
    public BarChart withGrid(boolean value) {
        return new BarChart(options, data, slot, appearance.withGrid(value), stacked);
    }

    /** Returns a chart with vertical stacked or grouped bars. Positive and negative
     * values stack independently; the table retains the original data.
     * @param value true for stacked bars, false for grouped bars
     * @return a new chart
     */
    public BarChart withStacked(boolean value) {
        return new BarChart(options, data, slot, appearance, value);
    }

    /**
     * Renders using the supplied context. Slot lookup follows {@link RenderContext#get},
     * including key defaults; absent data renders an empty chart. Use a separate
     * context per request.
     * @param context non-null render context
     * @return rendered chart markup
     */
    @Override
    public String render(RenderContext context) {
        Objects.requireNonNull(context, "context cannot be null");
        CategoricalData resolved = slot == null ? data : context.get(slot).orElse(ChartRendering.EMPTY_CATEGORICAL);
        return ChartRendering.renderBar(options, resolved, appearance, stacked);
    }
}
