package com.reacthive.honeystyle;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Pins the port of honey-style's {@code create-media-at-rule-transformer.ts} and the other at-rule
 * transformers, since the hover documentation shows this output as what the code compiles to.
 */
public class HoneyAtRuleCompileTest {

    private static final List<HoneyBreakpoint> THEME = List.of(
            new HoneyBreakpoint("xs", "480"),
            new HoneyBreakpoint("sm", "768"),
            new HoneyBreakpoint("md", "992"));

    private static String media(String args) {
        return HoneyAtRules.compileMedia(args, THEME);
    }

    @Test
    public void alwaysEmitsAMediaTypeDefaultingToScreen() {
        assertEquals("@media screen and (min-width: 768px)", media("sm:up"));
        assertEquals("@media screen and (min-width: 768px)", media("sm"));
        assertEquals("@media screen and (max-width: 768px)", media("sm:down"));
    }

    @Test
    public void orientationAndMediaTypeApplyToTheBreakpointQuery() {
        assertEquals("@media screen and (min-width: 768px) and (orientation: landscape)", media("sm:up landscape"));
        assertEquals("@media print and (min-width: 768px)", media("print sm:up"));
    }

    @Test
    public void severalBreakpointsAreAnOrNotARange() {
        // Reads like "sm to md", but is "sm and up, or md and down" - which matches every width.
        assertEquals("@media screen and (min-width: 768px), screen and (max-width: 992px)", media("sm:up md:down"));
    }

    @Test
    public void withoutABreakpointMediaTypeAndOrientationAreSeparateQueries() {
        assertEquals("@media print, screen and (orientation: landscape)", media("print landscape"));
        assertEquals("@media screen and (orientation: landscape)", media("landscape"));
        assertEquals("@media print", media("print"));
    }

    @Test
    public void theLastOrientationWins() {
        assertEquals("@media screen and (min-width: 768px) and (orientation: portrait)",
                media("sm landscape portrait"));
    }

    @Test
    public void unknownTokensAreSkippedAndNothingValidDropsTheRule() {
        assertEquals("@media screen and (min-width: 768px)", media("sm:up huge nope"));
        assertNull(media("huge"));
        assertNull(media(""));
        assertNull(media("   "));
    }

    @Test
    public void theDirectionIsCaseSensitiveAsInHoney() {
        // The token regex is case-insensitive, but the direction is compared with ===.
        assertNull(media("sm:UP"));
        assertNull(media("sm:sideways"));
    }

    @Test
    public void compilesTheOtherRules() {
        assertEquals("display: flex; flex-direction: column; gap: 16px",
                HoneyAtRules.compile("honey-stack", "2", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; gap: 12px",
                HoneyAtRules.compile("honey-stack", "12px", THEME, 8d));
        assertEquals("display: flex; flex-direction: column",
                HoneyAtRules.compile("honey-stack", "", THEME, 8d));
        assertEquals("display: flex; align-items: center; gap: 4px",
                HoneyAtRules.compile("honey-inline", "0.5", THEME, 8d));
        assertEquals(HoneyAtRules.CENTER_DEFAULT, HoneyAtRules.compile("honey-center", "", THEME, 8d));
        assertEquals("display: block; text-align: center", HoneyAtRules.compile("honey-center", "block", THEME, 8d));
        assertEquals("display: flex; justify-content: center", HoneyAtRules.compile("honey-center", "x", THEME, 8d));
    }

    @Test
    public void aBareNumberGapNeedsASpacingBase() {
        assertNull(HoneyAtRules.compile("honey-stack", "2", THEME, null));
        assertEquals("display: flex; flex-direction: column; gap: 1rem",
                HoneyAtRules.compile("honey-stack", "1rem", THEME, null));
    }

    @Test
    public void honeyIfTruthinessMatchesTheTransformer() {
        assertEquals("the block, unchanged", HoneyAtRules.compile("honey-if", "true", THEME, 8d));
        assertEquals("the block, unchanged", HoneyAtRules.compile("honey-if", "1", THEME, 8d));
        assertEquals("nothing - the block is dropped", HoneyAtRules.compile("honey-if", "false", THEME, 8d));
        assertEquals("nothing - the block is dropped", HoneyAtRules.compile("honey-if", "0", THEME, 8d));
        assertEquals("nothing - the block is dropped", HoneyAtRules.compile("honey-if", "", THEME, 8d));
    }
}
