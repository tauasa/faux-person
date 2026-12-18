package org.tauasa.faux.model;

import java.util.Objects;

/**
 * A place that holds events: a convention center, an arena, a concert hall, a
 * theatre and so on, in the Americas, Europe or Asia. The generator draws real
 * venues and, by default, marks them as it marks a {@link Company}: the name
 * ends with {@code " [faux]"} and the website is under the reserved
 * {@code .example} ({@code "Madison Square Garden [faux]"},
 * {@code "https://msg.example"}).
 *
 * <p>Where the data has no value for a text field, it's empty, never
 * {@code null}. A venue in Asia without an English name has its name in its
 * own language ({@code "みやぎ産業交流センター"}).
 *
 * @param name        venue name, for example {@code "Madison Square Garden"}
 * @param kind        what sort of venue, for example {@code "convention center"},
 *                    {@code "arena"} or {@code "theatre"}
 * @param description a short English description, for example
 *                    {@code "multi-purpose arena in New York City"}, or empty
 * @param address     where it is: its street where the data has one, its city, its
 *                    state in the US and its country
 * @param latitude    degrees north, -90 to 90
 * @param longitude   degrees east, -180 to 180
 * @param website     its website, for example {@code "https://www.msg.com"}, or empty
 * @param capacity    how many people it holds, or 0 where the data doesn't say
 */
public record Venue(String name, String kind, String description, Address address, double latitude,
        double longitude, String website, int capacity) {

    /**
     * Rejects {@code null} fields and values out of range.
     *
     * @param name        venue name
     * @param kind        what sort of venue
     * @param description a short description, or empty
     * @param address     where it is
     * @param latitude    degrees north, -90 to 90
     * @param longitude   degrees east, -180 to 180
     * @param website     its website, or empty
     * @param capacity    how many people it holds, or 0 where unknown
     * @throws NullPointerException     if a text field or the address is {@code null}
     * @throws IllegalArgumentException if a coordinate is out of range or the capacity is negative
     */
    public Venue {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(address, "address");
        Objects.requireNonNull(website, "website");
        if (!(latitude >= -90 && latitude <= 90)) {
            throw new IllegalArgumentException("latitude must be from -90 to 90: " + latitude);
        }
        if (!(longitude >= -180 && longitude <= 180)) {
            throw new IllegalArgumentException("longitude must be from -180 to 180: " + longitude);
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be zero or more: " + capacity);
        }
    }
}
