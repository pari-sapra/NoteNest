package util;

import model.Displayable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Reusable generic helper methods (generic methods, bounded types, wildcards). */
public final class GenericUtils {

    private GenericUtils() { }

    /** Sort a map by value (descending), ties by key, keep only the first 'limit' entries. */
    public static <K extends Comparable<K>, V extends Comparable<V>>
    LinkedHashMap<K, V> sortByValueDesc(Map<K, V> map, int limit) {
        return map.entrySet().stream()
                .sorted(Map.Entry.<K, V>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.<K, V>comparingByKey()))
                .limit(limit)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));
    }

    /** Upper-bounded wildcard: reads from any list of T or its subtypes. */
    public static <T> List<T> firstN(List<? extends T> list, int n) {
        return new ArrayList<>(list.subList(0, Math.min(n, list.size())));
    }

    /** Lower-bounded wildcard: writes into a list of T or its supertypes. */
    public static <T> void copyInto(List<? super T> destination, List<? extends T> source) {
        destination.addAll(source);
    }

    /** Bounded type parameter: T must be Comparable. */
    public static <T extends Comparable<? super T>> Optional<T> maxOf(Collection<? extends T> items) {
        T best = null;
        for (T item : items) {
            if (best == null || item.compareTo(best) > 0) {
                best = item;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Wildcard with Number: works for List<Integer>, List<Long>, List<Double> ... */
    public static double sum(Collection<? extends Number> numbers) {
        double total = 0;
        for (Number n : numbers) {
            total += n.doubleValue();
        }
        return total;
    }

    /** Prints short labels of any list of Displayable objects (Note, Category, Tag ...). */
    public static void printAll(List<? extends Displayable> items) {
        for (Displayable d : items) {
            System.out.println("   " + d.toDisplayString());
        }
    }
}
