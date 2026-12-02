package org.tauasa.faux.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class RegionTest {

    @Test
    void everyRegionHasItsOwnDescription() {
        for (Region r : Region.values()) {
            assertFalse(r.description().isBlank(), r.name());
        }
        assertEquals(Region.values().length,
                Arrays.stream(Region.values()).map(Region::description).distinct().count(), "no two alike");
        assertEquals("South Korea", Region.ROK.description());
        assertEquals("Israel", Region.HEB.description());
        assertEquals("Russia/CCCP", Region.RUS.description());
    }

    /**
     * The mixed-region draw walks the regions in this order, so moving one
     * changes the people every seed gives. A new region goes at the end.
     */
    @Test
    void theOrderIsTheDrawOrder() {
        assertEquals(List.of("WESTERN", "ASIA", "RUS", "ROK", "MEX", "IRN", "HEB", "PSE", "JPN", "PHL", "VNM", "THA",
                "NAF", "CAF", "SAF", "BRA", "GBR", "FRA", "ESP", "PRT", "GRC", "NOR", "SWE", "FIN"),
                Arrays.stream(Region.values()).map(Enum::name).toList());
    }
}
