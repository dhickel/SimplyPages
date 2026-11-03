package io.mindspice.demo.pages;

import io.mindspice.demo.SiteShell;
import io.mindspice.simplypages.charts.*;
import io.mindspice.simplypages.components.Div;
import io.mindspice.simplypages.components.Header;
import io.mindspice.simplypages.core.HtmlTag;
import io.mindspice.simplypages.components.Paragraph;
import io.mindspice.simplypages.components.RawHtml;
import io.mindspice.simplypages.core.Component;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;
import io.mindspice.simplypages.core.Template;

import java.util.List;
import java.util.Set;

/** Site-owned examples for the optional SVG chart artifact. */
public final class ChartExamples {
    public static final Set<String> DATASETS = Set.of("baseline", "comparison");
    private static final String DOCS = "/docs/reference/svg-charts.md";
    private static final SlotKey<CategoricalData> DATA = SlotKey.of("charts.categorical");
    private static final ChartOptions SLOT_OPTIONS = ChartOptions.create("Quarterly revenue")
        .withDescription("A compiled bar chart receives request-local categorical data.")
        .withSize(720, 400).withAxisLabels("Quarter", "Value");
    private static final Template SLOT_CHART = BarChart.fromSlot(SLOT_OPTIONS, DATA).compile();

    private ChartExamples() {}

    public static boolean isDataset(String dataset) {
        return dataset != null && DATASETS.contains(dataset);
    }

    public static String render(String dataset) {
        String selected = normalizeDataset(dataset);
        Div root = new Div().withChild(new RawHtml(SiteShell.intro(title(),
            "Opt in to server-rendered SVG charts with direct data or compiled request-time slots.")))
            .withChild(new Paragraph("The refresh control is an ordinary GET form first. With HTMX it replaces one stable wrapper with the same server-rendered chart; no session state, JavaScript chart library or randomness is involved."));
        root.withChild(new RawHtml(refresh(selected)))
            .withChild(FeatureExamples.example("chart-data", "Compiled slot data",
                "The chart structure is compiled once. Each request supplies an immutable CategoricalData value through RenderContext.",
                chartPreview(selected), SLOT_SOURCE, "charts/BarChart", DOCS))
            .withChild(FeatureExamples.example("chart-families", "Chart families",
                "The artifact also renders grouped bars, multi-line categorical data, pie and donut variants, and numeric scatter series.",
                chartFamilies(), FAMILIES_SOURCE, "charts/PieChart", DOCS));
        return root.render();
    }

    public static String refresh(String dataset) {
        return refreshComponent(normalizeDataset(dataset)).render();
    }

    public static Component refreshComponent(String dataset) {
        String selected = normalizeDataset(dataset);
        return new Div().withId("chart-refresh").withClass("sp-site-chart-refresh")
            .withChild(new HtmlTag("form").withAttribute("method", "get")
                .withAttribute("action", "/demos/features/charts")
                .withAttribute("hx-get", "/demos/fragments/charts")
                .withAttribute("hx-target", "#chart-refresh")
                .withAttribute("hx-swap", "outerHTML")
                .withChild(new HtmlTag("label").withAttribute("for", "chart-dataset").withInnerText("Dataset"))
                .withChild(new HtmlTag("select").withId("chart-dataset").withAttribute("name", "dataset")
                    .withChild(option("baseline", "Baseline", "baseline".equals(selected)))
                    .withChild(option("comparison", "Comparison", "comparison".equals(selected))))
                .withChild(new HtmlTag("button").withAttribute("type", "submit").withInnerText("Refresh chart")))
            .withChild(chartPreview(selected));
    }

    public static Component chartPreview(String dataset) {
        String selected = normalizeDataset(dataset);
        CategoricalData data = categoricalData(selected);
        Template chart = SLOT_CHART;
        RenderContext context = RenderContext.builder().with(DATA, data).build();
        return new RawHtml(chart.render(context));
    }

    public static Component chartFamilies() {
        ChartOptions categorical = ChartOptions.create("Quarterly trends")
            .withDescription("Grouped bars and multiple lines over shared categories.")
            .withSize(720, 400).withAxisLabels("Quarter", "Value");
        CategoricalData values = new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
            new ChartSeries("Revenue", List.of(18d, 26d, 22d, 31d)),
            new ChartSeries("Cost", List.of(12d, 17d, 15d, 20d))));
        List<PieSlice> slices = List.of(new PieSlice("Core", 46), new PieSlice("Site", 34), new PieSlice("Charts", 20));
        return new Div().withChild(BarChart.create(categorical, values))
            .withChild(LineChart.create(categorical, values))
            .withChild(PieChart.create(ChartOptions.create("Allocation"), slices))
            .withChild(PieChart.create(ChartOptions.create("Allocation · donut"), slices).withHoleRatio(.58))
            .withChild(ScatterChart.create(ChartOptions.create("Observed values")
                .withDescription("Numeric x and y coordinates").withSize(720, 400).withAxisLabels("Input", "Output"), List.of(
                    new ScatterSeries("Observed", List.of(new DataPoint(1, 2), new DataPoint(2, 5), new DataPoint(3, 4), new DataPoint(4, 8))),
                    new ScatterSeries("Expected", List.of(new DataPoint(1, 1), new DataPoint(2, 3), new DataPoint(3, 6), new DataPoint(4, 7))))));
    }

    private static HtmlTag option(String value, String label, boolean selected) {
        HtmlTag option = new HtmlTag("option").withAttribute("value", value).withInnerText(label);
        if (selected) option.withAttribute("selected", "selected");
        return option;
    }

    private static CategoricalData categoricalData(String dataset) {
        return "comparison".equals(dataset)
            ? new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
                new ChartSeries("Revenue", List.of(14d, 23d, 29d, 25d)),
                new ChartSeries("Cost", List.of(10d, 19d, 18d, 21d))))
            : new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
                new ChartSeries("Revenue", List.of(18d, 26d, 22d, 31d)),
                new ChartSeries("Cost", List.of(12d, 17d, 15d, 20d))));
    }

    private static String normalizeDataset(String dataset) {
        return isDataset(dataset) ? dataset : "baseline";
    }

    private static String title() {
        return "Optional SVG charts";
    }

    private static final String SLOT_SOURCE = """
        private static final SlotKey<CategoricalData> DATA = SlotKey.of("charts.categorical");
        private static final ChartOptions OPTIONS = ChartOptions.create("Quarterly revenue")
            .withDescription("A compiled bar chart receives request-local categorical data.")
            .withSize(720, 400).withAxisLabels("Quarter", "Value");
        private static final Template CHART = BarChart.fromSlot(OPTIONS, DATA).compile();

        public static Component chartPreview(String dataset) {
            CategoricalData values = "comparison".equals(dataset)
                ? new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
                    new ChartSeries("Revenue", List.of(14d, 23d, 29d, 25d)),
                    new ChartSeries("Cost", List.of(10d, 19d, 18d, 21d))))
                : new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
                    new ChartSeries("Revenue", List.of(18d, 26d, 22d, 31d)),
                    new ChartSeries("Cost", List.of(12d, 17d, 15d, 20d))));
            return new RawHtml(CHART.render(RenderContext.builder().with(DATA, values).build()));
        }
        """;

    private static final String FAMILIES_SOURCE = """
        public static Component chartFamilies() {
            ChartOptions options = ChartOptions.create("Quarterly trends")
                .withDescription("Grouped bars and multiple lines over shared categories.")
                .withSize(720, 400).withAxisLabels("Quarter", "Value");
            CategoricalData values = new CategoricalData(List.of("Q1", "Q2", "Q3", "Q4"), List.of(
                new ChartSeries("Revenue", List.of(18d, 26d, 22d, 31d)),
                new ChartSeries("Cost", List.of(12d, 17d, 15d, 20d))));
            List<PieSlice> slices = List.of(new PieSlice("Core", 46), new PieSlice("Site", 34), new PieSlice("Charts", 20));
            return new Div().withChild(BarChart.create(options, values))
                .withChild(LineChart.create(options, values))
                .withChild(PieChart.create(ChartOptions.create("Allocation"), slices))
                .withChild(PieChart.create(ChartOptions.create("Allocation · donut"), slices).withHoleRatio(.58))
                .withChild(ScatterChart.create(ChartOptions.create("Observed values").withDescription("Numeric x and y coordinates")
                    .withSize(720, 400).withAxisLabels("Input", "Output"), List.of(
                        new ScatterSeries("Observed", List.of(new DataPoint(1, 2), new DataPoint(2, 5), new DataPoint(3, 4), new DataPoint(4, 8))),
                        new ScatterSeries("Expected", List.of(new DataPoint(1, 1), new DataPoint(2, 3), new DataPoint(3, 6), new DataPoint(4, 7))))));
        }
        """;
}
