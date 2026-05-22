package com.cognizant.insurancenavigator.format;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InrFormatterTest {

    @Test
    void zero() {
        assertEquals("₹0", InrFormatter.format(0));
    }

    @Test
    void singleDigit() {
        assertEquals("₹1", InrFormatter.format(1));
    }

    @Test
    void hundreds() {
        assertEquals("₹999", InrFormatter.format(999));
    }

    @Test
    void thousand() {
        assertEquals("₹1,000", InrFormatter.format(1000));
    }

    @Test
    void tenThousand() {
        assertEquals("₹14,500", InrFormatter.format(14500));
    }

    @Test
    void subLakhNoSuffix() {
        assertEquals("₹99,999", InrFormatter.format(99999));
    }

    @Test
    void exactLakh() {
        assertEquals("₹1,00,000 (1 lakh)", InrFormatter.format(100_000));
    }

    @Test
    void fiveLakh() {
        assertEquals("₹5,00,000 (5 lakh)", InrFormatter.format(500_000));
    }

    @Test
    void sevenAndAHalfLakh() {
        assertEquals("₹7,50,000 (7.5 lakh)", InrFormatter.format(750_000));
    }

    @Test
    void tenLakh() {
        assertEquals("₹10,00,000 (10 lakh)", InrFormatter.format(1_000_000));
    }

    @Test
    void exactCrore() {
        assertEquals("₹1,00,00,000 (1 crore)", InrFormatter.format(10_000_000));
    }

    @Test
    void twoCrore() {
        assertEquals("₹2,00,00,000 (2 crore)", InrFormatter.format(20_000_000));
    }

    @Test
    void nullableSubLimitNull() {
        assertEquals("Up to full sum insured", InrFormatter.formatNullable(null));
    }

    @Test
    void nullableSubLimitValue() {
        assertEquals("₹2,50,000 (2.5 lakh)", InrFormatter.formatNullable(250_000L));
    }
}
