package io.mindspice.demo;

import io.mindspice.demo.pages.ChartExamples;
import io.mindspice.simplypages.charts.BarChart;
import io.mindspice.simplypages.charts.CategoricalData;
import io.mindspice.simplypages.charts.ChartOptions;
import io.mindspice.simplypages.charts.ChartSeries;
import io.mindspice.simplypages.core.Component;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ChartExamplesTest {
    @TempDir Path output;

    @Test void featurePageShowsCompiledSlotOutputAndBothDatasetsRemainStateless() {
        var baseline = Jsoup.parse(ChartExamples.render("baseline"));
        var comparison = Jsoup.parse(ChartExamples.render("comparison"));
        assertNotNull(baseline.getElementById("chart-data"));
        assertNotNull(baseline.getElementById("chart-families"));
        for (String id : List.of("chart-colors", "chart-stacking", "chart-compact"))
            assertNotNull(baseline.getElementById(id), id);
        assertEquals(4, baseline.select("#chart-colors-preview > .sp-chart-demo-item").size());
        assertEquals("baseline", baseline.selectFirst("#chart-refresh option[selected]").attr("value"));
        assertEquals("comparison", comparison.selectFirst("#chart-refresh option[selected]").attr("value"));
        assertTrue(baseline.select("#chart-refresh svg").size() >= 1);
        assertTrue(baseline.select("#chart-refresh table").size() >= 1);
        assertTrue(baseline.select("#chart-data .code-block code").text().contains(".compile()"));
        assertEquals(ChartExamples.refresh("baseline"), ChartExamples.refresh("baseline"));
        assertNotEquals(ChartExamples.refresh("baseline"), ChartExamples.refresh("comparison"));
    }

    @Test void enhancementPreviewsPreserveExactStackedValuesAndCompactAccessibility() {
        var doc = Jsoup.parse(ChartExamples.render("baseline"));
        String[][] expected = {{"10.0", "5.0", "-2.0"}, {"-6.0", "4.0", "3.0"},
            {"8.0", "-3.0", "5.0"}, {"-4.0", "2.0", "-1.0"}};
        for (String id : List.of("chart-stacking-grouped", "chart-stacking-stacked")) {
            var rows = doc.select("#" + id + " table tbody tr");
            assertEquals(4, rows.size(), id);
            for (int row = 0; row < expected.length; row++)
                assertArrayEquals(expected[row], rows.get(row).select("td").eachText().toArray(String[]::new), id + " row " + row);
        }
        assertEquals(128, doc.select("#chart-compact-dense table tbody tr").size());
        assertEquals(0, doc.select("#chart-compact-dense .sp-chart-legend").size());
        assertEquals(0, doc.select("#chart-compact-dense svg circle").size());
        assertEquals(1, doc.select("#chart-compact-singleton svg circle").size());
        var edgeCases = doc.getElementById("chart-edge-cases");
        assertNotNull(edgeCases);
        assertEquals("details", edgeCases.tagName());
        assertFalse(edgeCases.hasAttr("open"));
        assertNotNull(edgeCases.selectFirst("summary"));
        assertNotNull(edgeCases.selectFirst("#chart-compact-singleton"));
        assertTrue(edgeCases.selectFirst("#chart-compact-singleton").attr("style").contains("max-width: 24rem"));
        assertEquals("0 0 320 240", edgeCases.selectFirst("svg").attr("viewBox"));
        assertEquals(0, doc.select("#chart-compact-dense svg line[stroke='#e5e7eb']").size());
        assertTrue(doc.select("#chart-compact-dense svg line[stroke='#374151']").size() >= 2);
        assertTrue(doc.select("#chart-compact-dense svg text").size() > 4);
    }

    @Test void chartFamiliesUseOneCoordinatedPaletteForMarksAndLegends() {
        var doc = Jsoup.parse(ChartExamples.chartFamilies().render());
        List<String> colors = List.of("#245c48", "#0f766e", "#b5742b");
        assertEquals(5, doc.select(".sp-chart").size());
        for (var chart : doc.select(".sp-chart")) {
            var marks = chart.select("svg [data-series-index]");
            assertFalse(marks.isEmpty());
            for (var mark : marks) {
                int index = Integer.parseInt(mark.attr("data-series-index"));
                String color = "var(--sp-chart-color-" + index + ", " + colors.get(index % colors.size()) + ")";
                assertEquals(color, mark.attr(mark.attr("fill").equals("none") ? "stroke" : "fill"));
                var swatch = chart.selectFirst(".sp-chart-legend [data-series-index='" + index + "']");
                assertNotNull(swatch);
                assertTrue(swatch.attr("style").contains("background-color: " + color));
            }
        }
    }

    @Test void displayedSlotFamilyAndEnhancementListingsCompileAndMatchTheirPreviews() throws Exception {
        var page = Jsoup.parse(ChartExamples.render("baseline"));
        String slot = page.selectFirst("#chart-data .code-block code").wholeText();
        String families = page.selectFirst("#chart-families .code-block code").wholeText();
        String colors = page.selectFirst("#chart-colors .code-block code").wholeText();
        String stacking = page.selectFirst("#chart-stacking .code-block code").wholeText();
        String compact = page.selectFirst("#chart-compact .code-block code").wholeText();
        assertTrue(slot.contains(".withColors(\"#245c48\", \"#b5742b\").compile()"));
        Class<?> listing = compile("ChartListings", IMPORTS + "public class ChartListings {" + slot + families
            + colors + stacking + compact + "}");
        var chartField = listing.getDeclaredField("CHART");
        assertTrue(java.lang.reflect.Modifier.isStatic(chartField.getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isFinal(chartField.getModifiers()));
        for (String dataset : List.of("baseline", "comparison", "baseline")) {
            String slotActual = ((Component) listing.getMethod("chartPreview", String.class).invoke(null, dataset)).render();
            assertEquals(normalize(ChartExamples.chartPreview(dataset).render()), normalize(slotActual), dataset);
        }
        String familiesActual = ((Component) listing.getMethod("chartFamilies").invoke(null)).render();
        assertEquals(normalize(ChartExamples.chartFamilies().render()), normalize(familiesActual));
        for (String method : List.of("customizationPreview", "stackedPreview", "compactPreview")) {
            String actual = ((Component) listing.getMethod(method).invoke(null)).render();
            String expected = switch (method) {
                case "customizationPreview" -> ChartExamples.customizationPreview().render();
                case "stackedPreview" -> ChartExamples.stackedPreview().render();
                default -> ChartExamples.compactPreview().render();
            };
            assertEquals(normalize(expected), normalize(actual), method);
        }
    }

    @Test void chartInputsRemainEscapedAtTheChartBoundary() {
        String html = BarChart.create(
            ChartOptions.create("<script>alert(1)</script>").withDescription("<img src=x onerror=alert(1)>")
                .withAxisLabels("<x>", "<&"),
            new CategoricalData(List.of("<svg onload=alert(1)>", "Q2"),
                List.of(new ChartSeries("<b>series</b>", List.of(-2d, 4d))))).render();
        var doc = Jsoup.parseBodyFragment(html);
        assertTrue(doc.select("script, img, [onload], [onerror]").isEmpty());
        assertTrue(doc.text().contains("<script>alert(1)</script>"));
    }

    private static final String IMPORTS = """
        import java.util.*;
        import io.mindspice.simplypages.core.*;
        import io.mindspice.simplypages.components.*;
        import io.mindspice.simplypages.charts.*;
        """;

    private Class<?> compile(String name, String source) throws Exception {
        Path file = output.resolve(name + ".java");
        Files.writeString(file, source);
        var diagnostics = new java.io.ByteArrayOutputStream();
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, diagnostics, diagnostics,
            "-classpath", System.getProperty("java.class.path"), "-d", output.toString(), file.toString()), diagnostics.toString());
        return new URLClassLoader(new java.net.URL[]{output.toUri().toURL()}, getClass().getClassLoader()).loadClass(name);
    }

    private static String normalize(String html) {
        var ids = new LinkedHashMap<String, String>();
        var matcher = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matcher(html);
        return matcher.replaceAll(m -> ids.computeIfAbsent(m.group(), key -> "generated-" + ids.size()));
    }
}
