package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;

import java.util.Objects;

/**
 * Immutable categorical line chart rendered as responsive SVG and a native
 * disclosure table. Fluent controls return new charts with palette, legend,
 * grid or point-marker changes. Compiled templates retain this live delegate.
 */
public final class LineChart implements Component {
    private final ChartOptions options;
    private final CategoricalData data;
    private final SlotKey<CategoricalData> slot;
    private final ChartAppearance appearance;

    private LineChart(ChartOptions options, CategoricalData data, SlotKey<CategoricalData> slot,
                      ChartAppearance appearance) {
        this.options = Objects.requireNonNull(options, "options cannot be null");
        this.data = data;
        this.slot = slot;
        this.appearance = Objects.requireNonNull(appearance, "appearance cannot be null");
    }

    /** Creates a chart from immutable direct data.
     * @param options non-null presentation options
     * @param data non-null categorical data
     * @return a line chart
     */
    public static LineChart create(ChartOptions options, CategoricalData data) {
        return new LineChart(options, Objects.requireNonNull(data, "data cannot be null"), null,
            ChartAppearance.DEFAULT);
    }

    /** Creates a chart resolved from a categorical data slot at render time.
     * @param options non-null presentation options
     * @param slot non-null data key
     * @return a slot-driven line chart
     */
    public static LineChart fromSlot(ChartOptions options, SlotKey<CategoricalData> slot) {
        return new LineChart(options, null, Objects.requireNonNull(slot, "slot cannot be null"),
            ChartAppearance.DEFAULT);
    }

    /** Returns a chart with a defensively copied palette, cycling by series ordinal.
     * Marks and legend entries share colors, with inherited CSS variable overrides.
     * @param colors non-null, nonempty palette of non-null #RGB, #RGBA, #RRGGBB or #RRGGBBAA colors
     * @return a new chart
     */
    public LineChart withColors(String... colors) {
        return new LineChart(options, data, slot, appearance.withColors(colors));
    }

    /** Returns a chart with the legend shown or hidden; table data remains.
     * @param value whether to show the legend
     * @return a new chart
     */
    public LineChart withLegend(boolean value) {
        return new LineChart(options, data, slot, appearance.withLegend(value));
    }

    /** Returns a chart with the grid shown or hidden; axes and baseline remain.
     * @param value whether to show the grid
     * @return a new chart
     */
    public LineChart withGrid(boolean value) {
        return new LineChart(options, data, slot, appearance.withGrid(value));
    }

    /** Returns a chart with point markers shown or hidden. A singleton retains
     * its marker even when disabled; paths and table data remain.
     * @param value whether to show point markers
     * @return a new chart
     */
    public LineChart withPoints(boolean value) {
        return new LineChart(options, data, slot, appearance.withPoints(value));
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
        return ChartRendering.renderLine(options, resolved, appearance);
    }
}
