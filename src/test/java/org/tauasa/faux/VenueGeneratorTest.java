package org.tauasa.faux;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tauasa.faux.model.Address;
import org.tauasa.faux.model.Venue;

class VenueGeneratorTest {

    private static final List<Venue> VENUES = DataSet.get().venues();

    private static Venue marked(Venue v) {
        return new Venue(v.name() + " [faux]", v.kind(), v.description(), v.address(), v.latitude(), v.longitude(),
                VenueGenerator.exampleWebsite(v.website()), v.capacity());
    }

    @Test
    void sameSeedGivesSameVenues() {
        assertEquals(VenueGenerator.builder().seed(42).build().next(1000),
                VenueGenerator.builder().seed(42).build().next(1000));
        assertNotEquals(VenueGenerator.builder().seed(1).build().next(20),
                VenueGenerator.builder().seed(2).build().next(20));
        VenueGenerator random = VenueGenerator.builder().build();
        List<Venue> first = random.next(5);
        assertEquals(first, VenueGenerator.builder().seed(random.seed()).build().next(5));
    }

    @Test
    void realVenuesChangesOnlyTheMarks() {
        Set<Venue> real = Set.copyOf(VENUES);
        List<Venue> asIs = VenueGenerator.builder().seed(7).realVenues(true).build().next(500);
        List<Venue> marks = VenueGenerator.builder().seed(7).build().next(500);
        for (int i = 0; i < asIs.size(); i++) {
            Venue r = asIs.get(i);
            assertTrue(real.contains(r), r.toString());
            assertEquals(marked(r), marks.get(i));
            assertTrue(marks.get(i).name().endsWith(" [faux]"), marks.get(i).toString());
            String site = marks.get(i).website();
            assertTrue(site.isEmpty() || site.matches("https://[^/.]+\\.example"), site);
        }
    }

    @Test
    void aWebsiteIsMarkedByItsFirstLabelWithoutWww() {
        assertEquals("https://msg.example", VenueGenerator.exampleWebsite("https://www.msg.com/madison-square-garden/"));
        assertEquals("https://grandpalais.example", VenueGenerator.exampleWebsite("https://www.grandpalais.fr"));
        assertEquals("https://halastulecia.example", VenueGenerator.exampleWebsite("http://www.halastulecia.pl/"));
        assertEquals("https://гардт.example", VenueGenerator.exampleWebsite("http://гардт.рф/"));
        assertEquals("https://müller.example", VenueGenerator.exampleWebsite("http://xn--mller-kva.de/"));
        assertEquals("https://venue.example", VenueGenerator.exampleWebsite("https://"));
        assertEquals("", VenueGenerator.exampleWebsite(""));
    }

    @Test
    void splitIsReproducibleAndDiffersFromTheParent() {
        VenueGenerator a = VenueGenerator.builder().seed(9).build();
        VenueGenerator b = VenueGenerator.builder().seed(9).build();
        VenueGenerator sa = a.split();
        assertEquals(sa.next(50), b.split().next(50));
        assertNotEquals(sa.next(50), a.next(50));
    }

    @Test
    void dataDirectoryReplacesTheVenueFile(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("venues.txt"), """
                # name|kind|street|city|state|postalCode|country|latitude|longitude|website|capacity|description; test; built 2026-12-17
                Acme Hall|convention center|1 Main St|Springfield|IL|62701|US|39.8|-89.6|https://www.acme.test/x|5000|a hall
                Salle Beta|theatre||Lyon|||FR|45.76|4.83|||
                """);
        Set<Venue> seen = Set.copyOf(VenueGenerator.builder().seed(4).dataDirectory(dir).build().next(40));
        assertEquals(Set.of(
                new Venue("Acme Hall [faux]", "convention center", "a hall",
                        new Address("1 Main St", "Springfield", "IL", "62701", "US"), 39.8, -89.6,
                        "https://acme.example", 5000),
                new Venue("Salle Beta [faux]", "theatre", "", new Address("", "Lyon", "", "", "FR"), 45.76, 4.83,
                        "", 0)), seen);
    }

    @Test
    void aBadVenueLineIsReportedWithItsFileAndLine(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("venues.txt"), "# header\nAcme Hall|arena||Springfield||62701|USA|1|2|||\n");
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> VenueGenerator.builder().dataDirectory(dir).build());
        assertTrue(e.getMessage().contains("venues.txt:2"), e.getMessage());
        Files.writeString(dir.resolve("venues.txt"), "Acme Hall|arena||Springfield|||US|95|2|||\n");
        e = assertThrows(IllegalStateException.class, () -> VenueGenerator.builder().dataDirectory(dir).build());
        assertTrue(e.getMessage().contains("latitude"), e.getMessage());
        Files.writeString(dir.resolve("venues.txt"), "Acme Hall|arena||Springfield|||US|1|2||many|\n");
        assertThrows(IllegalStateException.class, () -> VenueGenerator.builder().dataDirectory(dir).build());
    }

    @Test
    void countsAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> VenueGenerator.builder().build().next(-1));
        assertEquals(25, VenueGenerator.generateListOfRandomVenues(25).size());
        assertEquals(10, VenueGenerator.builder().build().stream().limit(10).count());
    }

    @Test
    void allGivesEveryVenueOnceInTheDataOrder() {
        List<Venue> real = VenueGenerator.builder().realVenues(true).build().all();
        assertEquals(VENUES, real);
        assertEquals(real.size(), Set.copyOf(real).size(), "no two are equal");
        assertThrows(UnsupportedOperationException.class, () -> real.add(real.get(0)));
        List<Venue> marks = VenueGenerator.builder().build().all();
        for (int i = 0; i < marks.size(); i++) {
            assertEquals(marked(VENUES.get(i)), marks.get(i));
        }
    }

    @Test
    void allDrawsNothing() {
        VenueGenerator gen = VenueGenerator.builder().seed(42).build();
        gen.all();
        assertEquals(VenueGenerator.builder().seed(42).build().next(100), gen.next(100));
    }
}
