# Server-rendered SVG charts

The optional `simplypages-charts` module renders grouped bars, multiple lines, pie and donut charts, and scatter plots on the server. SVG scales responsively and native disclosure tables expose the underlying data. No chart JavaScript or external stylesheet is required.

## Install from this checkout

Use JDK 21 or later and run `./mvnw -pl simplypages-charts -am install` at the repository root. Add this dependency to your application; core `io.mindspice:simplypages:1.2.1` arrives transitively.

```xml
<dependency>
  <groupId>io.mindspice</groupId>
  <artifactId>simplypages-charts</artifactId>
  <version>1.2.1</version>
</dependency>
```

The existing remote `v1.2.1` tag predates this module. This checkout's charts are not available from that tag or its JitPack build; this is not a Maven Central publication claim.

## Complete example

Save as `example/charts/SvgChartsExample.java`. It renders all four chart types, including a donut, and shares a compiled slot-driven chart between two request-local contexts.

```java
package example.charts;

import io.mindspice.simplypages.charts.BarChart;
import io.mindspice.simplypages.charts.CategoricalData;
import io.mindspice.simplypages.charts.ChartOptions;
import io.mindspice.simplypages.charts.ChartSeries;
import io.mindspice.simplypages.charts.DataPoint;
import io.mindspice.simplypages.charts.LineChart;
import io.mindspice.simplypages.charts.PieChart;
import io.mindspice.simplypages.charts.PieSlice;
import io.mindspice.simplypages.charts.ScatterChart;
import io.mindspice.simplypages.charts.ScatterSeries;
import io.mindspice.simplypages.core.RenderContext;
import io.mindspice.simplypages.core.SlotKey;
import io.mindspice.simplypages.core.Template;
import java.util.List;

public class SvgChartsExample {
    private static final SlotKey<CategoricalData> DATA = SlotKey.of("chart-data");
    private static final ChartOptions OPTIONS = ChartOptions.create("Queue activity")
        .withDescription("Work items per week")
        .withAxisLabels("Week", "Items");
    private static final Template TEMPLATE = BarChart.fromSlot(OPTIONS, DATA).compile();

    public static void main(String[] args) {
        renderExamples().forEach(System.out::println);
    }

    public static List<String> renderExamples() {
        CategoricalData first = new CategoricalData(List.of("W1", "W2"), List.of(
            new ChartSeries("Open", List.of(4.0, 7.0)),
            new ChartSeries("Closed", List.of(3.0, 5.0))));
        CategoricalData second = new CategoricalData(List.of("W1", "W2"), List.of(
            new ChartSeries("Open", List.of(2.0, 6.0))));
        List<PieSlice> slices = List.of(new PieSlice("Open", 4), new PieSlice("Closed", 6));
        List<ScatterSeries> points = List.of(new ScatterSeries("Samples", List.of(
            new DataPoint(1, 3), new DataPoint(2, 5))));

        RenderContext requestOne = RenderContext.builder().with(DATA, first).build();
        RenderContext requestTwo = RenderContext.builder().with(DATA, second).build();
        return List.of(
            BarChart.create(OPTIONS, first).render(),
            LineChart.create(OPTIONS, first).render(),
            PieChart.create(ChartOptions.create("Share"), slices).render(),
            PieChart.create(ChartOptions.create("Share donut"), slices).withHoleRatio(0.5).render(),
            ScatterChart.create(ChartOptions.create("Samples"), points).render(),
            TEMPLATE.render(requestOne),
            TEMPLATE.render(requestTwo));
    }
}
```

## Data and rendering contract

All public types are in `io.mindspice.simplypages.charts`. `ChartOptions` holds title, description, dimensions and axis labels; `create(title)` defaults to 720 by 400, with a minimum size of 320 by 240. Its `withDescription`, `withSize` and `withAxisLabels` methods return new options. `CategoricalData` combines categories with `ChartSeries` values, one value per category. Scatter data uses `ScatterSeries` and `DataPoint`; pie data uses `PieSlice`. Record lists and direct pie and scatter lists are defensively copied. Nulls and nonfinite numbers are rejected in these inputs, as are negative pie values and mismatched category counts. `withHoleRatio` returns a new pie chart and accepts finite values from zero inclusive to one exclusive.

Each chart has `create(options, data)` and typed `fromSlot(options, key)` factories. Missing or empty slot data renders a chart with no data; key default providers follow `RenderContext.get`. Compiled slot entries likewise follow core `get` semantics, falling back to the default or empty data rather than treating `putCompiled` markup as chart data. Chart components are immutable live delegates when compiled; use a separate context per request. Pie and scatter slot lists remain caller-owned at render time: do not mutate them concurrently with rendering. Labels and descriptions are escaped, SVG uses a fixed palette, and rendering does not accept raw HTML as chart markup.

Visible category labels may be sampled and long axis or category labels truncated to fit; rendered labels carry full text in native SVG title tooltips. Disclosure tables use scoped headers and retain the data, with numeric values formatted by `Double.toString`; data-mark tooltips use the same value representation. Axis ticks and pie percentages use display formatting. Empty plots show an explicit “No data” state. Native disclosure works without chart JavaScript; tooltip presentation depends on the browser and input device.

For HTMX refresh, let your application own an endpoint that renders a fresh chart inside a stable wrapper and returns it for an ordinary wrapper replacement. The library installs no endpoint and does not supply authentication, authorization or CSRF enforcement. See the [page and fragment guide](../how-to/serve-pages-and-fragments.md). The site demonstrates charts at `/demos/components/charts#barchart`, `#linechart`, `#piechart`, and `#scatterchart`, and slot refresh at `/demos/features/charts`.

[Reference index](README.md) · [Dashboard guide](../how-to/build-a-dashboard.md)
