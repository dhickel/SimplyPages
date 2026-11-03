package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;
import io.mindspice.simplypages.core.Template;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ChartEnhancementsTest {
    private static final ChartOptions OPTIONS = ChartOptions.create("Enhancements");
    private static final double TOP = 52, BOTTOM = 336, LEFT = 104, RIGHT = 698;
    private static final double EPSILON = 1e-9;

    @Test
    void everyChartMapsMarksAndLegendToActualCyclicInputOrdinals() {
        List<ChartSeries> series = new ArrayList<>();
        List<ScatterSeries> scatter = new ArrayList<>();
        List<PieSlice> slices = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            series.add(new ChartSeries("S" + i, List.of(i + 1.0, i + 2.0)));
            scatter.add(new ScatterSeries("S" + i, List.of(new DataPoint(i, i))));
            slices.add(new PieSlice("S" + i, i == 0 || i == 4 ? 0 : i));
        }
        CategoricalData data = new CategoricalData(List.of("A", "B"), series);
        List<Component> charts = List.of(BarChart.create(OPTIONS, data).withColors("#abc", "#12345678"),
            LineChart.create(OPTIONS, data).withColors("#abc", "#12345678"),
            ScatterChart.create(OPTIONS, scatter).withColors("#abc", "#12345678"),
            PieChart.create(OPTIONS, slices).withColors("#abc", "#12345678"));
        for (Component chart : charts) {
            Document doc = parse(chart);
            assertEquals(12, doc.select(".sp-chart-legend [data-series-index]").size());
            for (Element mark : doc.select("svg [data-series-index]")) {
                int index = Integer.parseInt(mark.attr("data-series-index"));
                String expected = "var(--sp-chart-color-" + index + ", "
                    + (index % 2 == 0 ? "#abc" : "#12345678") + ")";
                assertEquals(expected, mark.hasClass("sp-chart-line") ? mark.attr("stroke") : mark.attr("fill"));
                Element swatch = doc.selectFirst(".sp-chart-legend [data-series-index='" + index + "']");
                assertNotNull(swatch);
                assertTrue(swatch.attr("style").contains("background-color: " + expected));
            }
            assertFalse(doc.select("svg [data-series-index]").isEmpty());
            assertFiniteGeometry(doc);
        }
        Document pie = parse(charts.getLast());
        assertEquals(List.of("1", "2", "3", "5", "6", "7", "8", "9", "10", "11"),
            pie.select(".sp-chart-slice").eachAttr("data-series-index"));
        assertEquals(12, pie.select("tbody tr").size());
    }

    @Test
    void defaultPaletteStillCyclesAfterTenSeriesAndExplicitDefaultsAreIdentical() {
        List<ChartSeries> series = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            series.add(new ChartSeries("S" + i, List.of(1.0)));
        }
        CategoricalData data = new CategoricalData(List.of("A"), series);
        BarChart chart = BarChart.create(OPTIONS, data);
        assertEquals(chart.render(), chart.withLegend(true).withGrid(true).withStacked(false).render());
        Document doc = parse(chart);
        assertEquals("var(--sp-chart-color-0, #2563eb)", doc.select("svg .sp-chart-bar").get(0).attr("fill"));
        assertEquals("var(--sp-chart-color-10, #2563eb)", doc.select("svg .sp-chart-bar").get(10).attr("fill"));
        assertEquals("var(--sp-chart-color-11, #dc2626)", doc.select("svg .sp-chart-bar").get(11).attr("fill"));
    }

    @Test
    void visibilityCombinationsKeepAllTablesAxesTicksAndBarBaseline() {
        CategoricalData data = data(List.of(2.0, -1.0), List.of(3.0, -4.0));
        List<ScatterSeries> scatter = List.of(new ScatterSeries("S", List.of(new DataPoint(-1, -2), new DataPoint(3, 4))));
        for (boolean legend : List.of(false, true)) {
            for (boolean grid : List.of(false, true)) {
                for (boolean points : List.of(false, true)) {
                    List<Component> charts = List.of(
                        BarChart.create(OPTIONS, data).withLegend(legend).withGrid(grid).withStacked(true),
                        LineChart.create(OPTIONS, data).withLegend(legend).withGrid(grid).withPoints(points),
                        ScatterChart.create(OPTIONS, scatter).withLegend(legend).withGrid(grid),
                        PieChart.create(OPTIONS, List.of(new PieSlice("a", 1), new PieSlice("b", 2))).withLegend(legend));
                    for (Component chart : charts) {
                        Document doc = parse(chart);
                        assertEquals(legend ? 1 : 0, doc.select(".sp-chart-legend").size());
                        assertEquals(2, doc.select("tbody tr").size());
                        assertEquals(1, doc.select("svg > title").size());
                        assertEquals(1, doc.select("svg > desc").size());
                        if (!(chart instanceof PieChart)) {
                            assertEquals(2, doc.select(".sp-chart-axis").size());
                            assertEquals(grid, !doc.select(".sp-chart-grid").isEmpty());
                            assertFalse(doc.select("svg text").isEmpty());
                        }
                        if (chart instanceof BarChart) {
                            assertEquals(1, doc.select(".sp-chart-baseline").size());
                            assertEquals(4, doc.select("svg .sp-chart-bar").size());
                        }
                        if (chart instanceof LineChart) {
                            assertEquals(points ? 4 : 0, doc.select(".sp-chart-point").size());
                            assertEquals(2, doc.select("svg .sp-chart-line").size());
                        }
                    }
                }
            }
        }
        Document visible = parse(ScatterChart.create(OPTIONS, scatter));
        Document hidden = parse(ScatterChart.create(OPTIONS, scatter).withGrid(false));
        assertEquals(10, visible.select(".sp-chart-grid").size());
        assertEquals(visible.select("svg text").outerHtml(), hidden.select("svg text").outerHtml());
    }

    @Test
    void visibilityAndPaletteChangesLeaveTablesAndCartesianAxesByteIdentical() {
        CategoricalData data = data(List.of(Double.MAX_VALUE, -Double.MIN_VALUE), List.of(-0.0, Math.nextUp(1.0)));
        BarChart bar = BarChart.create(OPTIONS, data);
        LineChart line = LineChart.create(OPTIONS, data);
        ScatterChart scatter = ScatterChart.create(OPTIONS, List.of(new ScatterSeries("S",
            List.of(new DataPoint(Double.MAX_VALUE, -Double.MIN_VALUE), new DataPoint(-0.0, Math.nextUp(1.0))))));
        PieChart pie = PieChart.create(OPTIONS, List.of(new PieSlice("zero", 0), new PieSlice("full", Double.MAX_VALUE)));
        List<Component> originals = List.of(bar, line, scatter, pie);
        List<Component> changed = List.of(bar.withLegend(false).withGrid(false).withColors("#abc"),
            line.withLegend(false).withGrid(false).withPoints(false).withColors("#abc"),
            scatter.withLegend(false).withGrid(false).withColors("#abc"), pie.withLegend(false).withColors("#abc"));
        for (int i = 0; i < originals.size(); i++) {
            Document before = parse(originals.get(i)), after = parse(changed.get(i));
            assertEquals(before.select("details").outerHtml(), after.select("details").outerHtml());
            assertEquals(before.select("svg text, svg .sp-chart-axis, svg .sp-chart-baseline").outerHtml(),
                after.select("svg text, svg .sp-chart-axis, svg .sp-chart-baseline").outerHtml());
        }
    }

    @Test
    void hidingLinePointsRetainsSingletonButReducesDenseNodesWithoutLosingData() {
        CategoricalData singleton = data(List.of(0.0), List.of(5.0));
        Document single = parse(LineChart.create(OPTIONS, singleton).withPoints(false));
        assertEquals(2, single.select(".sp-chart-point").size());
        assertEquals(2, single.select("svg .sp-chart-line").size());
        List<Double> values = new ArrayList<>();
        for (int i = 0; i < 512; i++) {
            values.add(i + 0.25);
        }
        LineChart line = LineChart.create(OPTIONS, data(values));
        Document full = parse(line), compact = parse(line.withPoints(false));
        assertEquals(512, full.select(".sp-chart-point").size());
        assertEquals(0, compact.select(".sp-chart-point").size());
        assertEquals(full.select("table").outerHtml(), compact.select("table").outerHtml());
        assertEquals(full.select("svg .sp-chart-line").outerHtml(), compact.select("svg .sp-chart-line").outerHtml());
        assertEquals(512, compact.select("tbody tr").size());
        assertEquals(1024, full.select("svg *").size() - compact.select("svg *").size());
    }

    @Test
    void signedStacksUseIndependentAccumulatorsAcrossCategoriesAndThreePlusSeries() {
        CategoricalData data = data(List.of(2.0, -4.0, 0.0), List.of(3.0, 2.0, -2.0),
            List.of(-1.0, -3.0, 6.0), List.of(-2.0, 1.0, -1.0));
        assertStackGeometry(data);
        Document doc = parse(BarChart.create(OPTIONS, data).withStacked(true));
        assertEquals(TOP, number(doc.select("svg .sp-chart-bar").get(10), "y"), EPSILON);
        Element lowest = doc.select("svg .sp-chart-bar").get(6);
        assertEquals(BOTTOM, number(lowest, "y") + number(lowest, "height"), EPSILON);
        assertNotEquals(parse(BarChart.create(OPTIONS, data)).select("svg .sp-chart-bar").outerHtml(),
            doc.select("svg .sp-chart-bar").outerHtml());
    }

    @Test
    void overflowingPositiveAndNegativeStackDomainsRemainTruthfulAndFinite() {
        double max = Double.MAX_VALUE;
        CategoricalData data = data(List.of(max, -max), List.of(max, -max), List.of(max, -max));
        assertStackGeometry(data);
        Document doc = parse(BarChart.create(OPTIONS, data).withStacked(true));
        List<Element> ticks = doc.select("svg text").stream().filter(e -> e.attr("text-anchor").equals("end")
            && number(e, "x") == LEFT - 8).toList();
        assertEquals(5, ticks.size());
        assertTrue(new BigDecimal(ticks.getFirst().ownText()).compareTo(new BigDecimal(-max)) < 0);
        assertTrue(new BigDecimal(ticks.getLast().ownText()).compareTo(new BigDecimal(max)) > 0);
        assertEquals("0", ticks.get(2).ownText());
        assertEquals((TOP + BOTTOM) / 2, number(doc.selectFirst(".sp-chart-baseline"), "y1"), EPSILON);
    }

    @Test
    void positiveOnlyAndNegativeOnlyOverflowStacksUseFullRangeWithoutClipping() {
        for (double sign : new double[]{1, -1}) {
            CategoricalData data = data(List.of(sign * Double.MAX_VALUE), List.of(sign * Double.MAX_VALUE));
            assertStackGeometry(data);
            Document doc = parse(BarChart.create(OPTIONS, data).withStacked(true));
            for (Element bar : doc.select("svg .sp-chart-bar")) {
                assertEquals((BOTTOM - TOP) / 2, number(bar, "height"), EPSILON);
            }
            assertEquals(sign > 0 ? BOTTOM : TOP, number(doc.selectFirst(".sp-chart-baseline"), "y1"), EPSILON);
        }
    }

    @Test
    void stacksPreserveSubnormalAndAdjacentDoubleArithmeticAndExactInputText() {
        double tiny = Double.MIN_VALUE;
        for (CategoricalData data : List.of(
            data(List.of(tiny, -tiny), List.of(2 * tiny, -2 * tiny), List.of(3 * tiny, -3 * tiny)),
            data(List.of(1.0, Math.nextUp(1.0)), List.of(Math.nextUp(1.0), 1.0), List.of(-1.0, -Math.nextUp(1.0))),
            data(List.of(Double.MAX_VALUE, tiny), List.of(tiny, Double.MAX_VALUE), List.of(-tiny, -Double.MAX_VALUE)))) {
            assertStackGeometry(data);
        }
        Document tinyDoc = parse(BarChart.create(OPTIONS, data(List.of(tiny), List.of(tiny))).withStacked(true));
        var labels = tinyDoc.select("svg text").subList(0, 5);
        assertEquals(5, labels.size());
        for (int i = 1; i < labels.size(); i++) {
            assertTrue(new BigDecimal(labels.get(i).ownText()).signum() > 0);
        }
    }

    @Test
    void zeroSingletonAndEmptyStacksKeepDataAndExplicitEmptyState() {
        for (CategoricalData data : List.of(data(List.of(0.0), List.of(-0.0)), data(List.of(5.0)),
            data(List.of(-5.0)), new CategoricalData(List.of(), List.of()),
            new CategoricalData(List.of("retained"), List.of()),
            new CategoricalData(List.of(), List.of(new ChartSeries("retained", List.of()))))) {
            assertStackGeometry(data);
            Document doc = parse(BarChart.create(OPTIONS, data).withStacked(true));
            boolean empty = data.categories().isEmpty() || data.series().isEmpty();
            assertEquals(empty, doc.select("svg text").stream().anyMatch(t -> t.ownText().equals("No data")));
            assertEquals(data.categories().size(), doc.select("tbody tr").size());
        }
    }

    @Test
    void customizedSlotDefaultsMissingCompiledEntriesAndConcurrentReuseStayLive() throws Exception {
        CategoricalData initial = data(List.of(1.0, -2.0), List.of(3.0, -4.0));
        SlotKey<CategoricalData> cat = SlotKey.of("enhanced-cat", initial);
        SlotKey<List<PieSlice>> pie = SlotKey.of("enhanced-pie", List.of(new PieSlice("default", 1)));
        SlotKey<List<ScatterSeries>> scatter = SlotKey.of("enhanced-scatter",
            List.of(new ScatterSeries("default", List.of(new DataPoint(1, 2)))));
        List<Component> charts = List.of(BarChart.fromSlot(OPTIONS, cat).withStacked(true).withColors("#abc").withGrid(false),
            LineChart.fromSlot(OPTIONS, cat).withColors("#abc").withPoints(false).withLegend(false),
            PieChart.fromSlot(OPTIONS, pie).withColors("#abc").withHoleRatio(0.5).withLegend(false),
            ScatterChart.fromSlot(OPTIONS, scatter).withColors("#abc").withGrid(false).withLegend(false));
        List<Template> templates = charts.stream().map(Component::compile).toList();
        for (int i = 0; i < charts.size(); i++) {
            SlotKey<?> key = i < 2 ? cat : i == 2 ? pie : scatter;
            RenderContext context = RenderContext.empty().putCompiled(key, "ignored");
            assertEquals(charts.get(i).render(), templates.get(i).render(context));
        }
        List<Component> missing = List.of(BarChart.fromSlot(OPTIONS, SlotKey.of("missing")).withStacked(true),
            LineChart.fromSlot(OPTIONS, SlotKey.of("missing")).withPoints(false),
            PieChart.fromSlot(OPTIONS, SlotKey.of("missing")).withLegend(false),
            ScatterChart.fromSlot(OPTIONS, SlotKey.of("missing")).withGrid(false));
        for (Component chart : missing) {
            assertTrue(parse(chart).select("svg text").stream().anyMatch(t -> t.ownText().equals("No data")));
            assertEquals(chart.render(), chart.compile().render(RenderContext.empty()));
        }
        CyclicBarrier barrier = new CyclicBarrier(6);
        try (var executor = Executors.newFixedThreadPool(6)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int worker = 0; worker < 6; worker++) {
                int index = worker;
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    for (int iteration = 0; iteration < 4; iteration++) {
                        String name = "request-" + index + "-" + iteration;
                        CategoricalData requestData = new CategoricalData(List.of(name),
                            List.of(new ChartSeries("S", List.of(index + 1.0))));
                        for (int kind = 0; kind < charts.size(); kind++) {
                            RenderContext context = RenderContext.empty().put(cat, requestData)
                                .put(pie, List.of(new PieSlice(name, 1)))
                                .put(scatter, List.of(new ScatterSeries(name, List.of(new DataPoint(index, iteration)))));
                            String html = templates.get(kind).render(context);
                            assertEquals(charts.get(kind).render(context), html);
                            assertTrue(html.contains(name));
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        }
    }

    private static void assertStackGeometry(CategoricalData data) {
        Document doc = parse(BarChart.create(OPTIONS, data).withStacked(true));
        BigDecimal min = BigDecimal.ZERO, max = BigDecimal.ZERO;
        for (int category = 0; category < data.categories().size(); category++) {
            BigDecimal positive = BigDecimal.ZERO, negative = BigDecimal.ZERO;
            for (ChartSeries series : data.series()) {
                BigDecimal value = new BigDecimal(series.values().get(category));
                if (value.signum() < 0) negative = negative.add(value);
                else positive = positive.add(value);
            }
            min = min.min(negative);
            max = max.max(positive);
        }
        if (min.compareTo(max) == 0) max = BigDecimal.ONE;
        var bars = doc.select("svg .sp-chart-bar");
        int count = data.series().size();
        assertEquals(data.categories().size() * count, bars.size());
        double band = (RIGHT - LEFT) / Math.max(1, data.categories().size());
        for (int category = 0; category < data.categories().size(); category++) {
            BigDecimal positive = BigDecimal.ZERO, negative = BigDecimal.ZERO;
            for (int series = 0; series < count; series++) {
                double original = data.series().get(series).values().get(category);
                BigDecimal value = new BigDecimal(original);
                BigDecimal start = original < 0 ? negative : positive;
                BigDecimal end = start.add(value);
                double a = expectedY(start, min, max), b = expectedY(end, min, max);
                Element bar = bars.get(category * count + series);
                assertEquals(Math.min(a, b), number(bar, "y"), EPSILON);
                assertEquals(Math.abs(a - b), number(bar, "height"), EPSILON);
                assertEquals(LEFT + category * band + band * 0.09, number(bar, "x"), EPSILON);
                assertEquals(band * 0.82, number(bar, "width"), EPSILON);
                assertEquals(Integer.toString(series), bar.attr("data-series-index"));
                assertTrue(bar.selectFirst("title").text().endsWith(": " + Double.toString(original)));
                assertEquals(Double.toString(original), doc.select("tbody tr").get(category).select("td").get(series).text());
                if (original < 0) negative = end;
                else positive = end;
            }
        }
        assertEquals(expectedY(BigDecimal.ZERO, min, max), number(doc.selectFirst(".sp-chart-baseline"), "y1"), EPSILON);
        assertFiniteGeometry(doc);
    }

    private static double expectedY(BigDecimal value, BigDecimal min, BigDecimal max) {
        return BOTTOM - value.subtract(min).divide(max.subtract(min), MathContext.DECIMAL128).doubleValue() * (BOTTOM - TOP);
    }

    @SafeVarargs
    private static CategoricalData data(List<Double>... seriesValues) {
        List<String> categories = new ArrayList<>();
        for (int i = 0; i < seriesValues[0].size(); i++) categories.add("C" + i);
        List<ChartSeries> series = new ArrayList<>();
        for (int i = 0; i < seriesValues.length; i++) series.add(new ChartSeries("S" + i, seriesValues[i]));
        return new CategoricalData(categories, series);
    }

    private static Document parse(Component chart) {
        return Jsoup.parse(chart.render());
    }

    private static double number(Element element, String attribute) {
        assertNotNull(element);
        return Double.parseDouble(element.attr(attribute));
    }

    private static void assertFiniteGeometry(Document doc) {
        for (Element element : doc.select("svg *")) {
            for (String attribute : List.of("x", "y", "x1", "y1", "x2", "y2", "cx", "cy", "r", "width", "height", "textLength")) {
                if (element.hasAttr(attribute)) assertTrue(Double.isFinite(number(element, attribute)), element::outerHtml);
            }
            if (element.hasAttr("d")) {
                for (String token : element.attr("d").split("\\s+")) {
                    if (!List.of("M", "L", "A", "Z").contains(token)) assertTrue(Double.isFinite(Double.parseDouble(token)));
                }
            }
        }
    }
}
