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
    // Custom id for which all instances have the same hash code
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

    // Equal to PlainId with same value, like a proxy would be
    static class PlainIdProxy extends PlainId
    {
        PlainIdProxy(int value) { super(value); }
    }

    // Comparable, but in a way that must not be relied on
    static class FailingId extends PlainId implements Comparable<FailingId>
    {
        FailingId(int value) { super(value); }

        @Override
        public int compareTo(FailingId o) {
            throw new IllegalStateException("Should not get called");
        }
    }

    // Ordering has to be transitive across id classes, or HashMap loses entries
    @Test
    public void mixedIdClassesWithSameHashCode()
    {
        for (int seed = 0; seed < 50; ++seed) {
            List<IdKey> keys = new ArrayList<>();
            for (int i = 1; i <= 100; ++i) {
                keys.add(_key(_collidingLong(i)));
                keys.add(_key(new UUID(i, i)));
                keys.add(_key(new PlainId(i)));
            }
            Collections.shuffle(keys, new Random(seed));
            _verifyAllFound(keys);
        }
    }

    @Test
    public void equalIdsOfDifferentClasses()
    {
        Map<IdKey, Object> map = new HashMap<>();
        for (int i = 0; i < 100; ++i) {
            map.put(_key(new PlainId(i)), i);
        }
        for (int i = 0; i < 100; ++i) {
            assertEquals(i, map.get(_key(new PlainIdProxy(i))));
        }
    }

    @Test
    public void customComparableNotCalled()
    {
        List<IdKey> keys = new ArrayList<>();
        for (int i = 0; i < 100; ++i) {
            keys.add(_key(new FailingId(i)));
        }
        _verifyAllFound(keys);
        assertEquals(0, _key(new FailingId(1)).compareTo(_key(new FailingId(2))));
    }

    @Test
    public void ordering()
    {
        assertEquals(0, _key("a").compareTo(_key("a")));

        // By value, for well-known id types
        _verifyLess(_key("a"), _key("b"));
        _verifyLess(_key(2L), _key(10L));
        _verifyLess(_key(2), _key(10));
        _verifyLess(_key(new UUID(0L, 1L)), _key(new UUID(0L, 2L)));

        // Otherwise by type of id: custom types last
        _verifyLess(_key("b"), _key(1L));
        _verifyLess(_key(2L), _key(1));
        _verifyLess(_key(2), _key(new UUID(0L, 1L)));
        _verifyLess(_key(new UUID(0L, 1L)), _key(new PlainId(0)));

        // and with same id, by type, then scope (null first)
        _verifyLess(new IdKey(Integer.class, null, "a"), new IdKey(String.class, null, "a"));
        _verifyLess(new IdKey(String.class, null, "a"), new IdKey(String.class, Integer.class, "a"));
        _verifyLess(new IdKey(String.class, Integer.class, "a"), new IdKey(String.class, Long.class, "a"));
    }

    // Different values, all with hash code of 0
    private static long _collidingLong(int i) {
        return ((long) i << 32) | i;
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
