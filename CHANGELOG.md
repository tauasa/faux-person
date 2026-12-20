# Changelog

What changed in each release, newest first. A change to the draw order, a
range or a bundled file changes what a seed produces, so it's called out here
(see *Versioning* in [SPEC.md](SPEC.md)). Earlier rulings are in SPEC.md's
*Decisions* table.

## 1.0.0 (2026-12-19)

- **Versioning:** from here on, a refresh of the bundled data is a minor
  version, though it changes what a seed gives. Pin an exact version where the
  output has to stay the same.
- **20,000 companies,** up from 8,000: 10,000 in the US and 10,000 in 182
  other countries, 6,735 of them in Europe. A country outside Europe has at
  most 200. No two share a marked domain (`sony.example`).
- **Dutch companies** for the first time: 293, such as Philips, ASML and KLM.
- **Left out:** adult-industry companies, 10 famous theatres and buildings
  that aren't employers, and about 20 companies Wikidata's records no longer
  support. Notes after a name are gone too (`Portola Pharmaceuticals (United
  States)` is now `Portola Pharmaceuticals`).
- **Addresses** for the 12 new countries: 50 streets for the Netherlands and
  46 for Uruguay, cities for the rest. The other countries' lines are unchanged.
- **Seeds:** every seed's employers and emails change, and so do the addresses
  of people whose employer moves to another country. Of seed 42's first 1,000
  people, 981 have a new employer and 198 a new address. Names, dates of
  birth, phones and job titles don't change.
- **Jar:** grows from 1.5 MB to 1.7 MB.
- **Java 21:** the library is now built for Java 21 (`maven.compiler.release=21`)
  and needs Java 21 or later to run. Projects still on Java 17 stay on 0.10.0.

## 0.10.0 (2026-12-17)

- **Venues:** `VenueGenerator` and the `Venue` record give event venues, the
  way `CompanyGenerator` gives companies: 18,073 convention centers, event
  venues, halls, arenas, concert halls, cultural centers, music venues and
  theatres in the Americas, Europe and Asia, from Wikidata, each with its
  kind, address, coordinates, website, capacity and a short description.
  Marked by default (`Madison Square Garden [faux]`, `https://msg.example`);
  `realVenues(true)` gives them as they are. `all()` lists every one.
- **New data file:** `venues.txt` (2.4 MB), built by
  `tools/data/build_venues.py`. A data directory's own `venues.txt` replaces
  it. The jar grows from about 570 KB to 1.5 MB.
- **Seeds:** venues draw from a generator of their own and `PersonGenerator`
  never draws one, so **every seed's people, names and companies are the
  same as 0.9.0's**.

## 0.9.0 (2026-12-14)

- **Job titles:** `Person` gains `jobTitle`, its last component, drawn
  uniformly from 393 common titles in the new `job_titles.txt`
  (`Microbiologist`, `Computer Systems Analyst`). A data directory's own
  `job_titles.txt`, one title per line, replaces the list.
- **Seeds:** titles come from a random stream of their own, so **every seed's
  people are the same as 0.8.0's**, each with a job title added. The golden
  hash of seed 42's first 1,000 people is unchanged.
- **Building a `Person` by hand:** the nine-argument constructor takes the
  title. The eight-argument one still compiles and gives an empty title.
  `Person` no longer `equals` a 0.8.0 one, since it has a title.
- **CLI:** `pipe` adds a `job` column last (16 columns), `json` adds
  `jobTitle` before `employer`, and `text` says `works as Microbiologist at
  Huhtamäki [faux]` where it said `works at Huhtamäki [faux]`.

## 0.8.0 (2026-12-06)

- **`CompanyGenerator.all()`:** every company once, US companies first, in
  the data's order, marked unless `realCompanies` is on. For a list to browse
  or filter rather than a random draw. It draws nothing, so **no seed's output
  changes**.

## 0.7.0 (2026-12-05)

- **4,000 US companies,** up from 1,500. After the companies with revenue on
  Wikidata and the NYSE- and Nasdaq-listed ones, they come from other US
  businesses ranked by employees, then by how many Wikipedia language
  editions have an article on them. No two companies, US or not, share a
  marked domain (`sony.example`).
- **Every large US business:** each US business Wikidata gives more than
  $2.4 billion in revenue, about the Fortune 1000's smallest, is included,
  with a website and a US headquarters. A few headquarters Wikidata lacks or
  gets wrong (Chevron, StoneX, Liberty Energy, Organon) come from the
  companies' SEC filings, HP Inc. keeps `hp.com` in place of the old
  Hewlett-Packard, and TIAA keeps `tiaa.org`. Left out are nonprofits such as
  Mayo Clinic, companies headquartered abroad (Willis Towers Watson,
  Mallinckrodt), Perspecta, which no longer exists, and Boeing's divisions,
  since Boeing is in.
- **Seeds:** every seed's employers and emails change, and so do the
  addresses of people whose employer moves into or out of the US. `WESTERN`
  people draw from every company, so about half now work and live in the US,
  where it was about a quarter. Names, dates of birth and phones don't
  change. 35 of seed 42's first 1,000 people change: 35 employers and emails,
  28 addresses.
- **Emails keep every letter of a name:** letters that don't break down into
  an ASCII letter and an accent are now spelled out the usual way, rather than
  dropped: `ł` to `l`, `ø` to `o`, `æ` to `ae`, `ð` and `đ` to `d`, `ı` to `i`,
  `ə` to `a`, and also `ß` to `ss`, `þ` to `th`, `œ` to `oe`, `ħ`, `ŋ`, `ŧ` and
  `ĸ`. Władysław's email starts `wladyslaw.`, where it was `wadysaw.`; Bjørn's
  `bjorn.`, where it was `bjrn.`. Accents still come off (`é` to `e`), and
  hyphens and apostrophes are still left out.
- **Seeds:** the same people, with the same names and everything else, as
  0.6.0; only the emails of people with those letters change. 6 of seed 42's
  first 1,000 do.

## 0.6.0 (2026-12-01)

- **Region names:** each `Region` has a `description()`, a name to show a
  person: `Western`, `Asia`, `Russia/CCCP`, `South Korea`, `Israel` for `HEB`,
  `North Africa` and so on, and each country's name for the rest.
- **Seeds:** unchanged. The regions keep their order, which the mixed-region
  draw follows.

## 0.5.0 (2026-11-28)

- **People live where they work:** a person's address is in their employer's
  country, and the other way round. A US employer still gives a US address,
  drawn as before. A foreign one gives a real street in that country with a
  house number, its city and, where GeoNames has one nearby, its postal code,
  from the new `intl_streets.txt` (Wikidata streets placed with GeoNames). 64
  countries have streets; the other 106, among them South Korea, Indonesia,
  South Africa and Vietnam, have too few usable streets in Wikidata, and get a
  city and postal code with an empty street. State is empty outside the US.
- **Seeds:** names, genders, regions, dates of birth, emails, phones and
  employers are the same as 0.4.0's for every seed. Only the addresses of
  people with an employer outside the US change. In `WESTERN` that's about
  three people in four, and in the other regions nearly everyone.
- **Breaks:**
  - `Company` is now `Company(name, Address address, domain)`. `city()`,
    `state()` and `country()` are gone: use `address().city()` and so on. The
    four- and five-argument constructors are gone too.
  - `Address` can be outside the US: its `state`, `postalCode` and `street`
    can be empty.
- **Output:**
  - The person CLI's `pipe` adds a last `country` column, and `text` writes a
    foreign address as `street, postal city, country`.
  - In `json`, a person's `employer` and each company hold an `address` object
    in place of `city`, `state` and `country`.
  - The company CLI's `pipe` and `text` are unchanged.

## 0.4.0 (2026-11-26)

- **Native names in seven more regions:** Japanese (`JPN`, in kanji, or kana
  where Wikidata has no kanji, surname first), Cyrillic (`RUS`), Greek (`GRC`),
  Hebrew (`HEB`), Arabic (`PSE`, `NAF`) and Persian (`IRN`), beside South
  Korea's Hangul. Coverage varies with what Wikidata spells in each script: at
  seed 42, every Japanese person, 93% of Palestinians, 84% of Greeks and
  Russians, 75% of Israelis, 57% of North Africans and 23% of Iranians have a
  native name. Thai isn't included: Wikidata has Thai script for under 3% of
  the Thai names.
- **International companies:** 4,000 companies from 170 countries beside the
  1,500 US ones, in `intl_companies_domains.txt`. A person's employer comes
  from their region's countries (a Japanese person works for a Japanese
  company). A region with fewer than 20 companies of its own looks to nearby
  countries: Palestine to the Arab Middle East, Central Africa to all of
  Africa. `WESTERN` draws from every company, as does `CompanyGenerator`.
- **Seeds:** every seed's employers and emails change, because employers now
  come from the person's region. Names, and everything else about a person,
  are the same as 0.3.0's.
- **Breaks:**
  - `Company` gains a `country` component (ISO 3166-1 alpha-2), and `state` is
    empty outside the US. `new Company(name, city, state, domain)` still builds
    a US company, but a record pattern with four components no longer compiles.
  - For the seven regions above, a generated `Name` or `Person` now carries a
    native name, so it no longer `equals` the same person from 0.3.0.
- **Output:**
  - The company CLI's `pipe` adds a last `country` column
    (`name|city|state|domain|country`) and its `json` a `country` field.
  - A person's JSON employer adds `country`, and `text` shows a non-US
    company's country where a US one's state goes.
  - For the seven regions, `text` adds the native name in brackets, the `pipe`
    `native` column is filled in, and `json` adds a `nativeName` object.
  - Golden files that hold employers, emails or those regions' people change.
- **Marked domains** keep the domain's first label: `sony.co.jp` becomes
  `sony.example`. Every US company's is the same as before.
- **Data:**
  - A surname line can carry a fifth field, the feminine form's native
    spelling (`Petrov|Petrova|906|Петров|Петрова`).
  - An empty `intl_companies_domains.txt` in a data directory leaves the
    international companies out, so employers come only from your US file.

## 0.3.0 (2026-11-25)

- **Names in their own script.** `Name` gains `Optional<NativeName> nativeName()`,
  and the new `NativeName` record holds the first name, surname and full name as
  the language writes it. South Korean names carry their Hangul: `Yeong-min Kim`
  is `영민`, `김`, `김영민`. No other region has a native form yet.
- **Breaks:**
  - `Name` has a third record component. `new Name(first, last)` still works,
    but a record pattern `Name(var f, var l)` no longer compiles, and a mapper
    that calls the canonical constructor needs the third argument.
  - A generated South Korean name no longer `equals` a hand-built
    `new Name(first, last)`, because its native form differs.
  - The `pipe` output gains a last `native` column: 14 columns for people, and
    `first|last|native` for names. It's empty unless the name has a native form.
- **Seeds:** the South Korean name files are rebuilt from Wikidata's Hangul
  labels, so for a given seed every South Korean person has a different name
  and email. Nobody else changes: draws are the same in number and order.
- **Data:** each South Korean line is the most common romanization with its
  Hangul last (`Ji-hoon|M|97|지훈`). Surnames drop the same non-Korean names as
  before, plus 리, 쑹 and 훙, leaving 108. The two `rok_hangul_*.txt` files leave
  `tools/data/extra/`.
- **Output:** `text` shows the native name in brackets
  (`Yeong-min Kim (김영민, female, 19)`), and `json` adds a `nativeName` object
  only when there is one. Emails stay in romanized ASCII.

## 0.2.0 (2026-11-20)

`Name`, `NameGenerator`, `CompanyGenerator` and their CLIs. Every seed gives the
same people as 0.1.0. SPEC.md's *Decisions* table has the details.

## 0.1.0 (2026-11-20)

First release.
