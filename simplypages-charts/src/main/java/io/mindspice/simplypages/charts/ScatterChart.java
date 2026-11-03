package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;

import java.util.List;
import java.util.Objects;

/**
 * Immutable scatter chart rendered as responsive SVG and a native disclosure
 * table. Fluent palette, legend and grid controls return new charts.
 * Compiled templates retain this live delegate.
 */
public final class ScatterChart implements Component {
    private final ChartOptions options;
    private final List<ScatterSeries> series;
    private final SlotKey<List<ScatterSeries>> slot;
    private final ChartAppearance appearance;

    private ScatterChart(ChartOptions options, List<ScatterSeries> series, SlotKey<List<ScatterSeries>> slot,
                         ChartAppearance appearance) {
        this.options = Objects.requireNonNull(options, "options cannot be null");
        this.series = series;
        this.slot = slot;
        this.appearance = Objects.requireNonNull(appearance, "appearance cannot be null");
    }

    /** Creates a chart, copying the direct series list.
     * @param options non-null presentation options
     * @param series non-null list of non-null series
     * @return a scatter chart
     */
    public static ScatterChart create(ChartOptions options, List<ScatterSeries> series) {
        return new ScatterChart(options, copySeries(series), null, ChartAppearance.DEFAULT);
    }

    /** Creates a chart resolved from a series-list slot at render time.
     * @param options non-null presentation options
     * @param slot non-null data key
     * @return a slot-driven scatter chart
     */
    public static ScatterChart fromSlot(ChartOptions options, SlotKey<List<ScatterSeries>> slot) {
        return new ScatterChart(options, null, Objects.requireNonNull(slot, "slot cannot be null"),
            ChartAppearance.DEFAULT);
    }

    /** Returns a chart with a defensively copied palette, cycling by series ordinal.
     * Marks and legend entries share colors, with inherited CSS variable overrides.
     * @param colors non-null, nonempty palette of non-null #RGB, #RGBA, #RRGGBB or #RRGGBBAA colors
     * @return a new chart
     */
    public ScatterChart withColors(String... colors) {
        return new ScatterChart(options, series, slot, appearance.withColors(colors));
    }

    /** Returns a chart with the legend shown or hidden; table data remains.
     * @param value whether to show the legend
     * @return a new chart
     */
    public ScatterChart withLegend(boolean value) {
        return new ScatterChart(options, series, slot, appearance.withLegend(value));
    }

    /** Returns a chart with the grid shown or hidden; axes and baseline remain.
     * @param value whether to show the grid
     * @return a new chart
     */
    public ScatterChart withGrid(boolean value) {
        return new ScatterChart(options, series, slot, appearance.withGrid(value));
    }

    /**
     * Renders using the supplied context. Slot lookup follows {@link RenderContext#get},
     * including defaults; absent data renders an empty chart. Slot lists remain
     * caller-owned and must not be mutated during rendering. Use a separate
     * context per request.
     * @param context non-null render context
     * @return rendered chart markup
     */
    @Override
    public String render(RenderContext context) {
        Objects.requireNonNull(context, "context cannot be null");
        List<ScatterSeries> resolved = slot == null ? series : context.get(slot).orElse(List.of());
        return ChartRendering.renderScatter(options, resolved, appearance);
    }

    private static List<ScatterSeries> copySeries(List<ScatterSeries> values) {
        Objects.requireNonNull(values, "series cannot be null");
        for (int i = 0; i < values.size(); i++) {
            Objects.requireNonNull(values.get(i), "series[" + i + "] cannot be null");
        }
        return List.copyOf(values);
    }
}
