package util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GenericUtilsTest {

    @Test
    void pairHoldsTwoDifferentTypes() {
        Pair<String, Integer> p = new Pair<>("Total notes", 10);     // diamond operator
        assertEquals("Total notes", p.getFirst());
        assertEquals(10, p.getSecond());
    }

    @Test
    void sortByValueDescKeepsTopNWithTieBreakByKey() {
        Map<String, Long> m = Map.of("b", 2L, "a", 2L, "c", 5L, "d", 1L);
        assertEquals(List.of("c", "a", "b"), List.copyOf(GenericUtils.sortByValueDesc(m, 3).keySet()));
    }

    @Test
    void maxOfUsesBoundedType() {
        assertEquals(Optional.of(9), GenericUtils.maxOf(List.of(3, 9, 4)));
        assertEquals(Optional.of("pear"), GenericUtils.maxOf(List.of("apple", "pear")));
        assertTrue(GenericUtils.maxOf(new ArrayList<Integer>()).isEmpty());
    }

    @Test
    void upperBoundedWildcardReadsSubtypes() {
        List<Integer> ints = List.of(1, 2, 3);
        List<Number> firstTwo = GenericUtils.firstN(ints, 2);       // List<Integer> accepted as List<? extends Number>
        assertEquals(2, firstTwo.size());
        assertEquals(6.0, GenericUtils.sum(ints));
        assertEquals(1.5, GenericUtils.sum(List.of(0.5, 1.0)));
        assertEquals(3, GenericUtils.firstN(ints, 99).size());
    }

    @Test
    void lowerBoundedWildcardWritesIntoSupertypeList() {
        List<Number> target = new ArrayList<>();
        GenericUtils.<Integer>copyInto(target, List.of(1, 2));      // List<Number> accepted as List<? super Integer>
        assertEquals(2, target.size());
    }
}
