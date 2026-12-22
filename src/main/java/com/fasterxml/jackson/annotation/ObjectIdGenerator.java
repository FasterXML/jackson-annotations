package com.fasterxml.jackson.annotation;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Objects;
import java.util.UUID;

/**
 * Definition of API used for constructing Object Identifiers
 * (as annotated using {@link JsonIdentityInfo}).
 * Also defines factory methods used for creating instances
 * for serialization, deserialization.
 *
 * @param <T> Type of Object Identifiers produced.
 */
@SuppressWarnings("serial")
public abstract class ObjectIdGenerator<T>
    implements java.io.Serializable
{
    /*
    /**********************************************************
    /* Accessors
    /**********************************************************
     */

    public abstract Class<?> getScope();

    /**
     * Method called to check whether this generator instance can
     * be used for Object Ids of specific generator type and
     * scope; determination is based by passing a configured
     * "blueprint" (prototype) instance; from which the actual
     * instances are created (using {@link #newForSerialization}).
     *
     * @return True if this instance can be used as-is; false if not
     */
    public abstract boolean canUseFor(ObjectIdGenerator<?> gen);

    /**
     * Accessor that needs to be overridden to return <code>true</code>
     * if the Object Id may be serialized as JSON Object; used by, for example,
     * JSOG handling.
     * The reason accessor is needed is that handling such Object Ids is
     * more complex and may incur additional buffering or performance overhead,
     * avoiding of which makes sense for common case of scalar object ids
     * (or native object ids some formats support).
     *<p>
     * Default implementation returns <code>false</code>, so needs to be overridden
     * by Object-producing generators.
     *
     * @since 2.5
     */
    public boolean maySerializeAsObject() {
        return false;
    }

    /**
     * Accessor that may be called (after verifying (via {@link #maySerializeAsObject()})
     * whether given name
     *
     * @param name Name of property to check
     * @param parser Parser that points to property name, in case generator needs
     *    further verification (note: untyped, because <code>JsonParser</code> is defined
     *    in `jackson-core`, and this package does not depend on it).
     *
     * @since 2.5
     */
    public boolean isValidReferencePropertyName(String name, Object parser) {
        return false;
    }

    /*
    /**********************************************************
    /* Factory methods
    /**********************************************************
     */

    /**
     * Factory method to create a blueprint instance for specified
     * scope. Generators that do not use scope may return 'this'.
     */
    public abstract ObjectIdGenerator<T> forScope(Class<?> scope);

    /**
     * Factory method called to create a new instance to use for
     * serialization: needed since generators may have state
     * (next id to produce).
     *<p>
     * Note that actual type of 'context' is
     * <code>SerializerProvider</code> (2.x) / <code>SerializationContext</code> (3.x),
     * but can not be declared here as type itself (as well as call
     * to this object) comes from databind package.
     *
     * @param context Serialization context object used (of type
     *    <code>SerializerProvider</code> (2.x) / <code>SerializationContext</code> (3.x));
     *    may be needed by more complex generators to access contextual
     *    information such as configuration.
     */
    public abstract ObjectIdGenerator<T> newForSerialization(Object context);

    /**
     * Method for constructing key to use for ObjectId-to-POJO maps.
     */
    public abstract IdKey key(Object key);

    /*
    /**********************************************************
    /* Methods for serialization
    /**********************************************************
     */

    /**
     * Method used for generating a new Object Identifier to serialize
     * for given POJO.
     *
     * @param forPojo POJO for which identifier is needed
     *
     * @return Object Identifier to use.
     */
    public abstract T generateId(Object forPojo);

    /*
    /**********************************************************
    /* Helper classes
    /**********************************************************
     */

    /**
     * Simple key class that can be used as a key for
     * ObjectId-to-POJO mappings, when multiple ObjectId types
     * and scopes are used.
     *<p>
     * Since 2.24 implements {@link Comparable}, to let {@link java.util.HashMap}
     * order keys that have the same hash code: see {@link #compareTo}.
     */
    public final static class IdKey
        implements java.io.Serializable, Comparable<IdKey>
    {
        private static final long serialVersionUID = 1L;

        /**
         * Type of {@link ObjectIdGenerator} used for generating Object Id
         */
        public final Class<?> type;

        /**
         * Scope of the Object Id (may be null, to denote global)
         */
        public final Class<?> scope;

        /**
         * Object for which Object Id was generated: can NOT be null.
         */
        public final Object key;

        private final int hashCode;

        public IdKey(Class<?> type, Class<?> scope, Object key) {
            this.type = Objects.requireNonNull(type, "Type must not be null");
            // Scope can be null
            this.scope = scope;
            this.key = Objects.requireNonNull(key, "Key must not be null");

            hashCode = Objects.hashCode(key) + Objects.hashCode(type.getName())
                ^ Objects.hashCode(scope);
        }

        @Override
        public int hashCode() { return hashCode; }

        @Override
        public boolean equals(Object o)
        {
            if (o == this) return true;
            if (o == null) return false;
            if (o.getClass() != getClass()) return false;
            IdKey other = (IdKey) o;
            return (other.key.equals(key)) && (other.type == type) && (other.scope == scope);
        }

        /**
         * Ordering meant for use by hash-based collections, for keys with the same
         * hash code: orders by class name of {@link #key}, then by {@link #key} itself
         * (if its class {@code C} implements {@code Comparable<C>}), and finally by names
         * of {@link #type} and {@link #scope}.
         *<p>
         * NOTE: not consistent with {@link #equals}: may return 0 for keys that are not
         * equal (for example, if {@link #key} is not {@link Comparable}), so keys should
         * not be used with sorted collections like {@link java.util.TreeMap}.
         *
         * @since 2.24
         */
        @Override
        public int compareTo(IdKey other)
        {
            if (other == this) return 0;
            final Class<?> keyClass = key.getClass();
            final Class<?> otherClass = other.key.getClass();
            int diff;

            if (keyClass == otherClass) {
                diff = _isSelfComparable(keyClass) ? _compare(key, other.key) : 0;
            } else {
                // Must not consider different classes "equal": would make ordering
                // non-transitive, and HashMap could then fail to find entries
                diff = keyClass.getName().compareTo(otherClass.getName());
            }
            if (diff == 0) {
                diff = _compareNames(type, other.type);
                if (diff == 0) {
                    diff = _compareNames(scope, other.scope);
                }
            }
            return diff;
        }

        @SuppressWarnings("unchecked")
        private static int _compare(Object key1, Object key2) {
            return ((Comparable<Object>) key1).compareTo(key2);
        }

        private static int _compareNames(Class<?> c1, Class<?> c2) {
            if (c1 == c2) return 0;
            if (c1 == null) return -1;
            if (c2 == null) return 1;
            return c1.getName().compareTo(c2.getName());
        }

        // Same check as what HashMap uses: class must be declared as comparable to
        // itself, not just to some other type (which could fail with ClassCastException)
        private static boolean _isSelfComparable(Class<?> cls)
        {
            // Common id types first, to avoid reflection
            if (cls == String.class || cls == Long.class || cls == UUID.class) {
                return true;
            }
            if (Comparable.class.isAssignableFrom(cls)) {
                for (Type t : cls.getGenericInterfaces()) {
                    if (t instanceof ParameterizedType) {
                        ParameterizedType pt = (ParameterizedType) t;
                        if (pt.getRawType() == Comparable.class
                                && pt.getActualTypeArguments()[0] == cls) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        @Override
        public String toString() {
            return String.format("[ObjectId: key=%s, type=%s, scope=%s]", key,
                    type.getName(),
                    (scope == null) ? "NONE" : scope.getName());
        }
    }
}
