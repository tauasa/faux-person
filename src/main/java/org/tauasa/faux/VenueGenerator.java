package org.tauasa.faux;

import java.net.IDN;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.stream.Stream;

import org.tauasa.faux.model.Venue;

/**
 * Generates random {@link Venue}s from the bundled venues: about 18,000 in the
 * Americas, Europe and Asia, drawn alike.
 *
 * <p>By default each venue is marked, as {@link CompanyGenerator} marks a
 * company: its name ends with {@code " [faux]"} and its website is under the
 * reserved {@code .example} ({@code Madison Square Garden [faux]},
 * {@code https://msg.example}). {@link Builder#realVenues(boolean)} gives the
 * venue as it is. Each venue is drawn uniformly, so the same one can come up
 * more than once. The same seed and settings always give the same venues. A
 * generator is not thread-safe: give each thread its own with {@link #split()}.
 *
 * <pre>{@code
 * VenueGenerator gen = VenueGenerator.builder().seed(42).build();
 * Venue v = gen.next();
 * }</pre>
 *
 * @since 0.10.0
 */
public final class VenueGenerator {

    private final long seed;
    private final SplittableRandom random;
    private final List<Venue> venues;
    private final boolean realVenues;

    private VenueGenerator(long seed, SplittableRandom random, List<Venue> venues, boolean realVenues) {
        this.seed = seed;
        this.random = random;
        this.venues = venues;
        this.realVenues = realVenues;
    }

    /**
     * Starts a builder with the defaults: a random seed, the bundled data, and
     * venues marked as not real.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * The seed this generator started from. Pass it back to
     * {@link Builder#seed(long)} to get the same venues again.
     *
     * @return the seed
     */
    public long seed() {
        return seed;
    }

    /**
     * Generates the next venue.
     *
     * @return a venue from the list, marked unless {@code realVenues} is on
     */
    public Venue next() {
        return mark(venues.get(random.nextInt(venues.size())), realVenues);
    }

    /**
     * Generates the next {@code count} venues.
     *
     * @param count how many, zero or more
     * @return a new mutable list of venues
     * @throws IllegalArgumentException if {@code count} is negative
     */
    public List<Venue> next(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be zero or more: " + count);
        }
        List<Venue> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(next());
        }
        return out;
    }

    /**
     * An infinite, sequential stream of venues. Limit it, and don't call
     * {@code parallel()} on it: use {@link #split()} for parallel work.
     *
     * @return a stream drawing from this generator
     */
    public Stream<Venue> stream() {
        return Stream.generate(this::next);
    }

    /**
     * Every venue once, in the data's order: purpose-built event venues first,
     * then theatres, each group by how well known its venues are. Marked unless
     * {@code realVenues} is on, as {@link #next()} marks them. It draws nothing,
     * so the venues {@link #next()} makes afterwards are the same as without it.
     *
     * @return an unmodifiable list of every venue
     */
    public List<Venue> all() {
        return venues.stream().map(v -> mark(v, realVenues)).toList();
    }

    /**
     * A new generator with the same settings and its own reproducible
     * sequence, for another thread. Splitting draws from this generator, so it
     * changes the venues this one makes afterwards.
     *
     * @return the new generator
     */
    public VenueGenerator split() {
        return new VenueGenerator(seed, random.split(), venues, realVenues);
    }

    /**
     * A list of random venues, marked, with a random seed.
     *
     * @param howMany how many, zero or more
     * @return a new mutable list of venues
     * @throws IllegalArgumentException if {@code howMany} is negative
     */
    public static List<Venue> generateListOfRandomVenues(int howMany) {
        return builder().build().next(howMany);
    }

    /** The venue as it is when {@code real}, else marked: {@code " [faux]"} and a {@code .example} website. */
    private static Venue mark(Venue v, boolean real) {
        return real ? v : new Venue(v.name() + " [faux]", v.kind(), v.description(), v.address(), v.latitude(),
                v.longitude(), exampleWebsite(v.website()), v.capacity());
    }

    /**
     * The website moved under the reserved {@code .example} top-level domain
     * (RFC 2606), so a link to it can never reach the real venue: the first
     * label of its host, less any {@code www.}, and {@code .example}, with no
     * path. {@code https://www.msg.com/madison-square-garden/} becomes
     * {@code https://msg.example}. An empty website stays empty, and one with
     * no host to read becomes {@code https://venue.example}.
     */
    static String exampleWebsite(String website) {
        if (website.isEmpty()) {
            return "";
        }
        String host = null;
        try {
            host = URI.create(website.strip()).getHost();
        } catch (IllegalArgumentException e) {
            // Not a URI java.net reads, such as one with an unencoded space: fall back below.
        }
        if (host == null) {
            // A host java.net.URI won't parse, such as one in Cyrillic: the text between "//" and the next "/".
            int start = website.indexOf("//");
            String rest = start < 0 ? website : website.substring(start + 2);
            int end = rest.indexOf('/');
            host = end < 0 ? rest : rest.substring(0, end);
        }
        host = IDN.toUnicode(host.toLowerCase(Locale.ROOT));
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        int dot = host.indexOf('.');
        String label = dot < 0 ? host : host.substring(0, dot);
        return "https://" + (label.isBlank() ? "venue" : label) + ".example";
    }

    /** Settings for a {@link VenueGenerator}. */
    public static final class Builder {
        private Long seed;
        private Path dataDirectory;
        private boolean realVenues;

        private Builder() {
        }

        /**
         * Fixes the seed, so the sequence of venues can be replayed.
         *
         * @param seed any value
         * @return this builder
         */
        public Builder seed(long seed) {
            this.seed = seed;
            return this;
        }

        /**
         * A folder of your own data files. Its {@code venues.txt}, if it has
         * one, replaces the bundled list, as
         * {@link PersonGenerator.Builder#dataDirectory(Path)} reads it.
         *
         * @param dir a folder, or {@code null} for the bundled data only
         * @return this builder
         */
        public Builder dataDirectory(Path dir) {
            this.dataDirectory = dir;
            return this;
        }

        /**
         * Whether venues come as they are. By default ({@code false}) each name
         * ends with {@code " [faux]"} and each website is under the reserved
         * {@code .example}. With {@code true} the venue has its real name and
         * website. Either way the same seed gives the same venues.
         *
         * @param real {@code true} for real venue names and websites
         * @return this builder
         */
        public Builder realVenues(boolean real) {
            this.realVenues = real;
            return this;
        }

        /**
         * Builds the generator.
         *
         * @return a new generator
         * @throws IllegalArgumentException if the data directory isn't a folder,
         *         or it holds a {@code .txt} file whose name isn't a data file's
         * @throws IllegalStateException    if a data file in the data directory is
         *         empty or has a bad line; the message names the file and line
         */
        public VenueGenerator build() {
            long s = seed != null ? seed : new SplittableRandom().nextLong();
            DataSet data = dataDirectory == null ? DataSet.get() : DataSet.load(dataDirectory);
            return new VenueGenerator(s, new SplittableRandom(s), data.venues(), realVenues);
        }
    }
}
