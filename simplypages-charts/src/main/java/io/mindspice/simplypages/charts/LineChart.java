package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;

import java.util.Objects;

/**
 * Immutable categorical line chart rendered as responsive SVG and a native
 * disclosure table. Compiled templates retain this live delegate.
 */
public final class LineChart implements Component {
    private final ChartOptions options;
    private final CategoricalData data;
    private final SlotKey<CategoricalData> slot;

    private LineChart(ChartOptions options, CategoricalData data, SlotKey<CategoricalData> slot) {
        this.options = Objects.requireNonNull(options, "options cannot be null");
        this.data = data;
        this.slot = slot;
    }

    /** Creates a chart from immutable direct data.
     * @param options non-null presentation options
     * @param data non-null categorical data
     * @return a line chart
     */
    public static LineChart create(ChartOptions options, CategoricalData data) {
        return new LineChart(options, Objects.requireNonNull(data, "data cannot be null"), null);
    }

    /** Creates a chart resolved from a categorical data slot at render time.
     * @param options non-null presentation options
     * @param slot non-null data key
     * @return a slot-driven line chart
     */
    public static LineChart fromSlot(ChartOptions options, SlotKey<CategoricalData> slot) {
        return new LineChart(options, null, Objects.requireNonNull(slot, "slot cannot be null"));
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
        return ChartRendering.renderLine(options, resolved);
    }
}
