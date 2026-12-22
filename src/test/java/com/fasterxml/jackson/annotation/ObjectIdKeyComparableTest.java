package com.fasterxml.jackson.annotation;

import java.util.*;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.ObjectIdGenerator.IdKey;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for ordering of {@link IdKey}, used by {@link HashMap} for keys
 * with the same hash code.
 */
public class ObjectIdKeyComparableTest
{
    // Id for which all instances have the same hash code; counts equals() calls
    static class CountingId implements Comparable<CountingId>
    {
        final int value;
        final int[] equalsCalls;

        CountingId(int value, int[] equalsCalls) {
            this.value = value;
            this.equalsCalls = equalsCalls;
        }

        @Override
        public int hashCode() { return 0; }

        @Override
        public boolean equals(Object o) {
            ++equalsCalls[0];
            return (o instanceof CountingId) && ((CountingId) o).value == value;
        }

        @Override
        public int compareTo(CountingId o) { return Integer.compare(value, o.value); }
    }

    // Comparable, but not to itself
    static class OddId implements Comparable<String>
    {
        final int value;

        OddId(int value) { this.value = value; }

        @Override
        public int hashCode() { return 0; }

        @Override
        public boolean equals(Object o) {
            return (o instanceof OddId) && ((OddId) o).value == value;
        }

        @Override
        public int compareTo(String o) { return 0; }
    }

    static class PlainId
    {
        final int value;

        PlainId(int value) { this.value = value; }

        @Override
        public int hashCode() { return 0; }

        @Override
        public boolean equals(Object o) {
            return (o instanceof PlainId) && ((PlainId) o).value == value;
        }
    }

    @Test
    public void sameHashCodeResolvedWithoutFullScan()
    {
        final int count = 2000;
        final int[] equalsCalls = new int[1];
        SimpleObjectIdResolver resolver = new SimpleObjectIdResolver();
        for (int i = 0; i < count; ++i) {
            resolver.bindItem(_key(new CountingId(i, equalsCalls)), i);
        }
        for (int i = 0; i < count; ++i) {
            assertEquals(i, resolver.resolveId(_key(new CountingId(i, equalsCalls))));
        }
        // Scanning all would take millions of calls; ordered lookup around 100k
        assertTrue(equalsCalls[0] < 500_000, "equals() calls: " + equalsCalls[0]);
    }

    // Ordering has to be transitive across id classes, or HashMap loses entries
    @Test
    public void mixedIdClassesWithSameHashCode()
    {
        final int[] equalsCalls = new int[1];
        for (int seed = 0; seed < 50; ++seed) {
            List<IdKey> keys = new ArrayList<>();
            for (int i = 1; i <= 100; ++i) {
                long l = ((long) i << 32) | i;
                keys.add(_key(l));
                keys.add(_key(new UUID(i, i)));
                keys.add(_key(new CountingId(i, equalsCalls)));
                keys.add(_key(new OddId(i)));
                keys.add(_key(new PlainId(i)));
            }
            Collections.shuffle(keys, new Random(seed));
            _verifyAllFound(keys);
        }
    }

    @Test
    public void idsNotComparableToThemselves()
    {
        List<IdKey> keys = new ArrayList<>();
        for (int i = 0; i < 100; ++i) {
            keys.add(_key(new OddId(i)));
            keys.add(_key(new PlainId(i)));
        }
        _verifyAllFound(keys);
        assertEquals(0, _key(new OddId(1)).compareTo(_key(new OddId(2))));
    }

    @Test
    public void ordering()
    {
        assertEquals(0, _key("a").compareTo(_key("a")));
        _verifyLess(_key("a"), _key("b"));
        _verifyLess(_key(2L), _key(10L));
        // By class name of id: java.lang.Long < java.lang.String
        _verifyLess(_key(2L), _key("1"));
        // and with same id, by type, then scope (null first)
        _verifyLess(new IdKey(Integer.class, null, "a"), new IdKey(String.class, null, "a"));
        _verifyLess(new IdKey(String.class, null, "a"), new IdKey(String.class, Integer.class, "a"));
        _verifyLess(new IdKey(String.class, Integer.class, "a"), new IdKey(String.class, Long.class, "a"));
    }

    private static IdKey _key(Object id) {
        return new IdKey(String.class, null, id);
    }

    private static void _verifyLess(IdKey a, IdKey b) {
        assertTrue(a.compareTo(b) < 0);
        assertTrue(b.compareTo(a) > 0);
    }

    private static void _verifyAllFound(List<IdKey> keys) {
        Map<IdKey, Object> map = new HashMap<>();
        for (IdKey key : keys) {
            assertNull(map.put(key, key));
        }
        assertEquals(keys.size(), map.size());
        for (IdKey key : keys) {
            assertSame(key, map.get(key));
        }
    }
}
