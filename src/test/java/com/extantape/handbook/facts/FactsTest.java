package com.extantape.handbook.facts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class FactsTest {
    @Test
    void numbersAreGroupedAndAnythingOddIsUnknown() {
        assertEquals("10,000", Facts.number(10000));
        assertNull(Facts.number(-1));
        assertNull(Facts.number("100"));
        assertNull(Facts.number(null));
    }
}
