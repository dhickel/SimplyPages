package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.Template;
import io.mindspice.simplypages.core.SlotKey;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartAppearanceTest {
    @Test
    void appearanceValidatesCanonicalColorsAndCopiesInputs() {
        assertThrows(NullPointerException.class, () -> new ChartAppearance(null, true, true, true));
        assertThrows(IllegalArgumentException.class, () -> new ChartAppearance(List.of(), true, true, true));
        assertThrows(NullPointerException.class,
            () -> new ChartAppearance(Arrays.asList((String) null), true, true, true));
        for (String invalid : List.of("red", "#12", "#12345", "#1234567", "#123456789",
            "#12; color: red", "#123456 url(x)", "#123456\n")) {
            assertThrows(IllegalArgumentException.class,
                () -> new ChartAppearance(List.of(invalid), true, true, true));
        }
        for (String valid : List.of("#abc", "#aBcD", "#123456", "#AbCdEf01")) {
            assertEquals(valid, new ChartAppearance(List.of(valid), true, true, true).colors().getFirst());
        }

        List<String> source = new ArrayList<>(List.of("#abc"));
        ChartAppearance appearance = new ChartAppearance(source, true, true, true);
        source.set(0, "#def");
        assertEquals(List.of("#abc"), appearance.colors());
        assertThrows(UnsupportedOperationException.class, () -> appearance.colors().add("#def"));

        assertThrows(NullPointerException.class, () -> appearance.withColors((String[]) null));
        assertThrows(IllegalArgumentException.class, () -> appearance.withColors());

        String[] callerColors = {"#abc", "#def"};
        ChartAppearance customized = appearance.withColors(callerColors);
        callerColors[0] = "#123456";
        assertEquals(List.of("#abc", "#def"), customized.colors());
        assertThrows(UnsupportedOperationException.class, () -> customized.colors().set(0, "#123456"));
    }

    @Test
    void defaultsAndCyclicCssReferencesUseTheFullInputIndex() {
        assertEquals(List.of(
            "#2563eb", "#dc2626", "#059669", "#d97706", "#7c3aed",
            "#0891b2", "#db2777", "#65a30d", "#4f46e5", "#c2410c"), ChartAppearance.DEFAULT.colors());
        assertTrue(ChartAppearance.DEFAULT.legend());
        assertTrue(ChartAppearance.DEFAULT.grid());
        assertTrue(ChartAppearance.DEFAULT.points());

        ChartAppearance appearance = new ChartAppearance(List.of("#abc", "#DEF"), true, true, true);
        assertEquals("var(--sp-chart-color-0, #abc)", appearance.color(0));
        assertEquals("var(--sp-chart-color-1, #DEF)", appearance.color(1));
        assertEquals("var(--sp-chart-color-2, #abc)", appearance.color(2));
        assertEquals("var(--sp-chart-color--1, #DEF)", appearance.color(-1));
    }

    @Test
    void appearanceChangesAreImmutableAndPreservedInReverseChains() {
        CategoricalData categorical = new CategoricalData(List.of("A"), List.of(
            new ChartSeries("S", List.of(1.0))));
        ChartOptions options = ChartOptions.create("Chart");

        BarChart bar = BarChart.create(options, categorical);
        BarChart changedBar = bar.withStacked(true).withGrid(false).withLegend(false).withColors("#abc");
        assertNotSame(bar, changedBar);
        assertEquals(ChartAppearance.DEFAULT, privateAppearance(bar));
        assertEquals(List.of("#abc"), privateAppearance(changedBar).colors());
        assertFalse(privateAppearance(changedBar).legend());
        assertFalse(privateAppearance(changedBar).grid());
        assertTrue(privateBoolean(changedBar, "stacked"));

        LineChart line = LineChart.create(options, categorical)
            .withPoints(false).withGrid(false).withLegend(false).withColors("#abc");
        assertFalse(privateAppearance(line).points());
        assertFalse(privateAppearance(line).grid());
        assertFalse(privateAppearance(line).legend());

        PieChart pie = PieChart.create(options, List.of(new PieSlice("A", 1)))
            .withHoleRatio(0.5).withLegend(false).withColors("#abc");
        assertEquals(0.5, privateDouble(pie, "holeRatio"));
        assertFalse(privateAppearance(pie).legend());
        assertEquals(List.of("#abc"), privateAppearance(pie).colors());

        ScatterChart scatter = ScatterChart.create(options, List.of())
            .withGrid(false).withLegend(false).withColors("#abc");
        assertFalse(privateAppearance(scatter).grid());
        assertFalse(privateAppearance(scatter).legend());
    }

    @Test
    void directSlotAndCompiledChartsKeepFreshContextData() {
        ChartOptions options = ChartOptions.create("Live");
        CategoricalData first = new CategoricalData(List.of("first"),
            List.of(new ChartSeries("series", List.of(1.0))));
        CategoricalData second = new CategoricalData(List.of("second"),
            List.of(new ChartSeries("series", List.of(2.0))));
        SlotKey<CategoricalData> key = SlotKey.of("appearance-live", first);

        BarChart direct = BarChart.create(options, first).withColors("#abc");
        assertTrue(direct.render(RenderContext.empty()).contains("first"));

        BarChart slot = BarChart.fromSlot(options, key).withColors("#abc");
        Template compiled = slot.compile();
        assertTrue(slot.render(RenderContext.of(key, first)).contains("first"));
        assertTrue(slot.render(RenderContext.of(key, second)).contains("second"));
        assertEquals(slot.render(RenderContext.of(key, first)),
            compiled.render(RenderContext.of(key, first)));
        assertTrue(compiled.render(RenderContext.of(key, second)).contains("second"));
    }

    @Test
    void chartOptionsRemainsTheSixComponentRecordWithTheOldCanonicalConstructor() throws Exception {
        RecordComponent[] components = ChartOptions.class.getRecordComponents();
        assertEquals(6, components.length);
        assertArrayEquals(new String[]{"title", "description", "width", "height", "xAxisLabel", "yAxisLabel"},
            Arrays.stream(components).map(RecordComponent::getName).toArray(String[]::new));

        Constructor<ChartOptions> constructor = ChartOptions.class.getConstructor(
            String.class, String.class, int.class, int.class, String.class, String.class);
        ChartOptions options = constructor.newInstance("title", "description", 320, 240, "x", "y");
        assertEquals("title", options.title());
        assertEquals("description", options.description());
        assertEquals(320, options.width());
        assertEquals(240, options.height());
        assertEquals("x", options.xAxisLabel());
        assertEquals("y", options.yAxisLabel());
    }

    @Test
    void appearanceIsNotAnAccidentalPublicTypeAndUnsupportedMethodsAreAbsent() throws Exception {
        assertFalse(Modifier.isPublic(ChartAppearance.class.getModifiers()));
        assertThrows(NoSuchMethodException.class, () -> PieChart.class.getMethod("withGrid", boolean.class));
        assertThrows(NoSuchMethodException.class, () -> PieChart.class.getMethod("withPoints", boolean.class));
        assertThrows(NoSuchMethodException.class, () -> ScatterChart.class.getMethod("withPoints", boolean.class));
        assertThrows(NoSuchMethodException.class, () -> LineChart.class.getMethod("withStacked", boolean.class));
    }

    private static ChartAppearance privateAppearance(Object chart) {
        try {
            var field = chart.getClass().getDeclaredField("appearance");
            field.setAccessible(true);
            return (ChartAppearance) field.get(chart);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static boolean privateBoolean(Object chart, String name) {
        try {
            var field = chart.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.getBoolean(chart);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static double privateDouble(Object chart, String name) {
        try {
            var field = chart.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.getDouble(chart);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
