package com.seel.widget.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SeelCheckoutPlusLabelsTest {

    private final SeelCheckoutPlusCopy torrid = new SeelCheckoutPlusCopy.Builder()
            .setPrimaryTitle("CHECKOUT+ | {total}")
            .setPrimarySubtitle("{subtotal} + {price} {name}")
            .setDisabledTitle("CHECKOUT+")
            .setSecondaryTitle("CHECKOUT | {subtotal}")
            .setDefaultProductName("Worry-Free Purchase®")
            .build();

    private static SeelCheckoutPlusState.Builder base() {
        return new SeelCheckoutPlusState.Builder()
                .setSubtotal(211.87).setCurrency("USD").setQuotePrice(1.98)
                .setProductName("Worry-Free Purchase®");
    }

    private SeelCheckoutPlusLabels.Resolved resolve(SeelCheckoutPlusState.Builder s) {
        return SeelCheckoutPlusLabels.resolve(s.build(), torrid);
    }

    private static String primary(SeelCheckoutPlusState.Builder s, String template) {
        return SeelCheckoutPlusLabels.resolve(s.build(),
                new SeelCheckoutPlusCopy.Builder().setPrimaryTitle(template).build()).primaryTitle;
    }

    @Test
    public void rule1LoadingIsVisibleDisabledWithDisabledTitleAndNoSubtitle() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setQuotePrice(null).setLoading(true));
        assertTrue(r.primaryVisible);
        assertFalse(r.primaryEnabled);
        assertTrue(r.primaryLoading);
        assertEquals("CHECKOUT+", r.primaryTitle);
        assertNull(r.primarySubtitle);
    }

    @Test
    public void rule1BeatsRule3WhenLoadingAndIneligible() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setLoading(true).setEligible(false).setIneligibleReason("nope"));
        assertTrue(r.primaryLoading);
        assertNull(r.primarySubtitle);
    }

    @Test
    public void rule2NoQuoteHidesPrimaryAndKeepsSecondary() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setQuotePrice(null));
        assertFalse(r.primaryVisible);
        assertFalse(r.primaryLoading);
        assertEquals("CHECKOUT | $211.87", r.secondaryTitle);
    }

    @Test
    public void rule3IneligibleIsDisabledWithReasonAsSubtitle() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setEligible(false)
                .setIneligibleReason("Only when all items ship to your home."));
        assertTrue(r.primaryVisible);
        assertFalse(r.primaryEnabled);
        assertFalse(r.primaryLoading);
        assertEquals("CHECKOUT+", r.primaryTitle);
        assertEquals("Only when all items ship to your home.", r.primarySubtitle);
    }

    @Test
    public void rule3FallsBackToPrimarySubtitleWithoutReason() {
        assertEquals("$211.87 + $1.98 Worry-Free Purchase®", resolve(base().setEligible(false)).primarySubtitle);
    }

    @Test
    public void rule3UsesPrimaryTitleWhenNoDisabledTitle() {
        SeelCheckoutPlusCopy copy = torrid.toBuilder().setDisabledTitle(null).build();
        assertEquals("CHECKOUT+ | $213.85",
                SeelCheckoutPlusLabels.resolve(base().setEligible(false).build(), copy).primaryTitle);
    }

    @Test
    public void rule4TorridCopyFillsLiveAmountsWithoutCurrencyCode() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base());
        assertTrue(r.primaryVisible);
        assertTrue(r.primaryEnabled);
        assertFalse(r.primaryLoading);
        assertEquals("CHECKOUT+ | $213.85", r.primaryTitle);
        assertEquals("$211.87 + $1.98 Worry-Free Purchase®", r.primarySubtitle);
        assertEquals("CHECKOUT | $211.87", r.secondaryTitle);
        assertFalse(r.primaryTitle.contains("USD"));
    }

    @Test
    public void secondaryIsResolvedInEveryRule() {
        SeelCheckoutPlusState.Builder[] states = {
                base().setQuotePrice(null).setLoading(true), base().setQuotePrice(null),
                base().setEligible(false), base()};
        for (SeelCheckoutPlusState.Builder s : states) {
            assertEquals("CHECKOUT | $211.87", resolve(s).secondaryTitle);
        }
    }

    @Test
    public void roundingSumsInDecimalNotBinary() {
        // A double sum gives 0.01499..., which rounds to $0.01.
        assertEquals("$0.02", primary(base().setSubtotal(0.001).setQuotePrice(0.014), "{total}"));
    }

    @Test
    public void nonFiniteQuotePriceIsTreatedAsNoQuote() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setQuotePrice(Double.NaN));
        assertFalse(r.primaryVisible);
        assertEquals("CHECKOUT | $211.87", r.secondaryTitle);
        assertFalse(resolve(base().setQuotePrice(Double.POSITIVE_INFINITY)).primaryVisible);
    }

    @Test
    public void nonFiniteSubtotalRendersEmptyAmountsInsteadOfThrowing() {
        SeelCheckoutPlusLabels.Resolved r = resolve(base().setSubtotal(Double.NaN));
        assertEquals("CHECKOUT |", r.secondaryTitle);
        assertEquals("CHECKOUT+ |", r.primaryTitle);
        assertEquals("+ $1.98 Worry-Free Purchase®", r.primarySubtitle);
    }

    @Test
    public void onlySpacesAreCollapsedAndStripped() {
        assertEquals("\tA B\n", primary(base(), " \tA   B\n "));
        assertEquals("A \n", primary(base(), "A \n"));
    }

    @Test
    public void roundingIsHalfUpNotHalfEven() {
        assertEquals("$0.13", primary(base().setSubtotal(0.125).setQuotePrice(0.0), "{total}"));
    }

    @Test
    public void roundingIgnoresBinaryRepresentationOf2675() {
        assertEquals("$2.68", primary(base().setSubtotal(2.675).setQuotePrice(0.0), "{total}"));
    }

    @Test
    public void unknownPlaceholderIsKeptVerbatim() {
        assertEquals("Pay {foo} $1.98", primary(base(), "Pay {foo} {price}"));
    }

    @Test
    public void nilProductNameUsesDefaultProductName() {
        assertEquals("$211.87 + $1.98 Worry-Free Purchase®", resolve(base().setProductName(null)).primarySubtitle);
        SeelCheckoutPlusCopy copy = new SeelCheckoutPlusCopy.Builder()
                .setPrimaryTitle("Add {name}").setDefaultProductName("Cover").build();
        assertEquals("Add Cover", SeelCheckoutPlusLabels.resolve(base().setProductName(null).build(), copy).primaryTitle);
        assertEquals("Add Cover", SeelCheckoutPlusLabels.resolve(base().setProductName("").build(), copy).primaryTitle);
    }

    @Test
    public void loadingWithNilPriceOnDefaultCopyCollapsesSpaces() {
        SeelCheckoutPlusLabels.Resolved r = SeelCheckoutPlusLabels.resolve(
                base().setQuotePrice(null).setLoading(true).setProductName(null).build(),
                new SeelCheckoutPlusCopy.Builder().build());
        assertEquals("Checkout + Protection", r.primaryTitle);
    }

    @Test
    public void productNameContainingPlaceholderIsNotReExpanded() {
        assertEquals("{price}", primary(base().setProductName("{price}"), "{name}"));
    }

    @Test
    public void productNameWithDollarIsNotMisreadAsGroupReference() {
        assertEquals("Cover $1 and \\n", primary(base().setProductName("Cover $1 and \\n"), "{name}"));
    }

    @Test
    public void copyDefaultsMatchContractAndThemeCarriesThem() {
        SeelCheckoutPlusCopy copy = new SeelCheckoutPlusCopy.Builder().build();
        assertEquals("Checkout + {price} {name}", copy.getPrimaryTitle());
        assertNull(copy.getPrimarySubtitle());
        assertNull(copy.getDisabledTitle());
        assertEquals("Checkout without {name}", copy.getSecondaryTitle());
        assertEquals("Protection", copy.getDefaultProductName());
        SeelCheckoutPlusCopy fromTheme = SeelTheme.defaultTheme().getCheckoutPlusCopy();
        assertEquals(copy.getPrimaryTitle(), fromTheme.getPrimaryTitle());
        assertEquals(copy.getSecondaryTitle(), fromTheme.getSecondaryTitle());
        assertEquals(copy.getDefaultProductName(), fromTheme.getDefaultProductName());
        assertNull(fromTheme.getDisabledTitle());
        assertNull(fromTheme.getPrimarySubtitle());
    }

    @Test
    public void stateDefaults() {
        SeelCheckoutPlusState s = new SeelCheckoutPlusState.Builder().setSubtotal(1).setCurrency("USD").build();
        assertNull(s.getQuotePrice());
        assertFalse(s.isLoading());
        assertFalse(s.isOptedIn());
        assertTrue(s.isEligible());
        assertNull(s.getProductName());
        assertNull(s.getIneligibleReason());
    }
}
