package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;
import io.mindspice.simplypages.core.Template;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ChartGeometryTest {
    private static final ChartOptions OPTIONS = ChartOptions.create("Geometry");
    private static final double LEFT = 104, RIGHT = 698, TOP = 52, BOTTOM = 336;
    private static final double CENTER_X = (LEFT + RIGHT) / 2, CENTER_Y = (TOP + BOTTOM) / 2;
    private static final double RADIUS = (BOTTOM - TOP) / 2 - 8;
    private static final double EPSILON = 1e-9;

    @Test
    void groupedBarsAndCategoryLabelsShareCentersAndSignedBaseline() {
        CategoricalData data = new CategoricalData(List.of("A", "B", "C"), List.of(
            new ChartSeries("first", List.of(10.0, -5.0, 0.0)),
            new ChartSeries("second", List.of(5.0, -10.0, 0.0))));
        Document doc = parse(BarChart.create(OPTIONS, data));
        var bars = doc.select("svg rect");
        assertEquals(6, bars.size());
        double band = (RIGHT - LEFT) / 3;
        for (int group = 0; group < 3; group++) {
            Element first = bars.get(group * 2), last = bars.get(group * 2 + 1);
            double center = (number(first, "x") + number(last, "x") + number(last, "width")) / 2;
            assertEquals(LEFT + (group + 0.5) * band, center, EPSILON);
            assertEquals(center, number(label(doc, data.categories().get(group)), "x"), EPSILON);
            assertEquals(number(first, "x") + number(first, "width"), number(last, "x"), EPSILON);
            assertEquals(bars.get(0).attr("fill"), first.attr("fill"));
            assertEquals(bars.get(1).attr("fill"), last.attr("fill"));
        }
        assertEquals(TOP, number(bars.get(0), "y"), EPSILON);
        assertEquals(CENTER_Y - TOP, number(bars.get(0), "height"), EPSILON);
        assertEquals(CENTER_Y, number(bars.get(2), "y"), EPSILON);
        assertEquals((BOTTOM - CENTER_Y) / 2, number(bars.get(2), "height"), EPSILON);
        assertEquals(BOTTOM - CENTER_Y, number(bars.get(3), "height"), EPSILON);
        assertEquals(CENTER_Y, number(bars.get(4), "y"), EPSILON);
        assertEquals(0, number(bars.get(4), "height"));
        Element baseline = doc.selectFirst("svg line[stroke-width=1.2]");
        assertEquals(CENTER_Y, number(baseline, "y1"), EPSILON);
        assertEquals(CENTER_Y, number(baseline, "y2"), EPSILON);
    }

    @Test
    void allPositiveNegativeZeroAndSingletonBarsUseTruthfulZeroBaselines() {
        for (double value : new double[]{Double.MAX_VALUE, -Double.MAX_VALUE, Double.MIN_VALUE, -Double.MIN_VALUE, 0}) {
            Document doc = parse(BarChart.create(OPTIONS, categorical(List.of(value))));
            Element bar = doc.selectFirst("svg rect");
            double baseline = number(doc.selectFirst("svg line[stroke-width=1.2]"), "y1");
            assertEquals(value < 0 ? TOP : BOTTOM, baseline, EPSILON);
            assertEquals(CENTER_X, number(bar, "x") + number(bar, "width") / 2, EPSILON);
            assertEquals(CENTER_X, number(label(doc, "category-0"), "x"), EPSILON);
            assertEquals(value == 0 ? 0 : BOTTOM - TOP, number(bar, "height"), EPSILON);
            assertEquals(value == 0 ? BOTTOM : TOP, number(bar, "y"), EPSILON);
        }
    }

    @Test
    void lineAndScatterNormalizeExactFiniteDomainsWithoutOverflowOrSubnormalDistortion() {
        List<List<Double>> domains = List.of(
            List.of(-Double.MAX_VALUE, 0.0, Double.MAX_VALUE),
            List.of(1.0, Math.nextUp(1.0), Math.nextUp(Math.nextUp(1.0))),
            List.of(Double.MIN_VALUE, 2 * Double.MIN_VALUE, 3 * Double.MIN_VALUE),
            List.of(-Double.MIN_VALUE, 0.0, Double.MIN_VALUE));
        for (List<Double> values : domains) {
            Document line = parse(LineChart.create(OPTIONS, categorical(values)));
            Document scatter = parse(ScatterChart.create(OPTIONS,
                List.of(new ScatterSeries("S", values.stream().map(v -> new DataPoint(v, v)).toList()))));
            for (Document doc : List.of(line, scatter)) {
                var marks = doc.select("svg circle");
                assertEquals(3, marks.size());
                for (int i = 0; i < marks.size(); i++) {
                    assertEquals(LEFT + i * (RIGHT - LEFT) / 2, number(marks.get(i), "cx"), EPSILON);
                    assertEquals(BOTTOM - i * (BOTTOM - TOP) / 2, number(marks.get(i), "cy"), EPSILON);
                }
                assertFiniteGeometry(doc);
                assertEquals(3, doc.select("tbody tr").size());
            }
            String path = line.selectFirst("svg path").attr("d");
            assertEquals("M " + LEFT + " " + BOTTOM + " L " + CENTER_X + " " + CENTER_Y
                + " L " + RIGHT + " " + TOP, path);
        }
    }

    @Test
    void singletonAxesHaveOneAccurateCenteredTickAndAdjacentTicksDoNotLie() {
        for (double value : new double[]{Double.MAX_VALUE, -Double.MAX_VALUE, Double.MIN_VALUE, 0}) {
            Document doc = parse(ScatterChart.create(OPTIONS,
                List.of(new ScatterSeries("S", List.of(new DataPoint(value, value))))));
            Element point = doc.selectFirst("svg circle");
            assertEquals(CENTER_X, number(point, "cx"), EPSILON);
            assertEquals(CENTER_Y, number(point, "cy"), EPSILON);
            assertEquals(2, doc.select("svg text").size());
            assertEquals(CENTER_Y + 4, number(doc.select("svg text").get(0), "y"), EPSILON);
            assertEquals(CENTER_X, number(doc.select("svg text").get(1), "x"), EPSILON);
            assertFiniteGeometry(doc);
        }
        List<Double> adjacent = List.of(1.0, Math.nextUp(1.0));
        Document doc = parse(ScatterChart.create(OPTIONS, List.of(new ScatterSeries("S",
            adjacent.stream().map(v -> new DataPoint(v, v)).toList()))));
        var labels = doc.select("svg text");
        assertEquals(4, labels.size());
        assertEquals(List.of("1.0", Double.toString(Math.nextUp(1.0))),
            labels.subList(0, 2).stream().map(Element::ownText).toList());
        assertEquals(List.of("1.0", Double.toString(Math.nextUp(1.0))),
            labels.subList(2, 4).stream().map(Element::ownText).toList());
        assertEquals(LEFT, number(labels.get(2), "x"), EPSILON);
        assertEquals(RIGHT, number(labels.get(3), "x"), EPSILON);
    }

    @Test
    void roundedSubnormalTicksUseActualPositionsAndNonoverlappingWidths() {
        Document doc = parse(ScatterChart.create(OPTIONS.withSize(320, 240),
            List.of(new ScatterSeries("S", List.of(new DataPoint(0, 0),
                new DataPoint(5 * Double.MIN_VALUE, 1))))));
        var ticks = doc.select("svg text").stream().filter(t -> number(t, "y") == 194).toList();
        assertEquals(3, ticks.size());
        double end = -1;
        for (Element tick : ticks) {
            double x = number(tick, "x");
            double value = Double.parseDouble(tick.ownText());
            assertEquals(104 + (value / Double.MIN_VALUE) / 5 * 194, x, EPSILON);
            double width = number(tick, "textLength");
            double start = switch (tick.attr("text-anchor")) {
                case "start" -> x;
                case "end" -> x - width;
                default -> x - width / 2;
            };
            assertTrue(start > end);
            end = start + width;
        }
    }

    @Test
    void tablesAndTooltipsRetainEveryDoubleAndNativeHeaderScope() {
        List<Double> values = List.of(1.0000001, 1.0000002, Double.MAX_VALUE,
            -Double.MAX_VALUE, Double.MIN_VALUE, Math.nextUp(Double.MIN_VALUE), -0.0);
        CategoricalData data = categorical(values);
        List<Component> charts = List.of(BarChart.create(OPTIONS, data), LineChart.create(OPTIONS, data),
            ScatterChart.create(OPTIONS, List.of(new ScatterSeries("S",
                values.stream().map(v -> new DataPoint(v, v)).toList()))));
        for (Component chart : charts) {
            Document doc = parse(chart);
            for (int i = 0; i < values.size(); i++) {
                String exact = Double.toString(values.get(i));
                Element row = doc.select("tbody tr").get(i);
                assertTrue(row.select("td").stream().allMatch(td -> td.text().equals(exact)));
                Element mark = doc.select("svg rect, svg circle").get(i);
                assertTrue(mark.selectFirst("title").text().contains(exact));
            }
            assertHeaderScopes(doc);
        }
        List<Double> nonnegative = values.stream().filter(v -> v >= 0).toList();
        Document pie = parse(PieChart.create(OPTIONS, nonnegative.stream()
            .map(v -> new PieSlice("slice " + Double.toString(v), v)).toList()));
        assertEquals(nonnegative.stream().map(String::valueOf).toList(), pie.select("tbody tr").stream()
            .map(row -> row.selectFirst("td").text()).toList());
        assertHeaderScopes(pie);
        Document precisePie = parse(PieChart.create(OPTIONS,
            List.of(new PieSlice("first", 1.0000001), new PieSlice("second", 1.0000002))));
        assertEquals(List.of("first: 1.0000001 (50.0%)", "second: 1.0000002 (50.0%)"),
            precisePie.select("svg path > title").eachText());
    }

    @Test
    void pieFullHalfQuarterAndDonutPathsHaveCorrectEndpointsArcsAndHoleRadii() {
        Document full = parse(PieChart.create(OPTIONS, List.of(new PieSlice("only", 1))));
        String fullPath = full.selectFirst("svg path").attr("d");
        var fullArcs = arcs(fullPath);
        assertEquals(2, fullArcs.size());
        assertPoint(fullArcs.get(0), CENTER_X, CENTER_Y + RADIUS);
        assertPoint(fullArcs.get(1), CENTER_X, CENTER_Y - RADIUS);
        assertTrue(fullPath.startsWith("M " + CENTER_X + " " + CENTER_Y + " L "));
        assertTrue(fullPath.endsWith(" Z"));

        Document halves = parse(PieChart.create(OPTIONS, List.of(
            new PieSlice("one", Double.MAX_VALUE), new PieSlice("two", Double.MAX_VALUE))));
        var paths = halves.select("svg path");
        assertEquals(2, paths.size());
        assertEquals(1, arcs(paths.get(0).attr("d")).size());
        assertPoint(arcs(paths.get(0).attr("d")).get(0), CENTER_X, CENTER_Y + RADIUS);
        assertPoint(arcs(paths.get(1).attr("d")).get(0), CENTER_X, CENTER_Y - RADIUS);
        assertEquals(List.of("50.0%", "50.0%"), halves.select("tbody tr").stream()
            .map(row -> row.select("td").get(1).text()).toList());

        Document quarters = parse(PieChart.create(OPTIONS,
            List.of(new PieSlice("quarter", 1), new PieSlice("rest", 3))));
        Arc quarter = arcs(quarters.select("svg path").get(0).attr("d")).get(0);
        Arc rest = arcs(quarters.select("svg path").get(1).attr("d")).get(0);
        assertPoint(quarter, CENTER_X + RADIUS, CENTER_Y);
        assertEquals(0, quarter.large());
        assertEquals(1, rest.large());
        assertEquals("25.0%", quarters.select("tbody tr").get(0).select("td").get(1).text());

        for (List<PieSlice> slices : List.of(List.of(new PieSlice("full", 1)),
            List.of(new PieSlice("half", 1), new PieSlice("other", 1)))) {
            Document donut = parse(PieChart.create(OPTIONS, slices).withHoleRatio(0.5));
            for (Element path : donut.select("svg path")) {
                List<Arc> rings = arcs(path.attr("d"));
                assertEquals(slices.size() == 1 ? 4 : 2, rings.size());
                for (int i = 0; i < rings.size(); i++) {
                    Arc arc = rings.get(i);
                    boolean outer = i < rings.size() / 2;
                    assertEquals(outer ? RADIUS : RADIUS / 2, arc.rx(), EPSILON);
                    assertEquals(arc.rx(), arc.ry(), EPSILON);
                    assertEquals(outer ? 1 : 0, arc.sweep());
                    assertEquals(outer ? RADIUS : RADIUS / 2,
                        Math.hypot(arc.x() - CENTER_X, arc.y() - CENTER_Y), EPSILON);
                }
            }
        }
    }

    @Test
    void nearFullPieIsNotReplacedByAFullCircleAndTinySlicesRemainInTable() {
        Document doc = parse(PieChart.create(OPTIONS,
            List.of(new PieSlice("large", 1), new PieSlice("tiny", 1e-11), new PieSlice("zero", 0))));
        var paths = doc.select("svg path");
        assertEquals(2, paths.size());
        List<Arc> large = arcs(paths.get(0).attr("d"));
        assertEquals(1, large.size());
        assertEquals(1, large.get(0).large());
        assertNotEquals(CENTER_X, large.get(0).x());
        assertEquals(CENTER_Y - RADIUS, large.get(0).y(), EPSILON);
        assertTrue(Math.abs(large.get(0).x() - CENTER_X) < 1e-7);
        Arc tiny = arcs(paths.get(1).attr("d")).get(0);
        assertEquals(0, tiny.large());
        assertPoint(tiny, CENTER_X, CENTER_Y - RADIUS);
        assertEquals(3, doc.select("tbody tr").size());
        assertEquals("1.0E-11", doc.select("tbody tr").get(1).selectFirst("td").text());
        assertEquals("0.0", doc.select("tbody tr").get(2).selectFirst("td").text());
        assertTrue(doc.select(".sp-chart-legend").text().contains("zero"));
        assertFiniteGeometry(doc);
    }

    @Test
    void minimumDimensionsAndDenseLongLabelsStayBoundedWithoutDroppingData() {
        assertThrows(IllegalArgumentException.class, () -> OPTIONS.withSize(319, 240));
        assertThrows(IllegalArgumentException.class, () -> OPTIONS.withSize(320, 239));
        assertThrows(IllegalArgumentException.class, () -> new ChartOptions("", "", 1, 1, "", ""));
        String longLabel = "Long axis 😀 漢字 ".repeat(20);
        ChartOptions options = OPTIONS.withSize(320, 240).withAxisLabels(longLabel, longLabel);
        List<String> categories = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            categories.add("category-" + i + " " + longLabel);
            values.add((double) i);
        }
        CategoricalData data = new CategoricalData(categories, List.of(new ChartSeries("S", values)));
        for (Component chart : List.of(BarChart.create(options, data), LineChart.create(options, data),
            ScatterChart.create(options, List.of(new ScatterSeries("S", values.stream()
                .map(v -> new DataPoint(v, v)).toList()))))) {
            Document doc = parse(chart);
            assertEquals("0 0 320 240", doc.selectFirst("svg").attr("viewBox"));
            assertEquals(100, doc.select("tbody tr").size());
            assertEquals(100, doc.select("svg rect, svg circle").size());
            assertTrue(doc.select("svg text").size() <= 12);
            List<double[]> categoryExtents = new ArrayList<>();
            for (Element text : doc.select("svg text")) {
                double x = number(text, "x"), y = number(text, "y");
                double width = number(text, "textLength");
                assertTrue(width >= 0);
                double start = switch (text.attr("text-anchor")) {
                    case "start" -> x;
                    case "end" -> x - width;
                    default -> x - width / 2;
                };
                if (text.hasAttr("transform")) {
                    assertTrue(y - width / 2 >= 0 && y + width / 2 <= 240);
                } else {
                    assertTrue(start >= 0 && start + width <= 320);
                    assertTrue(y >= 0 && y + number(text, "font-size") <= 240);
                    if (y == 194) {
                        categoryExtents.add(new double[]{start, start + width});
                    }
                }
                assertEquals("spacingAndGlyphs", text.attr("lengthAdjust"));
            }
            for (int i = 1; i < categoryExtents.size(); i++) {
                assertTrue(categoryExtents.get(i)[0] > categoryExtents.get(i - 1)[1]);
            }
            assertEquals(2, doc.select("svg text > title").stream()
                .filter(t -> t.text().equals(longLabel.trim())).count());
            if (!(chart instanceof ScatterChart)) {
                assertEquals(categories, doc.select("tbody th").stream().map(Element::wholeText).toList());
            }
            assertFiniteGeometry(doc);
        }
    }

    @Test
    void emptyValuesAreExplicitButZeroValuesAreNotMisrepresentedAsMissing() {
        CategoricalData noSeries = new CategoricalData(List.of("retained A", "retained B"), List.of());
        CategoricalData emptySeries = new CategoricalData(List.of(), List.of(new ChartSeries("retained S", List.of())));
        for (CategoricalData data : List.of(noSeries, emptySeries, new CategoricalData(List.of(), List.of()))) {
            for (Component chart : List.of(BarChart.create(OPTIONS, data), LineChart.create(OPTIONS, data))) {
                Document doc = parse(chart);
                assertEquals("No data", label(doc, "No data").ownText());
                assertEquals(data.categories().size(), doc.select("tbody tr").size());
                assertEquals(data.series().size() + 1, doc.select("thead th").size());
                for (ChartSeries series : data.series()) {
                    assertTrue(doc.select(".sp-chart-legend").text().contains(series.name()));
                }
            }
        }
        Document scatter = parse(ScatterChart.create(OPTIONS, List.of(new ScatterSeries("retained", List.of()))));
        assertNotNull(label(scatter, "No data"));
        assertEquals("retained", scatter.selectFirst("tbody th").text());
        assertTrue(scatter.select(".sp-chart-legend").text().contains("retained"));
        for (Component chart : List.of(BarChart.create(OPTIONS, categorical(List.of(0.0))),
            LineChart.create(OPTIONS, categorical(List.of(0.0))),
            ScatterChart.create(OPTIONS, List.of(new ScatterSeries("zero", List.of(new DataPoint(0, 0))))))) {
            assertTrue(parse(chart).select("svg text").stream().noneMatch(t -> t.ownText().equals("No data")));
        }
        Document zeroPie = parse(PieChart.create(OPTIONS, List.of(new PieSlice("zero", 0))).withHoleRatio(0.5));
        assertNotNull(label(zeroPie, "No data"));
        assertEquals("zero", zeroPie.selectFirst("tbody th").text());
        assertEquals("0.0", zeroPie.selectFirst("tbody td").text());
    }

    @Test
    void allChartKindsHonorMissingDefaultsAndCompiledEntryFallbackWithoutCachingData() {
        CategoricalData data = categorical(List.of(1.0));
        SlotKey<CategoricalData> categories = SlotKey.of("cat-default", data);
        SlotKey<List<PieSlice>> pie = SlotKey.of("pie-default", List.of(new PieSlice("default", 1)));
        SlotKey<List<ScatterSeries>> scatter = SlotKey.of("scatter-default",
            List.of(new ScatterSeries("default", List.of(new DataPoint(1, 2)))));
        List<Component> charts = List.of(BarChart.fromSlot(OPTIONS, categories), LineChart.fromSlot(OPTIONS, categories),
            PieChart.fromSlot(OPTIONS, pie), ScatterChart.fromSlot(OPTIONS, scatter));
        for (int i = 0; i < charts.size(); i++) {
            Component chart = charts.get(i);
            SlotKey<?> key = i < 2 ? categories : i == 2 ? pie : scatter;
            Template template = chart.compile();
            String expected = chart.render();
            RenderContext compiledEntry = RenderContext.empty().putCompiled(key, "<b>never chart data</b>")
                .withPolicy(RenderContext.RenderPolicy.COMPILE_ON_FIRST_HIT);
            assertEquals(expected, chart.render(compiledEntry));
            assertEquals(expected, template.render(compiledEntry));
            assertEquals("<b>never chart data</b>", compiledEntry.getCompiled(key).orElseThrow());
            assertFalse(expected.contains("never chart data"));
        }
        List<Component> missing = List.of(BarChart.fromSlot(OPTIONS, SlotKey.of("missing-cat")),
            LineChart.fromSlot(OPTIONS, SlotKey.of("missing-cat")),
            PieChart.fromSlot(OPTIONS, SlotKey.of("missing-pie")),
            ScatterChart.fromSlot(OPTIONS, SlotKey.of("missing-scatter")));
        for (Component chart : missing) {
            RenderContext context = RenderContext.empty().putCompiled(SlotKey.of(
                chart instanceof PieChart ? "missing-pie" : chart instanceof ScatterChart ? "missing-scatter" : "missing-cat"),
                "ignored");
            assertNotNull(label(parse(chart), "No data"));
            assertEquals(chart.render(), chart.compile().render(context));
        }
    }

    @Test
    void everyChartKindAndTemplateRendersConcurrentlyWithFreshContextsFromFirstUse() throws Exception {
        SlotKey<CategoricalData> catKey = SlotKey.of("cat-concurrent");
        SlotKey<List<PieSlice>> pieKey = SlotKey.of("pie-concurrent");
        SlotKey<List<ScatterSeries>> scatterKey = SlotKey.of("scatter-concurrent");
        List<Component> charts = List.of(BarChart.fromSlot(OPTIONS, catKey), LineChart.fromSlot(OPTIONS, catKey),
            PieChart.fromSlot(OPTIONS, pieKey).withHoleRatio(0.5), ScatterChart.fromSlot(OPTIONS, scatterKey));
        List<Template> templates = charts.stream().map(Component::compile).toList();
        int workers = 8;
        CyclicBarrier barrier = new CyclicBarrier(workers);
        try (var executor = Executors.newFixedThreadPool(workers)) {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                int index = i;
                results.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    for (int iteration = 0; iteration < 3; iteration++) {
                        String name = "worker-" + index + "-" + iteration;
                        CategoricalData cat = new CategoricalData(List.of(name),
                            List.of(new ChartSeries("S", List.of((double) index))));
                        List<PieSlice> slices = List.of(new PieSlice(name, index + 1));
                        List<ScatterSeries> points = List.of(new ScatterSeries(name, List.of(new DataPoint(index, iteration))));
                        for (int kind = 0; kind < charts.size(); kind++) {
                            RenderContext direct = RenderContext.empty().put(catKey, cat).put(pieKey, slices).put(scatterKey, points);
                            RenderContext compiled = RenderContext.empty().put(catKey, cat).put(pieKey, slices).put(scatterKey, points)
                                .withPolicy(RenderContext.RenderPolicy.COMPILE_ON_FIRST_HIT);
                            String html = charts.get(kind).render(direct);
                            assertEquals(html, templates.get(kind).render(compiled));
                            assertTrue(html.contains(name));
                            assertFalse(compiled.isCompiled(catKey));
                            assertFalse(compiled.isCompiled(pieKey));
                            assertFalse(compiled.isCompiled(scatterKey));
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void collectionValidationActuallyReachesConstructorsAndCopiesEveryOwnedList() {
        assertThrows(NullPointerException.class, () -> new ChartSeries("S", Arrays.asList((Double) null)));
        assertThrows(NullPointerException.class, () -> new CategoricalData(Arrays.asList((String) null), List.of()));
        assertThrows(NullPointerException.class, () -> new CategoricalData(List.of(), Arrays.asList((ChartSeries) null)));
        assertThrows(NullPointerException.class, () -> new ScatterSeries("S", Arrays.asList((DataPoint) null)));
        assertThrows(NullPointerException.class, () -> PieChart.create(OPTIONS, Arrays.asList((PieSlice) null)));
        assertThrows(NullPointerException.class, () -> ScatterChart.create(OPTIONS, Arrays.asList((ScatterSeries) null)));
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new ChartSeries("S", List.of(invalid)));
            assertThrows(IllegalArgumentException.class, () -> new DataPoint(0, invalid));
            assertThrows(IllegalArgumentException.class, () -> new DataPoint(invalid, 0));
            assertThrows(IllegalArgumentException.class, () -> new PieSlice("S", invalid));
        }
        List<PieSlice> slices = new ArrayList<>(List.of(new PieSlice("original", 1)));
        PieChart pie = PieChart.create(OPTIONS, slices);
        slices.clear();
        assertEquals("original", parse(pie).selectFirst("tbody th").text());
        List<DataPoint> points = new ArrayList<>(List.of(new DataPoint(1, 2)));
        ScatterSeries series = new ScatterSeries("original", points);
        List<ScatterSeries> outer = new ArrayList<>(List.of(series));
        ScatterChart scatter = ScatterChart.create(OPTIONS, outer);
        points.clear();
        outer.clear();
        assertEquals("original", parse(scatter).selectFirst("tbody th").text());
        assertEquals(1, parse(scatter).select("svg circle").size());
        assertThrows(UnsupportedOperationException.class, () -> series.points().clear());
    }

    private static CategoricalData categorical(List<Double> values) {
        List<String> categories = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            categories.add("category-" + i);
        }
        return new CategoricalData(categories, List.of(new ChartSeries("S", values)));
    }

    private static Document parse(Component chart) {
        return Jsoup.parse(chart.render());
    }

    private static Element label(Document doc, String value) {
        return doc.select("svg text").stream().filter(e -> e.ownText().equals(value)).findFirst().orElseThrow();
    }

    private static double number(Element element, String name) {
        assertNotNull(element);
        return Double.parseDouble(element.attr(name));
    }

    private static void assertHeaderScopes(Document doc) {
        assertTrue(doc.select("thead th").stream().allMatch(th -> th.attr("scope").equals("col")));
        assertTrue(doc.select("tbody th").stream().allMatch(th -> th.attr("scope").equals("row")));
    }

    private static void assertFiniteGeometry(Document doc) {
        for (Element element : doc.select("svg *")) {
            for (String attr : List.of("x", "y", "x1", "y1", "x2", "y2", "cx", "cy", "r", "width", "height", "textLength")) {
                if (element.hasAttr(attr)) {
                    assertTrue(Double.isFinite(number(element, attr)), () -> element.outerHtml());
                }
            }
            if (element.hasAttr("d")) {
                for (String token : element.attr("d").split("\\s+")) {
                    if (!List.of("M", "L", "A", "Z").contains(token)) {
                        assertTrue(Double.isFinite(Double.parseDouble(token)));
                    }
                }
            }
        }
    }

    private record Arc(double rx, double ry, int large, int sweep, double x, double y) { }

    private static List<Arc> arcs(String path) {
        var matcher = Pattern.compile("A\\s+(\\S+)\\s+(\\S+)\\s+0\\s+([01])\\s+([01])\\s+(\\S+)\\s+(\\S+)").matcher(path);
        List<Arc> arcs = new ArrayList<>();
        while (matcher.find()) {
            arcs.add(new Arc(Double.parseDouble(matcher.group(1)), Double.parseDouble(matcher.group(2)),
                Integer.parseInt(matcher.group(3)), Integer.parseInt(matcher.group(4)),
                Double.parseDouble(matcher.group(5)), Double.parseDouble(matcher.group(6))));
        }
        return arcs;
    }

    private static void assertPoint(Arc arc, double x, double y) {
        assertEquals(x, arc.x(), EPSILON);
        assertEquals(y, arc.y(), EPSILON);
        assertEquals(RADIUS, arc.rx(), EPSILON);
        assertEquals(RADIUS, arc.ry(), EPSILON);
        assertEquals(1, arc.sweep());
    }
}
