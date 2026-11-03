package io.mindspice.simplypages.charts;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class ChartValidation {
    private ChartValidation() {
    }

    static String requireText(String value, String name) {
        return Objects.requireNonNull(value, name + " cannot be null");
    }

    static double finite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
        return value;
    }

    static List<Double> finiteValues(List<Double> values, String name) {
        Objects.requireNonNull(values, name + " cannot be null");
        List<Double> copy = new ArrayList<>(values.size());
        for (int i = 0; i < values.size(); i++) {
            Double value = Objects.requireNonNull(values.get(i), name + "[" + i + "] cannot be null");
            copy.add(finite(value, name + "[" + i + "]"));
        }
        return List.copyOf(copy);
    }

    static <T> List<T> copyList(List<T> values, String name) {
        Objects.requireNonNull(values, name + " cannot be null");
        return List.copyOf(values);
    }
}
