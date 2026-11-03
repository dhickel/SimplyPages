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
        assertEquals("baseline", baseline.selectFirst("#chart-refresh option[selected]").attr("value"));
        assertEquals("comparison", comparison.selectFirst("#chart-refresh option[selected]").attr("value"));
        assertTrue(baseline.select("#chart-refresh svg").size() >= 1);
        assertTrue(baseline.select("#chart-refresh table").size() >= 1);
        assertTrue(baseline.select("#chart-data .code-block code").text().contains(".compile()"));
        assertEquals(ChartExamples.refresh("baseline"), ChartExamples.refresh("baseline"));
        assertNotEquals(ChartExamples.refresh("baseline"), ChartExamples.refresh("comparison"));
    }

    @Test void displayedSlotAndFamilyListingsCompileAndMatchTheirPreviews() throws Exception {
        var page = Jsoup.parse(ChartExamples.render("baseline"));
        String slot = page.selectFirst("#chart-data .code-block code").wholeText();
        String families = page.selectFirst("#chart-families .code-block code").wholeText();
        Class<?> listing = compile("ChartListings", IMPORTS + "public class ChartListings {" + slot + families + "}");
        var chartField = listing.getDeclaredField("CHART");
        assertTrue(java.lang.reflect.Modifier.isStatic(chartField.getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isFinal(chartField.getModifiers()));
        for (String dataset : List.of("baseline", "comparison", "baseline")) {
            String slotActual = ((Component) listing.getMethod("chartPreview", String.class).invoke(null, dataset)).render();
            assertEquals(normalize(ChartExamples.chartPreview(dataset).render()), normalize(slotActual), dataset);
        }
        String familiesActual = ((Component) listing.getMethod("chartFamilies").invoke(null)).render();
        assertEquals(normalize(ChartExamples.chartFamilies().render()), normalize(familiesActual));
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
