package io.mindspice.simplypages.charts;

import io.mindspice.simplypages.core.HtmlTag;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

final class ChartRendering {
    static final CategoricalData EMPTY_CATEGORICAL = new CategoricalData(List.of(), List.of());

    private static final MathContext MATH_CONTEXT = new MathContext(34, RoundingMode.HALF_EVEN);
    private static final String[] PALETTE = {
        "#2563eb", "#dc2626", "#059669", "#d97706", "#7c3aed",
        "#0891b2", "#db2777", "#65a30d", "#4f46e5", "#c2410c"
    };
    private static final double TWO_PI = Math.PI * 2;

    private ChartRendering() {
    }

    static String renderBar(ChartOptions options, CategoricalData data) {
        Objects.requireNonNull(data, "data cannot be null");
        HtmlTag root = shell(options, "bar");
        HtmlTag svg = svg(options, "Bar chart: " + options.title());
        Plot plot = plot(options);
        List<Double> values = categoricalValues(data);
        NumericRange range = barRange(values);
        drawAxes(svg, options, plot, range, data.categories(), true);
        if (values.isEmpty()) {
            drawEmpty(svg, plot);
        }

        int categoryCount = data.categories().size();
        int seriesCount = data.series().size();
        double band = categoryCount == 0 ? plot.width() : plot.width() / categoryCount;
        double groupWidth = band * 0.82;
        double barWidth = seriesCount == 0 ? 0 : groupWidth / seriesCount;
        double baseline = yCoordinate(0, range, plot);
        svg.withChild(line(plot.left(), baseline, plot.right(), baseline, "#374151", 1.2, null));

        for (int categoryIndex = 0; categoryIndex < categoryCount; categoryIndex++) {
            double groupStart = plot.left() + categoryIndex * band + (band - groupWidth) / 2;
            for (int seriesIndex = 0; seriesIndex < seriesCount; seriesIndex++) {
                ChartSeries series = data.series().get(seriesIndex);
                double value = series.values().get(categoryIndex);
                double valueY = yCoordinate(value, range, plot);
                double y = Math.min(baseline, valueY);
                double height = Math.abs(valueY - baseline);
                HtmlTag bar = leaf("rect")
                    .withAttribute("x", coordinate(groupStart + seriesIndex * barWidth))
                    .withAttribute("y", coordinate(y))
                    .withAttribute("width", coordinate(barWidth))
                    .withAttribute("height", coordinate(height))
                    .withAttribute("fill", color(seriesIndex));
                bar.withChild(titleNode(series.name() + ", " + data.categories().get(categoryIndex)
                    + ": " + numericText(value)));
                svg.withChild(bar);
            }
        }

        root.withChild(svg);
        addLegend(root, data.series());
        root.withChild(tableDetails(options, categoricalTable(options, data)));
        return root.render();
    }

    static String renderLine(ChartOptions options, CategoricalData data) {
        Objects.requireNonNull(data, "data cannot be null");
        HtmlTag root = shell(options, "line");
        HtmlTag svg = svg(options, "Line chart: " + options.title());
        Plot plot = plot(options);
        List<Double> values = categoricalValues(data);
        NumericRange range = NumericRange.of(values);
        drawAxes(svg, options, plot, range, data.categories(), false);
        if (values.isEmpty()) {
            drawEmpty(svg, plot);
        }

        int categoryCount = data.categories().size();
        for (int seriesIndex = 0; seriesIndex < data.series().size(); seriesIndex++) {
            ChartSeries series = data.series().get(seriesIndex);
            StringBuilder path = new StringBuilder();
            for (int categoryIndex = 0; categoryIndex < categoryCount; categoryIndex++) {
                double x = categoryX(categoryIndex, categoryCount, plot);
                double y = yCoordinate(series.values().get(categoryIndex), range, plot);
                path.append(categoryIndex == 0 ? "M " : " L ")
                    .append(coordinate(x)).append(' ').append(coordinate(y));
            }
            if (!path.isEmpty()) {
                HtmlTag line = new HtmlTag("path")
                    .withAttribute("d", path.toString())
                    .withAttribute("fill", "none")
                    .withAttribute("stroke", color(seriesIndex))
                    .withAttribute("stroke-width", "2");
                line.withChild(titleNode(series.name()));
                svg.withChild(line);
            }
            for (int categoryIndex = 0; categoryIndex < categoryCount; categoryIndex++) {
                double value = series.values().get(categoryIndex);
                HtmlTag point = leaf("circle")
                    .withAttribute("cx", coordinate(categoryX(categoryIndex, categoryCount, plot)))
                    .withAttribute("cy", coordinate(yCoordinate(value, range, plot)))
                    .withAttribute("r", "3")
                    .withAttribute("fill", color(seriesIndex));
                point.withChild(titleNode(series.name() + ", " + data.categories().get(categoryIndex)
                    + ": " + numericText(value)));
                svg.withChild(point);
            }
        }

        root.withChild(svg);
        addLegend(root, data.series());
        root.withChild(tableDetails(options, categoricalTable(options, data)));
        return root.render();
    }

    static String renderScatter(ChartOptions options, List<ScatterSeries> series) {
        Objects.requireNonNull(series, "series cannot be null");
        HtmlTag root = shell(options, "scatter");
        HtmlTag svg = svg(options, "Scatter chart: " + options.title());
        Plot plot = plot(options);
        List<DataPoint> points = scatterPoints(series);
        NumericRange xRange = NumericRange.of(points.stream().map(DataPoint::x).toList());
        NumericRange yRange = NumericRange.of(points.stream().map(DataPoint::y).toList());
        drawAxes(svg, options, plot, yRange, List.of(), false);
        drawNumericXAxis(svg, plot, xRange);
        if (points.isEmpty()) {
            drawEmpty(svg, plot);
        }

        for (int seriesIndex = 0; seriesIndex < series.size(); seriesIndex++) {
            ScatterSeries current = series.get(seriesIndex);
            for (DataPoint point : current.points()) {
                HtmlTag mark = leaf("circle")
                    .withAttribute("cx", coordinate(xCoordinate(point.x(), xRange, plot)))
                    .withAttribute("cy", coordinate(yCoordinate(point.y(), yRange, plot)))
                    .withAttribute("r", "4")
                    .withAttribute("fill", color(seriesIndex));
                mark.withChild(titleNode(current.name() + ": (" + numericText(point.x()) + ", "
                    + numericText(point.y()) + ")"));
                svg.withChild(mark);
            }
        }

        root.withChild(svg);
        addLegend(root, series);
        root.withChild(tableDetails(options, scatterTable(options, series)));
        return root.render();
    }

    static String renderPie(ChartOptions options, List<PieSlice> slices, double holeRatio) {
        Objects.requireNonNull(slices, "slices cannot be null");
        HtmlTag root = shell(options, holeRatio == 0 ? "pie" : "donut");
        HtmlTag svg = svg(options, (holeRatio == 0 ? "Pie chart: " : "Donut chart: ") + options.title());
        Plot plot = plot(options);
        double centerX = plot.left() + plot.width() / 2;
        double centerY = plot.top() + plot.height() / 2;
        double radius = Math.max(0, Math.min(plot.width(), plot.height()) / 2 - 8);
        double innerRadius = radius * holeRatio;
        double maxValue = 0;
        for (PieSlice slice : slices) {
            maxValue = Math.max(maxValue, slice.value());
        }
        double totalScaled = 0;
        if (maxValue > 0) {
            for (PieSlice slice : slices) {
                totalScaled += slice.value() / maxValue;
            }
        }

        if (totalScaled == 0) {
            HtmlTag empty = leaf("circle")
                .withAttribute("cx", coordinate(centerX))
                .withAttribute("cy", coordinate(centerY))
                .withAttribute("r", coordinate(radius))
                .withAttribute("fill", "#f3f4f6")
                .withAttribute("stroke", "#6b7280")
                .withAttribute("stroke-width", "1");
            empty.withChild(titleNode("No non-zero data"));
            svg.withChild(empty);
            svg.withChild(text(centerX, centerY + 4, "No data", "middle", "#374151", 14));
        } else {
            double angle = -Math.PI / 2;
            for (int index = 0; index < slices.size(); index++) {
                PieSlice slice = slices.get(index);
                double fraction = slice.value() == 0 ? 0 : (slice.value() / maxValue) / totalScaled;
                if (fraction <= 0) {
                    continue;
                }
                double end = angle + fraction * TWO_PI;
                String path = piePath(centerX, centerY, radius, innerRadius, angle, end);
                HtmlTag sector = new HtmlTag("path")
                    .withAttribute("d", path)
                    .withAttribute("fill", color(index))
                    .withAttribute("stroke", "#ffffff")
                    .withAttribute("stroke-width", "1");
                sector.withChild(titleNode(slice.label() + ": " + numericText(slice.value())
                    + " (" + percentText(fraction) + ")"));
                svg.withChild(sector);
                angle = end;
            }
        }

        root.withChild(svg);
        addLegend(root, slices, maxValue, totalScaled);
        root.withChild(tableDetails(options, pieTable(options, slices, maxValue, totalScaled)));
        return root.render();
    }

    private static HtmlTag shell(ChartOptions options, String kind) {
        return new HtmlTag("div")
            .addClass("sp-chart")
            .addClass("sp-chart-" + kind)
            .addStyle("max-width", "100%")
            .addStyle("overflow-wrap", "anywhere");
    }

    private static HtmlTag svg(ChartOptions options, String ariaLabel) {
        String description = options.description().isEmpty()
            ? "Accessible " + ariaLabel.toLowerCase(Locale.ROOT)
            : options.description();
        return new HtmlTag("svg")
            .withAttribute("xmlns", "http://www.w3.org/2000/svg")
            .withAttribute("viewBox", "0 0 " + options.width() + " " + options.height())
            .withAttribute("width", Integer.toString(options.width()))
            .withAttribute("height", Integer.toString(options.height()))
            .withAttribute("role", "img")
            .withAttribute("font-family", "sans-serif")
            .withAttribute("aria-label", ariaLabel)
            .addStyle("width", "100%")
            .addStyle("height", "auto")
            .addStyle("max-width", "100%")
            .addStyle("display", "block")
            .withChild(titleNode(options.title()))
            .withChild(new HtmlTag("desc").withInnerText(description));
    }

    private static HtmlTag titleNode(String value) {
        return new HtmlTag("title").withInnerText(value);
    }

    private static HtmlTag text(double x, double y, String value, String anchor, String fill, int size) {
        return new HtmlTag("text")
            .withAttribute("x", coordinate(x))
            .withAttribute("y", coordinate(y))
            .withAttribute("text-anchor", anchor)
            .withAttribute("fill", fill)
            .withAttribute("font-size", Integer.toString(size))
            .withInnerText(value);
    }

    private static HtmlTag boundedText(double x, double y, String value, String anchor, int size,
                                       double maxWidth, boolean abbreviate) {
        int budget = Math.max(1, (int) (maxWidth / (size * 0.65)));
        String label = abbreviate ? shortLabel(value, Math.min(18, budget)) : value;
        return text(x, y, label, anchor, "#374151", size)
            .withAttribute("textLength", coordinate(Math.min(maxWidth,
                label.codePointCount(0, label.length()) * size * 0.6)))
            .withAttribute("lengthAdjust", "spacingAndGlyphs")
            .withChild(titleNode(value));
    }

    private static void drawEmpty(HtmlTag svg, Plot plot) {
        svg.withChild(text(plot.left() + plot.width() / 2, plot.top() + plot.height() / 2,
            "No data", "middle", "#374151", 14));
    }

    private static void drawAxes(HtmlTag svg, ChartOptions options, Plot plot, NumericRange range,
                                 List<String> categories, boolean bar) {
        List<Double> ticks = range.ticks(4);
        for (double tick : ticks) {
            double y = yCoordinate(tick, range, plot);
            svg.withChild(line(plot.left(), y, plot.right(), y, "#e5e7eb", 1, null));
            svg.withChild(boundedText(plot.left() - 8, y + 4, tickText(tick, ticks), "end", 10,
                plot.left() - 32, false));
        }
        svg.withChild(line(plot.left(), plot.top(), plot.left(), plot.bottom(), "#374151", 1, null));
        svg.withChild(line(plot.left(), plot.bottom(), plot.right(), plot.bottom(), "#374151", 1, null));

        int count = categories.size();
        int capacity = Math.max(1, (int) (plot.width() / 64));
        int stride = Math.max(1, (int) Math.ceil(count / (double) capacity));
        double spacing = count <= 1 ? plot.width() : plot.width() * stride / (bar ? count : count - 1);
        for (int i = 0; i < count; i += stride) {
            double x = bar ? plot.left() + (i + 0.5) * plot.width() / count : categoryX(i, count, plot);
            String anchor = count > 1 && x - plot.left() < spacing / 2 ? "start"
                : count > 1 && plot.right() - x < spacing / 2 ? "end" : "middle";
            double labelWidth = anchor.equals("middle")
                ? Math.min(spacing - 8, 2 * Math.min(x - plot.left(), plot.right() - x))
                : spacing / 2 - 4;
            svg.withChild(boundedText(x, plot.bottom() + 18, categories.get(i), anchor, 10,
                labelWidth, true));
        }
        if (!options.xAxisLabel().isEmpty()) {
            svg.withChild(boundedText(plot.left() + plot.width() / 2, plot.bottom() + 42,
                options.xAxisLabel(), "middle", 11, plot.width(), true));
        }
        if (!options.yAxisLabel().isEmpty()) {
            HtmlTag yLabel = boundedText(13, plot.top() + plot.height() / 2, options.yAxisLabel(),
                "middle", 11, plot.height(), true)
                .withAttribute("transform", "rotate(-90 13 " + coordinate(plot.top() + plot.height() / 2) + ")");
            svg.withChild(yLabel);
        }
    }

    private static void drawNumericXAxis(HtmlTag svg, Plot plot, NumericRange range) {
        int intervals = plot.width() < 360 ? 2 : 4;
        List<Double> ticks = range.ticks(intervals);
        for (int i = 0; i < ticks.size(); i++) {
            double tick = ticks.get(i);
            double x = xCoordinate(tick, range, plot);
            double before = i == 0 ? plot.width() : x - xCoordinate(ticks.get(i - 1), range, plot);
            double after = i == ticks.size() - 1 ? plot.width() : xCoordinate(ticks.get(i + 1), range, plot) - x;
            String anchor = i == 0 && ticks.size() > 1 ? "start"
                : i == ticks.size() - 1 && ticks.size() > 1 ? "end" : "middle";
            double labelWidth = switch (anchor) {
                case "start" -> after / 2 - 4;
                case "end" -> before / 2 - 4;
                default -> Math.min(before, after) - 8;
            };
            svg.withChild(line(x, plot.top(), x, plot.bottom(), "#f3f4f6", 1, null));
            svg.withChild(boundedText(x, plot.bottom() + 18, tickText(tick, ticks), anchor, 10,
                labelWidth, false));
        }
    }

    private static HtmlTag line(double x1, double y1, double x2, double y2, String stroke,
                                double width, String title) {
        HtmlTag line = leaf("line")
            .withAttribute("x1", coordinate(x1))
            .withAttribute("y1", coordinate(y1))
            .withAttribute("x2", coordinate(x2))
            .withAttribute("y2", coordinate(y2))
            .withAttribute("stroke", stroke)
            .withAttribute("stroke-width", coordinate(width));
        if (title != null) {
            line.withChild(titleNode(title));
        }
        return line;
    }

    private static HtmlTag leaf(String name) {
        return new HtmlTag(name);
    }

    private static Plot plot(ChartOptions options) {
        double width = options.width();
        double height = options.height();
        double left = 104;
        double right = Math.max(left + 1, width - 22);
        double top = Math.min(52, Math.max(34, height * 0.13));
        double bottom = Math.max(top + 1, height - 64);
        return new Plot(left, top, right - left, bottom - top);
    }

    private static double categoryX(int index, int count, Plot plot) {
        if (count <= 0) {
            return plot.left() + plot.width() / 2;
        }
        return count == 1
            ? plot.left() + plot.width() / 2
            : plot.left() + index * plot.width() / (count - 1);
    }

    private static double xCoordinate(double value, NumericRange range, Plot plot) {
        return plot.left() + range.normalized(value) * plot.width();
    }

    private static double yCoordinate(double value, NumericRange range, Plot plot) {
        return plot.bottom() - range.normalized(value) * plot.height();
    }

    private static NumericRange barRange(List<Double> values) {
        if (values.isEmpty()) {
            return NumericRange.of(0, 1);
        }
        double min = 0;
        double max = 0;
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        if (min == max) {
            max = 1;
        }
        return NumericRange.of(min, max);
    }

    private static List<Double> categoricalValues(CategoricalData data) {
        List<Double> values = new ArrayList<>();
        for (ChartSeries series : data.series()) {
            values.addAll(series.values());
        }
        return values;
    }

    private static List<DataPoint> scatterPoints(List<ScatterSeries> series) {
        List<DataPoint> points = new ArrayList<>();
        for (ScatterSeries value : series) {
            points.addAll(value.points());
        }
        return points;
    }

    private static void addLegend(HtmlTag root, List<?> values) {
        HtmlTag legend = new HtmlTag("div")
            .addClass("sp-chart-legend")
            .withAttribute("aria-label", "Legend")
            .addStyle("display", "flex")
            .addStyle("flex-wrap", "wrap")
            .addStyle("gap", "0.5rem 1rem")
            .addStyle("max-width", "100%")
            .addStyle("overflow-wrap", "anywhere")
            .addStyle("margin", "0.5rem 0");
        for (int i = 0; i < values.size(); i++) {
            String label = values.get(i) instanceof ChartSeries series ? series.name()
                : values.get(i) instanceof ScatterSeries series ? series.name()
                : "";
            legend.withChild(legendItem(i, label));
        }
        root.withChild(legend);
    }

    private static void addLegend(HtmlTag root, List<PieSlice> slices, double maxValue, double totalScaled) {
        HtmlTag legend = new HtmlTag("div")
            .addClass("sp-chart-legend")
            .withAttribute("aria-label", "Legend")
            .addStyle("display", "flex")
            .addStyle("flex-wrap", "wrap")
            .addStyle("gap", "0.5rem 1rem")
            .addStyle("max-width", "100%")
            .addStyle("overflow-wrap", "anywhere")
            .addStyle("margin", "0.5rem 0");
        for (int i = 0; i < slices.size(); i++) {
            PieSlice slice = slices.get(i);
            double fraction = totalScaled == 0 || slice.value() == 0 ? 0 : (slice.value() / maxValue) / totalScaled;
            legend.withChild(legendItem(i, slice.label() + " (" + percentText(fraction) + ")"));
        }
        root.withChild(legend);
    }

    private static HtmlTag legendItem(int index, String label) {
        HtmlTag item = new HtmlTag("span")
            .addStyle("display", "inline-flex")
            .addStyle("align-items", "center")
            .addStyle("gap", "0.3rem")
            .addStyle("max-width", "100%");
        HtmlTag marker = new HtmlTag("span")
            .withAttribute("aria-hidden", "true")
            .addStyle("display", "inline-block")
            .addStyle("width", "0.75rem")
            .addStyle("height", "0.75rem")
            .addStyle("flex", "0 0 auto")
            .addStyle("background-color", color(index));
        item.withChild(marker).withChild(new HtmlTag("span").withInnerText(label));
        return item;
    }

    private static HtmlTag tableDetails(ChartOptions options, HtmlTag table) {
        return new HtmlTag("details")
            .addStyle("max-width", "100%")
            .addStyle("overflow-x", "auto")
            .withChild(new HtmlTag("summary").withInnerText(summary(options)))
            .withChild(table);
    }

    private static HtmlTag categoricalTable(ChartOptions options, CategoricalData data) {
        HtmlTag table = table(options);
        HtmlTag head = new HtmlTag("tr").withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Category"));
        for (ChartSeries series : data.series()) {
            head.withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText(series.name()));
        }
        table.withChild(new HtmlTag("thead").withChild(head));
        HtmlTag body = new HtmlTag("tbody");
        for (int categoryIndex = 0; categoryIndex < data.categories().size(); categoryIndex++) {
            HtmlTag row = new HtmlTag("tr").withChild(new HtmlTag("th").withAttribute("scope", "row")
                .withInnerText(data.categories().get(categoryIndex)));
            for (ChartSeries series : data.series()) {
                row.withChild(new HtmlTag("td").withInnerText(numericText(series.values().get(categoryIndex))));
            }
            body.withChild(row);
        }
        table.withChild(body);
        return table;
    }

    private static HtmlTag scatterTable(ChartOptions options, List<ScatterSeries> series) {
        HtmlTag table = table(options);
        table.withChild(new HtmlTag("thead").withChild(new HtmlTag("tr")
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Series"))
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("X"))
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Y"))));
        HtmlTag body = new HtmlTag("tbody");
        for (ScatterSeries current : series) {
            if (current.points().isEmpty()) {
                body.withChild(new HtmlTag("tr")
                    .withChild(new HtmlTag("th").withAttribute("scope", "row").withInnerText(current.name()))
                    .withChild(new HtmlTag("td"))
                    .withChild(new HtmlTag("td")));
            } else {
                for (DataPoint point : current.points()) {
                    body.withChild(new HtmlTag("tr")
                        .withChild(new HtmlTag("th").withAttribute("scope", "row").withInnerText(current.name()))
                        .withChild(new HtmlTag("td").withInnerText(numericText(point.x())))
                        .withChild(new HtmlTag("td").withInnerText(numericText(point.y()))));
                }
            }
        }
        table.withChild(body);
        return table;
    }

    private static HtmlTag pieTable(ChartOptions options, List<PieSlice> slices, double maxValue, double totalScaled) {
        HtmlTag table = table(options);
        table.withChild(new HtmlTag("thead").withChild(new HtmlTag("tr")
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Label"))
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Value"))
            .withChild(new HtmlTag("th").withAttribute("scope", "col").withInnerText("Percent"))));
        HtmlTag body = new HtmlTag("tbody");
        for (PieSlice slice : slices) {
            double fraction = totalScaled == 0 || slice.value() == 0 ? 0 : (slice.value() / maxValue) / totalScaled;
            body.withChild(new HtmlTag("tr")
                .withChild(new HtmlTag("th").withAttribute("scope", "row").withInnerText(slice.label()))
                .withChild(new HtmlTag("td").withInnerText(numericText(slice.value())))
                .withChild(new HtmlTag("td").withInnerText(percentText(fraction))));
        }
        table.withChild(body);
        return table;
    }

    private static HtmlTag table(ChartOptions options) {
        return new HtmlTag("table")
            .addClass("sp-chart-data")
            .addStyle("width", "100%")
            .addStyle("border-collapse", "collapse")
            .withChild(new HtmlTag("caption").withInnerText(summary(options)));
    }

    private static String summary(ChartOptions options) {
        return options.title().isEmpty() ? "Chart data" : options.title() + " data";
    }

    private static String piePath(double cx, double cy, double outer, double inner, double start, double end) {
        double span = end - start;
        double outerStartX = cx + outer * Math.cos(start);
        double outerStartY = cy + outer * Math.sin(start);
        if (span >= TWO_PI) {
            double opposite = start + Math.PI;
            double outerOppositeX = cx + outer * Math.cos(opposite);
            double outerOppositeY = cy + outer * Math.sin(opposite);
            if (inner == 0) {
                return "M " + coordinate(cx) + " " + coordinate(cy) + " L " + coordinate(outerStartX)
                    + " " + coordinate(outerStartY) + " A " + coordinate(outer) + " " + coordinate(outer)
                    + " 0 1 1 " + coordinate(outerOppositeX) + " " + coordinate(outerOppositeY)
                    + " A " + coordinate(outer) + " " + coordinate(outer) + " 0 1 1 "
                    + coordinate(outerStartX) + " " + coordinate(outerStartY) + " Z";
            }
            double innerStartX = cx + inner * Math.cos(start);
            double innerStartY = cy + inner * Math.sin(start);
            double innerOppositeX = cx + inner * Math.cos(opposite);
            double innerOppositeY = cy + inner * Math.sin(opposite);
            return "M " + coordinate(outerStartX) + " " + coordinate(outerStartY)
                + " A " + coordinate(outer) + " " + coordinate(outer) + " 0 1 1 "
                + coordinate(outerOppositeX) + " " + coordinate(outerOppositeY)
                + " A " + coordinate(outer) + " " + coordinate(outer) + " 0 1 1 "
                + coordinate(outerStartX) + " " + coordinate(outerStartY)
                + " L " + coordinate(innerStartX) + " " + coordinate(innerStartY)
                + " A " + coordinate(inner) + " " + coordinate(inner) + " 0 1 0 "
                + coordinate(innerOppositeX) + " " + coordinate(innerOppositeY)
                + " A " + coordinate(inner) + " " + coordinate(inner) + " 0 1 0 "
                + coordinate(innerStartX) + " " + coordinate(innerStartY) + " Z";
        }

        double outerEndX = cx + outer * Math.cos(end);
        double outerEndY = cy + outer * Math.sin(end);
        int largeArc = span > Math.PI ? 1 : 0;
        if (inner == 0) {
            return "M " + coordinate(cx) + " " + coordinate(cy) + " L " + coordinate(outerStartX)
                + " " + coordinate(outerStartY) + " A " + coordinate(outer) + " " + coordinate(outer)
                + " 0 " + largeArc + " 1 " + coordinate(outerEndX) + " " + coordinate(outerEndY) + " Z";
        }
        double innerStartX = cx + inner * Math.cos(start);
        double innerStartY = cy + inner * Math.sin(start);
        double innerEndX = cx + inner * Math.cos(end);
        double innerEndY = cy + inner * Math.sin(end);
        return "M " + coordinate(outerStartX) + " " + coordinate(outerStartY)
            + " A " + coordinate(outer) + " " + coordinate(outer) + " 0 " + largeArc + " 1 "
            + coordinate(outerEndX) + " " + coordinate(outerEndY)
            + " L " + coordinate(innerEndX) + " " + coordinate(innerEndY)
            + " A " + coordinate(inner) + " " + coordinate(inner) + " 0 " + largeArc + " 0 "
            + coordinate(innerStartX) + " " + coordinate(innerStartY) + " Z";
    }

    private static String color(int index) {
        return PALETTE[Math.floorMod(index, PALETTE.length)];
    }

    private static String shortLabel(String value, int maxCharacters) {
        if (value.codePointCount(0, value.length()) <= maxCharacters) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, Math.max(0, maxCharacters - 1))) + "…";
    }

    private static String coordinate(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalStateException("non-finite chart coordinate");
        }
        return value == 0 ? "0" : Double.toString(value);
    }

    private static String numericText(double value) {
        return Double.toString(value);
    }

    private static String compactTick(double value) {
        return value == 0 ? "0" : String.format(Locale.ROOT, "%.6g", value);
    }

    private static String tickText(double value, List<Double> ticks) {
        String compact = compactTick(value);
        return ticks.stream().anyMatch(other -> other != value && compactTick(other).equals(compact))
            ? numericText(value) : compact;
    }

    private static String percentText(double fraction) {
        return String.format(Locale.ROOT, "%.1f%%", fraction * 100);
    }

    private record Plot(double left, double top, double width, double height) {
        double right() {
            return left + width;
        }

        double bottom() {
            return top + height;
        }
    }

    private record NumericRange(double min, double max, BigDecimal exactMin, BigDecimal exactSpan) {
        static NumericRange of(List<Double> values) {
            if (values.isEmpty()) {
                return of(0, 1);
            }
            double min = values.get(0);
            double max = values.get(0);
            for (double value : values) {
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
            return of(min, max);
        }

        static NumericRange of(double min, double max) {
            if (!Double.isFinite(min) || !Double.isFinite(max) || min > max) {
                throw new IllegalArgumentException("invalid numeric range");
            }
            BigDecimal exactMin = new BigDecimal(min);
            BigDecimal exactMax = new BigDecimal(max);
            return new NumericRange(min, max, exactMin, exactMax.subtract(exactMin));
        }

        double normalized(double value) {
            if (min == max || exactSpan.signum() == 0) {
                return 0.5;
            }
            BigDecimal ratio = new BigDecimal(value).subtract(exactMin)
                .divide(exactSpan, MATH_CONTEXT);
            double normalized = ratio.doubleValue();
            if (!Double.isFinite(normalized)) {
                throw new IllegalStateException("non-finite chart normalization");
            }
            return Math.max(0, Math.min(1, normalized));
        }

        double valueAt(double fraction) {
            if (exactSpan.signum() == 0) {
                return min;
            }
            return exactMin.add(exactSpan.multiply(BigDecimal.valueOf(fraction))).doubleValue();
        }

        List<Double> ticks(int intervals) {
            List<Double> ticks = new ArrayList<>();
            for (int i = 0; i <= intervals; i++) {
                double value = valueAt(i / (double) intervals);
                if (ticks.isEmpty() || value != ticks.get(ticks.size() - 1)) {
                    ticks.add(value);
                }
            }
            return ticks;
        }
    }
}
