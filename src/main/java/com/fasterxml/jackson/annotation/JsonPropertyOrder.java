package com.fasterxml.jackson.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation that can be used to define ordering (possibly partial) to use
 * when serializing object properties. Properties named in {@link #value()}
 * are serialized first, in the listed order. This takes precedence over
 * implicit ordering, including Jackson Databind's default of placing
 * Creator properties before other properties.
 *<p>
 * Examples:
 *<pre>
 *  // ensure that "id" and "name" are output before other properties
 *  &#64;JsonPropertyOrder({ "id", "name" })
 *  // request alphabetical ordering for properties without an explicit order
 *  &#64;JsonPropertyOrder(alphabetic=true)
 *</pre>
 *<p>
 * This annotation may or may not have effect on deserialization: for basic JSON
 * handling there is no effect, but for other supported data types (or structural
 * conventions) there may be.
 *<p>
 * NOTE: annotation is allowed for properties, starting with 2.4, mostly to support
 * alphabetic ordering of {@link java.util.Map} entries.
 */
@Target({ElementType.ANNOTATION_TYPE, ElementType.TYPE,
    ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotation
public @interface JsonPropertyOrder
{
    /**
     * Order in which properties of annotated object are to be serialized in.
     */
    public String[] value() default { };

    /**
     * Whether to request alphabetical ordering for properties without
     * explicit ordering. Other ordering rules can take precedence.
     * For example, with Jackson Databind's
     * {@code MapperFeature.SORT_CREATOR_PROPERTIES_FIRST} enabled,
     * Creator properties come before other properties. In Databind 3.x,
     * those Creator properties follow the Creator's parameter order.
     * Disable that feature to allow alphabetical ordering across both
     * groups. Properties named in {@link #value()} still come first.
     */
    public boolean alphabetic() default false;
}
