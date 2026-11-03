package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.Template;
import io.mindspice.simplypages.core.SlotKey;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartComponentsTest {
    @Test
    void recordsValidateAndDefensivelyCopyInputs() {
        List<Double> values = new ArrayList<>(List.of(1.0, 2.0));
        ChartSeries series = new ChartSeries("sales", values);
        values.set(0, 99.0);
        assertEquals(List.of(1.0, 2.0), series.values());
        assertThrows(UnsupportedOperationException.class, () -> series.values().add(3.0));

        List<String> categories = new ArrayList<>(List.of("A", "B"));
        CategoricalData data = new CategoricalData(categories, List.of(series));
        categories.set(0, "changed");
        assertEquals(List.of("A", "B"), data.categories());
        assertThrows(UnsupportedOperationException.class, () -> data.categories().add("C"));

        assertThrows(IllegalArgumentException.class,
            () -> new CategoricalData(List.of("A"), List.of(new ChartSeries("x", List.of()))));
        assertThrows(IllegalArgumentException.class, () -> new DataPoint(Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> new PieSlice("negative", -1));
        assertThrows(IllegalArgumentException.class, () -> new PieSlice("infinite", Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> new ChartSeries(null, List.of(1.0)));
        assertThrows(NullPointerException.class, () -> new ScatterSeries("x", java.util.Arrays.asList((DataPoint) null)));
    }

    @Test
    void optionsAreImmutableAndValidateDimensions() {
        ChartOptions options = ChartOptions.create("Revenue")
            .withDescription("A description")
            .withSize(640, 360)
            .withAxisLabels("Month", "Amount");

        assertEquals("Revenue", options.title());
        assertEquals("A description", options.description());
        assertEquals(640, options.width());
        assertEquals(360, options.height());
        assertEquals("Month", options.xAxisLabel());
        assertEquals("Amount", options.yAxisLabel());
        assertNotSame(options, options.withDescription("other"));
        assertThrows(IllegalArgumentException.class, () -> options.withSize(0, 1));
        assertThrows(IllegalArgumentException.class, () -> options.withSize(1, -1));
        assertThrows(IllegalArgumentException.class, () -> PieChart.create(options, List.of()).withHoleRatio(1));
        assertThrows(IllegalArgumentException.class, () -> PieChart.create(options, List.of()).withHoleRatio(Double.NaN));
    }

    @Test
    void barAndLineRenderAccessibleSvgGeometryAndCompleteTables() {
        CategoricalData data = new CategoricalData(
            List.of("January", "A very long category label that truncates"),
            List.of(
                new ChartSeries("North", List.of(10.0, -5.0)),
                new ChartSeries("South", List.of(4.0, 8.0))));
        ChartOptions options = ChartOptions.create("Quarterly <Report>")
            .withDescription("<unsafe description>")
            .withAxisLabels("Month", "Revenue");

        String barHtml = BarChart.create(options, data).render();
        Document bar = Jsoup.parse(barHtml);
        assertEquals(1, bar.select("svg[role=img]").size());
        assertEquals(1, bar.select("svg > title").size());
        assertEquals(1, bar.select("svg > desc").size());
        assertEquals(4, bar.select("svg rect").size());
        assertEquals(3, bar.select("details table thead th").size());
        assertEquals(2, bar.select("details table tbody tr").size());
        assertEquals("North", bar.select("details table thead th").get(1).text());
        assertEquals("South", bar.select("details table thead th").get(2).text());
        assertEquals("-5.0", bar.select("details table tbody tr").get(1).select("td").get(0).text());
        assertTrue(bar.select("svg rect title").size() >= 4);
        assertTrue(bar.select("svg text").stream().noneMatch(e -> e.ownText().contains("A very long category label")));
        assertTrue(bar.select("details").text().contains("A very long category label that truncates"));
        assertFalse(barHtml.contains("<script>"));
        assertFalse(barHtml.contains("<unsafe description>"));

        String lineHtml = LineChart.create(options, data).render();
        Document line = Jsoup.parse(lineHtml);
        assertEquals(2, line.select("svg path").size());
        assertEquals(4, line.select("svg circle").size());
        assertEquals(4, line.select("svg circle title").size());
        assertEquals(3, line.select("details table thead th").size());
        assertTrue(line.select("svg path").stream().allMatch(e -> e.attr("d").contains("M")));
    }

    @Test
    void pieDonutScatterAndEmptyStatesRemainMeaningful() {
        ChartOptions options = ChartOptions.create("Distribution");
        PieChart donut = PieChart.create(options, List.of(
            new PieSlice("A", Double.MAX_VALUE),
            new PieSlice("B", Double.MAX_VALUE),
            new PieSlice("zero", 0))).withHoleRatio(0.5);
        String donutHtml = donut.render();
        Document donutDoc = Jsoup.parse(donutHtml);
        assertEquals(2, donutDoc.select("svg path").size());
        assertTrue(donutDoc.select("svg path").stream().allMatch(e -> e.attr("d").contains("A")));
        assertEquals(3, donutDoc.select("details table tbody tr").size());
        assertTrue(donutDoc.select(".sp-chart-legend").text().contains("zero"));

        String emptyPie = PieChart.create(options, List.of()).render();
        assertEquals(1, Jsoup.parse(emptyPie).select("svg circle").size());
        assertTrue(emptyPie.contains("No data"));

        List<ScatterSeries> scatterData = List.of(
            new ScatterSeries("extreme", List.of(
                new DataPoint(-Double.MAX_VALUE, Double.MIN_VALUE),
                new DataPoint(Double.MAX_VALUE, -Double.MIN_VALUE))),
            new ScatterSeries("empty", List.of()));
        String scatterHtml = ScatterChart.create(options.withAxisLabels("X", "Y"), scatterData).render();
        Document scatter = Jsoup.parse(scatterHtml);
        assertEquals(2, scatter.select("svg circle").size());
        assertEquals(2, scatter.select("svg circle title").size());
        assertTrue(scatter.select("svg text").stream().anyMatch(e -> e.ownText().contains("1.79769e+308")));
        assertEquals(3, scatter.select("details table tbody tr").size());
        assertTrue(scatter.select("details").text().contains("empty"));
        assertFalse(scatterHtml.contains("NaN"));
        assertFalse(scatterHtml.contains("Infinity"));

        String emptyBar = BarChart.create(options, new CategoricalData(List.of(), List.of())).render();
        assertEquals(0, Jsoup.parse(emptyBar).select("svg rect").size());
        assertEquals(1, Jsoup.parse(emptyBar).select("details").size());
    }

    @Test
    void slotsDefaultsMissingValuesAndCompiledChartsStayLive() {
        CategoricalData first = new CategoricalData(List.of("one"), List.of(new ChartSeries("value", List.of(1.0))));
        CategoricalData second = new CategoricalData(List.of("two"), List.of(new ChartSeries("value", List.of(2.0))));
        SlotKey<CategoricalData> key = SlotKey.of("categorical", first);
        BarChart chart = BarChart.fromSlot(ChartOptions.create("Slot"), key);

        assertTrue(chart.render(RenderContext.empty()).contains("one"));
        assertFalse(chart.render(RenderContext.empty()).contains("two"));
        assertTrue(chart.render(RenderContext.of(key, second)).contains("two"));
        RenderContext compiledContext = RenderContext.empty().withPolicy(RenderContext.RenderPolicy.COMPILE_ON_FIRST_HIT).put(key, first);
        Template template = chart.compile();
        assertEquals(chart.render(compiledContext), template.render(compiledContext));
        assertFalse(compiledContext.isCompiled(key));
        assertTrue(template.render(RenderContext.of(key, second)).contains("two"));

        LineChart line = LineChart.fromSlot(ChartOptions.create("Line slot"), key);
        Template lineTemplate = line.compile();
        assertEquals(line.render(RenderContext.of(key, first)), lineTemplate.render(RenderContext.of(key, first)));
        assertEquals(line.render(RenderContext.of(key, second)), lineTemplate.render(RenderContext.of(key, second)));

        SlotKey<List<PieSlice>> pieKey = SlotKey.of("pie");
        PieChart pie = PieChart.fromSlot(ChartOptions.create("Pie"), pieKey);
        assertEquals(0, Jsoup.parse(pie.render()).select("details table tbody tr").size());
        assertTrue(pie.render(RenderContext.of(pieKey, List.of(new PieSlice("slot", 3)))).contains("slot"));
        Template pieTemplate = pie.compile();
        assertEquals(pie.render(RenderContext.of(pieKey, List.of(new PieSlice("first", 1)))),
            pieTemplate.render(RenderContext.of(pieKey, List.of(new PieSlice("first", 1)))));
        assertTrue(pieTemplate.render(RenderContext.of(pieKey, List.of(new PieSlice("second", 2)))).contains("second"));

        SlotKey<List<ScatterSeries>> scatterKey = SlotKey.of("scatter");
        ScatterChart scatter = ScatterChart.fromSlot(ChartOptions.create("Scatter"), scatterKey);
        assertTrue(scatter.render(RenderContext.of(scatterKey,
            List.of(new ScatterSeries("live", List.of(new DataPoint(1, 2)))))).contains("live"));
        Template scatterTemplate = scatter.compile();
        assertTrue(scatterTemplate.render(RenderContext.of(scatterKey,
            List.of(new ScatterSeries("compiled", List.of(new DataPoint(3, 4)))))).contains("compiled"));
    }

    @Test
    void chartsRenderConcurrentlyWithIndependentContexts() throws Exception {
        SlotKey<CategoricalData> key = SlotKey.of("concurrent");
        BarChart chart = BarChart.fromSlot(ChartOptions.create("Concurrent"), key);
        Template template = chart.compile();
        int workers = 12;
        CyclicBarrier barrier = new CyclicBarrier(workers);
        try (var executor = Executors.newFixedThreadPool(workers)) {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                int value = i;
                futures.add(executor.submit(() -> {
                    RenderContext context = RenderContext.of(key, new CategoricalData(
                        List.of("category-" + value), List.of(new ChartSeries("series", List.of((double) value)))));
                    barrier.await(10, TimeUnit.SECONDS);
                    String direct = chart.render(context);
                    String compiled = template.render(RenderContext.of(key, new CategoricalData(
                        List.of("category-" + value), List.of(new ChartSeries("series", List.of((double) value))))));
                    assertEquals(direct, compiled);
                    return direct;
                }));
            }
            for (int i = 0; i < workers; i++) {
                assertTrue(futures.get(i).get(20, TimeUnit.SECONDS).contains("category-" + i));
            }
        }
    }

    @Test
    void mapRenderingMatchesDirectRendering() {
        CategoricalData data = new CategoricalData(List.of("A"), List.of(new ChartSeries("S", List.of(1.0))));
        SlotKey<CategoricalData> key = SlotKey.of("map");
        BarChart chart = BarChart.fromSlot(ChartOptions.create("Map"), key);
        String expected = chart.render(RenderContext.of(key, data));
        assertEquals(expected, chart.render(Map.of(key, data)));
    }
}
