package org.tauasa.faux;

import org.tauasa.faux.model.Address;
import org.tauasa.faux.model.Company;
import org.tauasa.faux.model.Gender;
import org.tauasa.faux.model.Person;
import org.tauasa.faux.model.Region;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PersonGeneratorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private static final Clock CLOCK = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private static final DataSet DATA = DataSet.get();

    private static PersonGenerator.Builder gen(long seed) {
        return PersonGenerator.builder().seed(seed).clock(CLOCK);
    }

    @Test
    void sameSeedGivesSamePeople() {
        assertEquals(gen(42).build().next(1000), gen(42).build().next(1000));
    }

    @Test
    void differentSeedsGiveDifferentPeople() {
        assertNotEquals(gen(1).build().next(20), gen(2).build().next(20));
    }

    @Test
    void seedIsReportedForReplay() {
        PersonGenerator random = PersonGenerator.builder().clock(CLOCK).build();
        List<Person> first = random.next(5);
        assertEquals(first, gen(random.seed()).build().next(5));
    }

    @Test
    void ageStaysInRangeAtBothEdges() {
        for (Person p : gen(7).ageRange(30, 30).build().next(2000)) {
            assertEquals(30, p.ageOn(TODAY), p.dateOfBirth().toString());
        }
        for (Person p : gen(8).ageRange(0, 120).build().next(2000)) {
            int age = p.ageOn(TODAY);
            assertTrue(age >= 0 && age <= 120, "age " + age);
        }
    }

    @Test
    void byDefaultEmployersAreMarkedAndEmailsAreUnderDotExample() {
        Set<Company> marked = DATA.companies.stream()
                .map(c -> new Company(c.name() + " [faux]", c.address(),
                        CompanyGenerator.exampleDomain(c.domain())))
                .collect(Collectors.toSet());
        Pattern shape = Pattern.compile("^[a-z0-9]+\\.[a-z0-9]+\\d{0,2}@[a-z0-9-]+\\.example$");
        for (Person p : gen(3).build().next(2000)) {
            String e = p.email();
            assertTrue(shape.matcher(e).matches(), e);
            assertTrue(marked.contains(p.employer()), p.employer().toString());
            assertTrue(e.endsWith("@" + p.employer().domain()), e);
        }
    }

    /** Every letter of a name reaches the email: accents come off, and the rest are spelled out. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "Władysław, wladyslaw", "Bronisław, bronislaw", "Bjørn, bjorn", "Lætitia, laetitia",
            "Aydın, aydin", "Guðmundur, gudmundur", "Anđela, andela", "Əliyev, aliyev", "Straße, strasse",
            "Þórunn, thorunn", "Œuvray, oeuvray", "José, jose", "Müller, muller", "Bat-Sheva, batsheva",
            "Ma'ayan, maayan", "O’Donnell, odonnell", "İlker, ilker", "'-', x"})
    void anEmailSpellsOutEveryLetterOfAName(String name, String local) {
        assertEquals(local, PersonGenerator.ascii(name));
    }

    /** No name in the bundled data loses a letter that has a usual ASCII spelling. */
    @Test
    void noBundledNameLosesALetterInItsEmail() {
        for (Person p : PersonGenerator.builder().seed(11L).build().next(20_000)) {
            String local = p.email().substring(0, p.email().indexOf('@')).replaceAll("\\d+$", "");
            String expected = PersonGenerator.ascii(p.firstName()) + "." + PersonGenerator.ascii(p.lastName());
            assertEquals(expected, local, p.toString());
            for (String part : new String[] {p.firstName(), p.lastName()}) {
                String letters = part.replaceAll("[\\s\\-'’.]", "");
                assertTrue(PersonGenerator.ascii(part).length() >= letters.codePointCount(0, letters.length()),
                        part + " became " + PersonGenerator.ascii(part));
            }
        }
    }

    /**
     * A person works for a company in their region's countries; a small region's
     * people in its nearby countries (Palestine: the Arab Middle East, Central
     * Africa: Africa); WESTERN's anywhere.
     */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(Region.class)
    void employersComeFromThePersonsRegion(Region r) {
        Set<String> own = DataSet.COUNTRIES.get(r);
        Set<String> near = DataSet.NEARBY.get(r);
        long ownCount = own == null ? 0 : DATA.companies.stream().filter(c -> own.contains(c.address().country())).count();
        Set<String> allowed = own == null ? null : ownCount >= DataSet.MIN_EMPLOYERS ? own : near;
        Set<String> seen = new java.util.HashSet<>();
        for (Person p : gen(21).region(r).realCompanies(true).build().next(400)) {
            seen.add(p.employer().address().country());
            if (allowed != null) {
                assertTrue(allowed.contains(p.employer().address().country()), r + ": " + p.employer());
            }
        }
        if (r == Region.WESTERN) {
            assertTrue(seen.size() > 20, "WESTERN should draw from every company: " + seen.size() + " countries");
        }
        // Nobody in Palestine works for an Israeli company.
        if (r == Region.PSE) {
            assertTrue(!seen.contains("IL"), seen.toString());
        }
    }

    /** An empty international file in a data directory leaves only the US companies. */
    @Test
    void anEmptyInternationalFileLeavesOnlyUsEmployers(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("intl_companies_domains.txt"), "# none\n");
        for (Person p : gen(22).region(Region.JPN).dataDirectory(dir).build().next(50)) {
            assertEquals("US", p.employer().address().country(), p.employer().toString());
        }
    }

    @Test
    void realCompaniesGivesTheRealEmployerAndDomain() {
        Set<Company> real = Set.copyOf(DATA.companies);
        Pattern shape = Pattern.compile("^[a-z0-9]+\\.[a-z0-9]+\\d{0,2}@[a-z0-9.-]+$");
        for (Person p : gen(3).realCompanies(true).build().next(2000)) {
            assertTrue(real.contains(p.employer()), p.employer().toString());
            assertTrue(shape.matcher(p.email()).matches(), p.email());
            assertTrue(p.email().endsWith("@" + p.employer().domain()), p.email());
        }
    }

    @Test
    void realCompaniesChangesOnlyTheEmployerAndEmail() {
        List<Person> marked = gen(7).build().next(500);
        List<Person> real = gen(7).realCompanies(true).build().next(500);
        for (int i = 0; i < marked.size(); i++) {
            Person m = marked.get(i), r = real.get(i);
            assertEquals(r.employer().name() + " [faux]", m.employer().name());
            assertEquals(r.email().substring(0, r.email().indexOf('@')), m.email().substring(0, m.email().indexOf('@')));
            assertEquals(new Person(r.name(), r.gender(), r.region(), r.dateOfBirth(),
                    m.email(), r.phone(), r.address(), m.employer(), r.jobTitle()), m);
        }
        // split() carries the setting.
        assertTrue(DATA.companies.contains(gen(7).realCompanies(true).build().split().next().employer()));
        assertTrue(gen(7).build().split().next().employer().name().endsWith(" [faux]"));
    }

    @Test
    void emailDomainsAreUniqueUnderDotExample() {
        // Dropping the suffix must not merge two employers into one email domain.
        assertEquals(DATA.companies.size(), DATA.companies.stream()
                .map(c -> CompanyGenerator.exampleDomain(c.domain())).distinct().count());
        assertEquals("costco.example", CompanyGenerator.exampleDomain("costco.com"));
        assertEquals("localhost.example", CompanyGenerator.exampleDomain("localhost"));
    }

    @Test
    void phoneIsInTheFictionalRange() {
        Pattern fictional = Pattern.compile("^\\([2-9]\\d{2}\\) 555-01\\d{2}$");
        for (Person p : gen(4).build().next(2000)) {
            assertTrue(fictional.matcher(p.phone()).matches(), p.phone());
            assertNotEquals("11", p.phone().substring(2, 4), p.phone());
        }
    }

    @Test
    void addressIsARealStreetLineWithAHouseNumber() {
        Set<String> lines = DATA.streets.stream()
                .map(s -> s.street() + "|" + s.city() + "|" + s.state() + "|" + s.postalCode())
                .collect(Collectors.toSet());
        int us = 0;
        for (Person p : gen(5).region(Region.WESTERN).build().next(2000)) {
            Address a = p.address();
            if (!a.country().equals("US")) {
                continue;
            }
            us++;
            String[] parts = a.street().split(" ", 2);
            int number = Integer.parseInt(parts[0]);
            assertTrue(number >= 1 && number <= 9999, a.street());
            assertTrue(lines.contains(parts[1] + "|" + a.city() + "|" + a.state() + "|" + a.postalCode()), a.toString());
        }
        assertTrue(us > 200, "WESTERN people with a US employer: " + us);
    }

    /**
     * A person lives in their employer's country, both ways: a US employer, a
     * US address; a French employer, a French one. Abroad the address is one of
     * that country's lines, with a house number when it has a street, and no
     * state.
     */
    @ParameterizedTest
    @EnumSource(Region.class)
    void peopleLiveInTheirEmployersCountry(Region r) {
        for (Person p : gen(23).region(r).build().next(300)) {
            Address home = p.address();
            String country = p.employer().address().country();
            assertEquals(country, home.country(), p.toString());
            if (country.equals("US")) {
                assertTrue(home.state().matches("[A-Z]{2}"), home.toString());
                continue;
            }
            assertEquals("", home.state(), home.toString());
            Set<String> lines = DATA.intlStreets(country).stream()
                    .map(s -> s.street() + "|" + s.city() + "|" + s.postalCode()).collect(Collectors.toSet());
            String street = home.street().replaceFirst("^\\d{1,3} | \\d{1,3}$", "");
            assertTrue(home.street().isEmpty() || !street.equals(home.street()), "a house number: " + home);
            assertTrue(lines.contains(street + "|" + home.city() + "|" + home.postalCode()), home.toString());
        }
    }

    /** With no streets for a country, a person there lives in their employer's headquarters city. */
    @Test
    void anEmptyStreetFileAbroadLeavesTheHeadquartersCity(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("intl_streets.txt"), "# none\n");
        for (Person p : gen(24).region(Region.FRA).dataDirectory(dir).build().next(50)) {
            Address hq = p.employer().address();
            assertEquals(new Address("", hq.city(), "", "", hq.country()), p.address(), p.toString());
        }
    }

    /** Where a person lives takes the same draws wherever it is, so the rest of each person is as before. */
    @Test
    void anEmptyStreetFileAbroadChangesOnlyAddresses(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("intl_streets.txt"), "# none\n");
        List<Person> with = gen(25).build().next(300);
        List<Person> without = gen(25).dataDirectory(dir).build().next(300);
        for (int i = 0; i < with.size(); i++) {
            Person a = with.get(i);
            Person b = without.get(i);
            assertEquals(a.name(), b.name());
            assertEquals(a.dateOfBirth(), b.dateOfBirth());
            assertEquals(a.email(), b.email());
            assertEquals(a.phone(), b.phone());
            assertEquals(a.employer(), b.employer());
        }
    }

    @ParameterizedTest
    @EnumSource(Region.class)
    void namesComeFromTheChosenRegionAndFitTheGender(Region region) {
        Set<String> female = names(region, 'F');
        Set<String> male = names(region, 'M');
        Set<String> surnames = DATA.surnames.get(region).stream()
                .flatMap(s -> java.util.stream.Stream.of(s.masculine(), s.feminine())).collect(Collectors.toSet());
        for (Person p : gen(6).region(region).genderWeights(1, 1, 0).build().next(1000)) {
            assertEquals(region, p.region());
            assertTrue(surnames.contains(p.lastName()), p.lastName());
            Set<String> fits = p.gender() == Gender.FEMALE ? female : male;
            assertTrue(fits.contains(p.firstName()), p.gender() + " " + p.firstName());
        }
    }

    @Test
    void womenGetTheFeminineSurnameForm() {
        Set<String> feminine = DATA.surnames.get(Region.RUS).stream()
                .map(DataSet.Surname::feminine).collect(Collectors.toSet());
        Set<String> masculineOnly = DATA.surnames.get(Region.RUS).stream()
                .filter(s -> !s.masculine().equals(s.feminine()))
                .map(DataSet.Surname::masculine).collect(Collectors.toSet());
        for (Person p : gen(9).region(Region.RUS).genderWeights(1, 0, 0).build().next(500)) {
            assertTrue(feminine.contains(p.lastName()), p.lastName());
            assertTrue(!masculineOnly.contains(p.lastName()), p.lastName());
        }
    }

    @Test
    void surnamesAreDrawnInProportionToTheirWeight() {
        var sn = DATA.surnames.get(Region.ROK);
        long total = sn.stream().mapToLong(DataSet.Surname::weight).sum();
        DataSet.Surname kim = sn.stream().filter(s -> s.masculine().equals("Kim")).findFirst().orElseThrow();
        double expected = (double) kim.weight() / total;
        int n = 20000;
        long kims = gen(14).region(Region.ROK).build().next(n).stream()
                .filter(p -> p.lastName().equals("Kim")).count();
        double seen = (double) kims / n;
        // Five standard deviations either side: this fails only if the weights are ignored.
        double sd = Math.sqrt(expected * (1 - expected) / n);
        assertTrue(Math.abs(seen - expected) < 5 * sd, "Kim: expected " + expected + ", saw " + seen);
        assertTrue(seen > 10.0 / sn.size(), "Kim should be far above a uniform 1/" + sn.size());
    }

    @Test
    void nonbinaryPeopleGetWomensAndMensNamesAboutEvenly() {
        // Wikidata has far more men, so a pick from every name would lean male.
        Set<String> women = names(Region.RUS, 'F');
        Set<String> men = names(Region.RUS, 'M');
        List<String> firsts = gen(16).region(Region.RUS).genderWeights(0, 0, 1).build().next(4000).stream()
                .map(Person::firstName).toList();
        long fromWomen = firsts.stream().filter(f -> women.contains(f) && !men.contains(f)).count();
        long fromMen = firsts.stream().filter(f -> men.contains(f) && !women.contains(f)).count();
        // U names sit in both lists; the rest split about evenly.
        double share = (double) fromWomen / (fromWomen + fromMen);
        assertTrue(share > 0.45 && share < 0.55, "share of women's names: " + share);
    }

    @Test
    void firstNamesAreDrawnInProportionToTheirWeight() {
        // Men draw from the M and U names, so Aleksandr's share is of those.
        var men = DATA.firstNames.get(Region.RUS).stream().filter(f -> f.gender() != 'F').toList();
        long total = men.stream().mapToLong(DataSet.FirstName::weight).sum();
        DataSet.FirstName top = men.stream().filter(f -> f.name().equals("Aleksandr")).findFirst().orElseThrow();
        double expected = (double) top.weight() / total;
        int n = 20000;
        long seenCount = gen(15).region(Region.RUS).genderWeights(0, 1, 0).build().next(n).stream()
                .filter(p -> p.firstName().equals("Aleksandr")).count();
        double seen = (double) seenCount / n;
        // Five standard deviations either side: this fails only if the weights are ignored.
        double sd = Math.sqrt(expected * (1 - expected) / n);
        assertTrue(Math.abs(seen - expected) < 5 * sd, "Aleksandr: expected " + expected + ", saw " + seen);
        assertTrue(seen > 10.0 / men.size(), "Aleksandr should be far above a uniform 1/" + men.size());
    }

    @Test
    void mixedRegionUsesEveryRegion() {
        Set<Region> seen = EnumSet.noneOf(Region.class);
        gen(10).build().next(300).forEach(p -> seen.add(p.region()));
        assertEquals(EnumSet.allOf(Region.class), seen);
    }

    @Test
    void genderWeightsAreHonoured() {
        assertTrue(gen(11).genderWeights(1, 0, 0).build().next(500).stream()
                .allMatch(p -> p.gender() == Gender.FEMALE));
        assertTrue(gen(12).genderWeights(0, 0, 1).build().next(500).stream()
                .allMatch(p -> p.gender() == Gender.NONBINARY));
    }

    @Test
    void splitIsReproducibleAndIndependent() {
        PersonGenerator a = gen(13).build();
        PersonGenerator b = gen(13).build();
        List<Person> fromA = a.split().next(50);
        assertEquals(fromA, b.split().next(50));
        assertNotEquals(fromA, gen(13).build().next(50));
    }

    @Test
    void invalidSettingsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> gen(1).ageRange(40, 30).build());
        assertThrows(IllegalArgumentException.class, () -> gen(1).ageRange(-1, 30).build());
        assertThrows(IllegalArgumentException.class, () -> gen(1).ageRange(18, 121).build());
        assertThrows(IllegalArgumentException.class, () -> gen(1).genderWeights(0, 0, 0).build());
        assertThrows(IllegalArgumentException.class, () -> gen(1).genderWeights(-1, 2, 0).build());
        assertThrows(IllegalArgumentException.class, () -> gen(1).build().next(-1));
    }

    private static Set<String> names(Region r, char gender) {
        return DATA.firstNames.get(r).stream()
                .filter(f -> f.gender() == gender || f.gender() == 'U')
                .map(DataSet.FirstName::name).collect(Collectors.toSet());
    }

    @Test
    void generateListOfRandomPeopleGivesTheCountAskedFor() {
        assertEquals(25, PersonGenerator.generateListOfRandomPeople(25).size());
        assertEquals(0, PersonGenerator.generateListOfRandomPeople(0).size());
        assertThrows(IllegalArgumentException.class, () -> PersonGenerator.generateListOfRandomPeople(-1));
    }

    @Test
    void generateListOfRandomPeopleKeepsToTheRegionGiven() {
        List<Person> people = PersonGenerator.generateListOfRandomPeople(50, Region.MEX);
        assertTrue(people.stream().allMatch(p -> p.region() == Region.MEX));
        // null means every region, as it does in the builder.
        Set<Region> mixed = PersonGenerator.generateListOfRandomPeople(500, null).stream()
                .map(Person::region).collect(Collectors.toSet());
        assertTrue(mixed.size() > 1, "null should mix regions: " + mixed);
    }

    @Test
    void americansHaveWesternNames() {
        List<Person> people = PersonGenerator.generateListOfRandomAmericans(40);
        assertEquals(40, people.size());
        assertTrue(people.stream().allMatch(p -> p.region() == Region.WESTERN));
    }

    /** Each region has exactly one generateListOfRandomX(int), and it keeps to that region. */
    @Test
    void everyRegionHasItsOwnConvenienceMethod() throws Exception {
        Map<Region, String> owner = new EnumMap<>(Region.class);
        for (Method m : PersonGenerator.class.getMethods()) {
            if (!Modifier.isStatic(m.getModifiers()) || !m.getName().startsWith("generateListOfRandom")
                    || m.getName().equals("generateListOfRandomPeople")
                    || m.getName().equals("generateListOfRandomPeopleFromAroundTheWorld")) {
                continue;
            }
            @SuppressWarnings("unchecked")
            List<Person> people = (List<Person>) m.invoke(null, 30);
            assertEquals(30, people.size(), m.getName());
            Set<Region> regions = people.stream().map(Person::region).collect(Collectors.toSet());
            assertEquals(1, regions.size(), m.getName() + " mixed regions: " + regions);
            Region r = regions.iterator().next();
            String before = owner.put(r, m.getName());
            assertEquals(null, before, r + " has two methods: " + before + " and " + m.getName());
        }
        assertEquals(EnumSet.allOf(Region.class), owner.keySet());
    }

    @Test
    void peopleFromAroundTheWorldComeInARandomCountWithinTheBounds() {
        Set<Integer> sizes = new java.util.HashSet<>();
        Set<Region> regions = EnumSet.noneOf(Region.class);
        for (int i = 0; i < 200; i++) {
            List<Person> people = PersonGenerator.generateListOfRandomPeopleFromAroundTheWorld(5, 15);
            assertTrue(people.size() >= 5 && people.size() <= 15, "size " + people.size());
            sizes.add(people.size());
            people.forEach(p -> regions.add(p.region()));
        }
        assertTrue(sizes.size() > 5, "the count should vary: " + sizes);
        assertTrue(regions.size() > 20, "people should come from many regions: " + regions);
        assertEquals(7, PersonGenerator.generateListOfRandomPeopleFromAroundTheWorld(7, 7).size());
        assertEquals(0, PersonGenerator.generateListOfRandomPeopleFromAroundTheWorld(0, 0).size());
        assertThrows(IllegalArgumentException.class,
                () -> PersonGenerator.generateListOfRandomPeopleFromAroundTheWorld(-1, 3));
        assertThrows(IllegalArgumentException.class,
                () -> PersonGenerator.generateListOfRandomPeopleFromAroundTheWorld(4, 3));
    }

    @Test
    void jobTitlesComeFromTheBundledList() {
        Set<String> titles = Set.copyOf(DATA.jobTitles);
        List<Person> people = gen(11).build().next(2000);
        people.forEach(p -> assertTrue(titles.contains(p.jobTitle()), p.jobTitle()));
        assertTrue(people.stream().map(Person::jobTitle).distinct().count() > 300, "too few distinct titles");
    }

    /**
     * Job titles come from a stream of their own, so the titles can change and
     * nothing else about anyone does: every seed's people are 0.8.0's, each with a title.
     */
    @Test
    void jobTitlesChangeNothingElseAboutAnyone(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("job_titles.txt"), "# title\nAstronaut\n");
        List<Person> bundled = gen(25).build().next(300);
        List<Person> astronauts = gen(25).dataDirectory(dir).build().next(300);
        for (int i = 0; i < bundled.size(); i++) {
            Person a = bundled.get(i);
            Person b = astronauts.get(i);
            assertEquals("Astronaut", b.jobTitle());
            assertEquals(new Person(a.name(), a.gender(), a.region(), a.dateOfBirth(), a.email(), a.phone(),
                    a.address(), a.employer(), "Astronaut"), b);
        }
    }

    @Test
    void dataDirectoryReplacesOnlyTheFilesItHolds(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("western_first_names.txt"), "# name|gender|weight\nAnnika|F|3\nBodhi|M\n");
        Files.writeString(dir.resolve("western_surnames.txt"), "Quill\n");
        Files.writeString(dir.resolve("notes.md"), "not a data file, so ignored\n");
        List<Person> people = PersonGenerator.builder().seed(3).region(Region.WESTERN)
                .dataDirectory(dir).build().next(200);
        for (Person p : people) {
            assertEquals("Quill", p.lastName());
            assertTrue(Set.of("Annika", "Bodhi").contains(p.firstName()), p.firstName());
            assertTrue(p.firstName().equals("Annika") || p.gender() != Gender.FEMALE, p.toString());
        }
        // Companies and other regions still come from the bundled files.
        String employer = people.get(0).employer().name();
        assertTrue(DATA.companies.stream().anyMatch(c -> (c.name() + " [faux]").equals(employer)), employer);
        Person rus = gen(3).region(Region.RUS).dataDirectory(dir).build().next();
        assertEquals(gen(3).region(Region.RUS).build().next(), rus);
    }

    @Test
    void dataDirectoryRejectsWhatItCantUse(@TempDir Path dir) throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> PersonGenerator.builder().dataDirectory(dir.resolve("missing")).build());
        Path typo = Files.createDirectory(dir.resolve("typo"));
        Files.writeString(typo.resolve("western_firstnames.txt"), "Annika|F\n");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> PersonGenerator.builder().dataDirectory(typo).build());
        assertTrue(e.getMessage().contains("western_firstnames.txt"), e.getMessage());
        Path bad = Files.createDirectory(dir.resolve("bad"));
        Files.writeString(bad.resolve("rok_first_names.txt"), "Ji-hoon|M|97\nSu-jin|X\n");
        IllegalStateException e2 = assertThrows(IllegalStateException.class,
                () -> PersonGenerator.builder().dataDirectory(bad).build());
        assertTrue(e2.getMessage().contains("rok_first_names.txt:2"), e2.getMessage());
    }

    @Test
    void splitKeepsTheDataDirectory(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("western_surnames.txt"), "Quill\n");
        PersonGenerator child = PersonGenerator.builder().region(Region.WESTERN).dataDirectory(dir).build().split();
        assertEquals("Quill", child.next().lastName());
    }
}
