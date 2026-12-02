package org.tauasa.faux.model;

/**
 * Where a generated person's first and last names come from.
 *
 * <p>The order is part of the output: the generators walk {@link #values()}
 * to build the mixed-region draw, so a reordering changes the people a seed
 * gives. Add a region at the end, never in between.
 */
public enum Region {
    /** North and South America, Europe, Australia and New Zealand. */
    WESTERN("Western"),
    /** East, South and Southeast Asia, China and India included. */
    ASIA("Asia"),
    /** Russia and the former Soviet Union. */
    RUS("Russia/CCCP"),
    /** South Korea (Republic of Korea). */
    ROK("South Korea"),
    /** Mexico. */
    MEX("Mexico"),
    /** Iran. */
    IRN("Iran"),
    /** Hebrew names, as carried by Israeli citizens. */
    HEB("Israel"),
    /** Palestine: citizens of the State of Palestine and people of Palestinian ethnicity. */
    PSE("Palestine"),
    /** Japan. */
    JPN("Japan"),
    /** The Philippines. */
    PHL("Philippines"),
    /** Vietnam. */
    VNM("Vietnam"),
    /** Thailand. */
    THA("Thailand"),
    /** North Africa: Morocco, Algeria, Tunisia, Libya, Egypt, Sudan and Western Sahara. */
    NAF("North Africa"),
    /** Central Africa (the UN's Middle Africa): Angola, Cameroon, the Central African Republic, Chad,
     *  both Congos, Equatorial Guinea, Gabon, and Sao Tome and Principe. */
    CAF("Central Africa"),
    /** Southern Africa (UN): South Africa, Botswana, Eswatini, Lesotho and Namibia. */
    SAF("Southern Africa"),
    /** Brazil. */
    BRA("Brazil"),
    /** The United Kingdom. */
    GBR("United Kingdom"),
    /** France. */
    FRA("France"),
    /** Spain. */
    ESP("Spain"),
    /** Portugal. */
    PRT("Portugal"),
    /** Greece. */
    GRC("Greece"),
    /** Norway. */
    NOR("Norway"),
    /** Sweden. */
    SWE("Sweden"),
    /** Finland. */
    FIN("Finland");

    private final String description;

    Region(String description) {
        this.description = description;
    }

    /** A name to show a person, such as {@code "South Korea"} for {@link #ROK}. */
    public String description() {
        return description;
    }
}
