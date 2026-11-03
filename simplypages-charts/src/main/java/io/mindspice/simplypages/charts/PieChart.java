package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;

import java.util.List;
import java.util.Objects;

/**
 * Immutable pie or donut chart rendered as responsive SVG and a native
 * disclosure table. Fluent palette and legend controls return new charts.
 * Compiled templates retain this live delegate.
 */
public final class PieChart implements Component {
    private final ChartOptions options;
    private final List<PieSlice> slices;
    private final SlotKey<List<PieSlice>> slot;
    private final double holeRatio;
    private final ChartAppearance appearance;

    private PieChart(ChartOptions options, List<PieSlice> slices, SlotKey<List<PieSlice>> slot,
                     double holeRatio, ChartAppearance appearance) {
        this.options = Objects.requireNonNull(options, "options cannot be null");
        this.slices = slices;
        this.slot = slot;
        this.holeRatio = holeRatio;
        this.appearance = Objects.requireNonNull(appearance, "appearance cannot be null");
    }

    /** Creates a pie chart, copying the direct slice list.
     * @param options non-null presentation options
     * @param slices non-null list of non-null slices
     * @return a pie chart with no hole
     */
    public static PieChart create(ChartOptions options, List<PieSlice> slices) {
        return new PieChart(options, copySlices(slices), null, 0, ChartAppearance.DEFAULT);
    }

    /** Creates a pie chart resolved from a slice-list slot at render time.
     * @param options non-null presentation options
     * @param slot non-null data key
     * @return a slot-driven pie chart with no hole
     */
    public static PieChart fromSlot(ChartOptions options, SlotKey<List<PieSlice>> slot) {
        return new PieChart(options, null, Objects.requireNonNull(slot, "slot cannot be null"), 0,
            ChartAppearance.DEFAULT);
    }

    /** Returns a chart with a defensively copied palette, cycling by slice ordinal.
     * Marks and legend entries share colors, with inherited CSS variable overrides.
     * @param colors non-null, nonempty palette of non-null #RGB, #RGBA, #RRGGBB or #RRGGBBAA colors
     * @return a new chart
     */
    public PieChart withColors(String... colors) {
        return new PieChart(options, slices, slot, holeRatio, appearance.withColors(colors));
    }

    /** Returns a chart with the legend shown or hidden; table data remains.
     * @param value whether to show the legend
     * @return a new chart
     */
    public PieChart withLegend(boolean value) {
        return new PieChart(options, slices, slot, holeRatio, appearance.withLegend(value));
    }

    /** Returns a new chart with the specified inner-to-outer radius ratio.
     * @param ratio finite ratio from zero inclusive to one exclusive
     * @return a pie or donut chart
     * @throws IllegalArgumentException if the ratio is outside the allowed range
     */
    public PieChart withHoleRatio(double ratio) {
        if (!Double.isFinite(ratio) || ratio < 0 || ratio >= 1) {
            throw new IllegalArgumentException("hole ratio must be finite and in [0, 1)");
        }
        return new PieChart(options, slices, slot, ratio, appearance);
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
        List<PieSlice> resolved = slot == null ? slices : context.get(slot).orElse(List.of());
        return ChartRendering.renderPie(options, resolved, holeRatio, appearance);
    }

    private static List<PieSlice> copySlices(List<PieSlice> values) {
        Objects.requireNonNull(values, "slices cannot be null");
        for (int i = 0; i < values.size(); i++) {
            Objects.requireNonNull(values.get(i), "slices[" + i + "] cannot be null");
        }
        return List.copyOf(values);
    }
}
