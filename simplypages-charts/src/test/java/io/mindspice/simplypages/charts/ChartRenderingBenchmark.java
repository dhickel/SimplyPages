package io.mindspice.simplypages.charts;

import com.sun.management.ThreadMXBean;
import io.mindspice.simplypages.core.Component;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class ChartRenderingBenchmark {
    private static volatile int consumed;

    public static void main(String[] args) throws Exception {
        int warmups = args.length > 0 ? Integer.parseInt(args[0]) : 4;
        int samples = args.length > 1 ? Integer.parseInt(args[1]) : 7;
        int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : 3;
        if (warmups < 1 || samples < 1 || repetitions < 1) {
            throw new IllegalArgumentException("warmups, samples and repetitions must be positive");
        }
        List<Workload> workloads = workloads();
        ThreadMXBean memory = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        boolean allocated = memory.isThreadAllocatedMemorySupported();
        if (allocated && !memory.isThreadAllocatedMemoryEnabled()) memory.setThreadAllocatedMemoryEnabled(true);
        long thread = Thread.currentThread().threadId();
        System.out.println("java=" + Runtime.version() + ",warmups=" + warmups + ",samples=" + samples
            + ",repetitions=" + repetitions + ",allocated=" + allocated);
        System.out.println("workload,median_ns_per_render,median_allocated_bytes,characters,circles,rectangles,table_cells");
        for (int round = 0; round < warmups; round++) {
            for (Workload workload : workloads) consume(workload.chart().render());
        }
        for (Workload workload : workloads) {
            long[] times = new long[samples];
            long[] allocations = new long[samples];
            for (int sample = 0; sample < samples; sample++) {
                long beforeBytes = allocated ? memory.getThreadAllocatedBytes(thread) : 0;
                long beforeTime = System.nanoTime();
                for (int repeat = 0; repeat < repetitions; repeat++) consume(workload.chart().render());
                times[sample] = (System.nanoTime() - beforeTime) / repetitions;
                allocations[sample] = allocated ? (memory.getThreadAllocatedBytes(thread) - beforeBytes) / repetitions : -1;
            }
            Arrays.sort(times);
            Arrays.sort(allocations);
            String html = workload.chart().render();
            System.out.println(workload.name() + "," + times[samples / 2] + "," + allocations[samples / 2]
                + "," + html.length() + "," + count(html, "<circle") + "," + count(html, "<rect")
                + "," + count(html, "<td"));
        }
    }

    private static List<Workload> workloads() throws Exception {
        ChartOptions options = ChartOptions.create("Rendering benchmark <&>").withAxisLabels("Category", "Value");
        CategoricalData small = categorical(8, 2);
        CategoricalData medium = categorical(256, 4);
        CategoricalData dense = categorical(1024, 3);
        List<Workload> workloads = new ArrayList<>();
        workloads.add(new Workload("bar_small", BarChart.create(options, small)));
        workloads.add(new Workload("bar_1024_values", BarChart.create(options, medium)));
        workloads.add(new Workload("line_1024_values", LineChart.create(options, medium)));
        workloads.add(new Workload("line_3072_values", LineChart.create(options, dense)));
        List<ScatterSeries> scatter = new ArrayList<>();
        for (int s = 0; s < 3; s++) {
            List<DataPoint> points = new ArrayList<>();
            for (int i = 0; i < 512; i++) points.add(new DataPoint(i * 0.25 + s, Math.sin(i * .04 + s) * 100));
            scatter.add(new ScatterSeries("Series " + s, points));
        }
        workloads.add(new Workload("scatter_1536_points", ScatterChart.create(options, scatter)));
        List<PieSlice> slices = new ArrayList<>();
        for (int i = 0; i < 40; i++) slices.add(new PieSlice("Slice " + i, i + 1));
        workloads.add(new Workload("pie_40_slices", PieChart.create(options, slices).withHoleRatio(.5)));
        try {
            Component compact = (Component) LineChart.class.getMethod("withPoints", boolean.class)
                .invoke(LineChart.create(options, dense), false);
            workloads.add(new Workload("line_3072_no_markers", compact));
        } catch (NoSuchMethodException ignored) {
            // The identical harness also runs against the pre-enhancement artifact.
        }
        return workloads;
    }

    private static CategoricalData categorical(int count, int seriesCount) {
        List<String> categories = new ArrayList<>();
        for (int i = 0; i < count; i++) categories.add("Category " + i);
        List<ChartSeries> series = new ArrayList<>();
        for (int s = 0; s < seriesCount; s++) {
            List<Double> values = new ArrayList<>();
            for (int i = 0; i < count; i++) values.add(Math.sin(i * .07 + s) * 100 + s * 20);
            series.add(new ChartSeries("Series " + s, values));
        }
        return new CategoricalData(categories, series);
    }

    private static void consume(String html) {
        consumed ^= html.hashCode();
    }

    private static int count(String html, String token) {
        int total = 0;
        for (int index = 0; (index = html.indexOf(token, index)) >= 0; index += token.length()) total++;
        return total;
    }

    private record Workload(String name, Component chart) {}
}
