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
    public void keywordsNarrowEveryQueryAfterTheOrientation() {
        assertEquals("@media screen and (min-width: 768px) and (prefers-color-scheme: dark)", media("sm:up dark"));
        assertEquals("@media screen and (min-width: 768px) and (orientation: landscape) and (hover: hover)"
                + " and (pointer: fine)", media("hover sm landscape"));
        assertEquals("@media screen and (min-width: 768px) and (prefers-reduced-motion: reduce),"
                + " screen and (max-width: 992px) and (prefers-reduced-motion: reduce)",
                media("sm:up md:down reduced-motion"));
    }

    @Test
    public void aKeywordAloneIsAScreenQueryNotADroppedRule() {
        assertEquals("@media screen and (prefers-color-scheme: dark)", media("dark"));
        assertEquals("@media screen and (hover: hover) and (pointer: fine)", media("hover"));
        assertEquals("@media screen and (pointer: coarse)", media("touch"));
        assertEquals("@media print and (prefers-color-scheme: light)", media("print light"));
        assertEquals("@media print and (prefers-color-scheme: dark), screen and (orientation: landscape)"
                + " and (prefers-color-scheme: dark)", media("print landscape dark"));
    }

    @Test
    public void keywordsAreWrittenInHoneysOrderAndTheLastColorSchemeWins() {
        assertEquals("@media screen and (prefers-color-scheme: dark) and (prefers-reduced-motion: reduce)",
                media("reduced-motion dark"));
        assertEquals("@media screen and (prefers-color-scheme: light)", media("dark light"));
        assertNull("keywords are case-sensitive, like orientation", media("Dark"));
    }

    @Test
    public void compilesGrid() {
        assertEquals("display: grid", HoneyAtRules.compile("honey-grid", "", THEME, 8d));
        assertEquals("display: grid; grid-template-columns: repeat(3, minmax(0, 1fr))",
                HoneyAtRules.compile("honey-grid", "3", THEME, 8d));
        assertEquals("display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px",
                HoneyAtRules.compile("honey-grid", "3, 2", THEME, 8d));
        assertEquals("display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr))",
                HoneyAtRules.compile("honey-grid", "auto-fill, 200px", THEME, 8d));
        assertEquals("display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 12rem), 1fr));"
                        + " gap: 1rem",
                HoneyAtRules.compile("honey-grid", "auto-fit, min(100%, 12rem), 1rem", THEME, 8d));
    }

    @Test
    public void anInvalidGridLeavesOnlyDisplayGrid() {
        assertEquals("display: grid", HoneyAtRules.compile("honey-grid", "0", THEME, 8d));
        assertEquals("display: grid", HoneyAtRules.compile("honey-grid", "auto-fill", THEME, 8d));
        assertEquals("display: grid", HoneyAtRules.compile("honey-grid", "auto-fill, ", THEME, 8d));
        assertEquals("display: grid", HoneyAtRules.compile("honey-grid", "wide, 2", THEME, 8d));
        assertEquals("a trailing comma is no gap",
                "display: grid; grid-template-columns: repeat(3, minmax(0, 1fr))",
                HoneyAtRules.compile("honey-grid", "3,", THEME, 8d));
        assertNull("a bare-number gap needs a spacing base", HoneyAtRules.compile("honey-grid", "3, 2", THEME, null));
    }

    @Test
    public void ellipsisClampsToAPositiveWholeNumberOfLines() {
        assertEquals(HoneyAtRules.ELLIPSIS_SINGLE_LINE, HoneyAtRules.compile("honey-ellipsis", null, THEME, 8d));
        assertEquals("display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 3; overflow: hidden",
                HoneyAtRules.compile("honey-ellipsis", "3", THEME, 8d));
        for (String invalid : new String[]{"0", "03", "1.5", "-2", "2px", "three"}) {
            assertEquals(invalid, HoneyAtRules.ELLIPSIS_SINGLE_LINE,
                    HoneyAtRules.compile("honey-ellipsis", invalid, THEME, 8d));
        }
    }

    @Test
    public void visuallyHiddenMatchesWhatHoneyEmits() {
        assertEquals("position: absolute; width: 1px; height: 1px; margin: -1px; padding: 0px; overflow: hidden;"
                        + " clip-path: inset(50%); white-space: nowrap; border: 0",
                HoneyAtRules.compile("honey-visually-hidden", null, THEME, 8d));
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
    public void inlineKeywordsPlaceTheChildrenAlongTheRow() {
        assertEquals("display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px",
                HoneyAtRules.compile("honey-inline", "1, between, wrap", THEME, 8d));
        assertEquals("display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px",
                HoneyAtRules.compile("honey-inline", "wrap, between, 1", THEME, 8d));
        assertEquals("display: flex; align-items: center; justify-content: flex-end",
                HoneyAtRules.compile("honey-inline", "end", THEME, 8d));
        assertEquals("display: flex; align-items: baseline; gap: 12px",
                HoneyAtRules.compile("honey-inline", "baseline, 12px", THEME, 8d));
        assertEquals("display: flex; align-items: flex-start; justify-content: space-between; gap: 16px",
                HoneyAtRules.compile("honey-inline", "top, between, 2", THEME, 8d));
        assertEquals("display: flex; align-items: flex-end",
                HoneyAtRules.compile("honey-inline", "baseline, bottom", THEME, 8d));
        assertEquals("display: flex; align-items: stretch",
                HoneyAtRules.compile("honey-inline", "stretch", THEME, 8d));
    }

    @Test
    public void stackKeywordsPlaceTheChildrenAcrossAndDownTheColumn() {
        assertEquals("display: flex; flex-direction: column; align-items: center; gap: 16px",
                HoneyAtRules.compile("honey-stack", "2, center", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; align-items: flex-start; justify-content: space-between",
                HoneyAtRules.compile("honey-stack", "between, start", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; align-items: center; justify-content: center",
                HoneyAtRules.compile("honey-stack", "center, middle", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; justify-content: flex-end",
                HoneyAtRules.compile("honey-stack", "between, bottom", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; align-items: stretch; justify-content: flex-start",
                HoneyAtRules.compile("honey-stack", "top, stretch", THEME, 8d));
    }

    @Test
    public void anUnknownWordIsSkippedAndTheFirstGapWins() {
        assertEquals("display: flex; align-items: center; gap: 16px",
                HoneyAtRules.compile("honey-inline", "2, betwen", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; gap: 8px",
                HoneyAtRules.compile("honey-stack", "1, baseline", THEME, 8d));
        assertEquals("display: flex; flex-direction: column; gap: 16px",
                HoneyAtRules.compile("honey-stack", "2, 3", THEME, 8d));
        assertEquals("display: flex; align-items: center; gap: normal",
                HoneyAtRules.compile("honey-inline", "normal", THEME, 8d));
        assertEquals("display: flex; align-items: center; gap: var(--gap, 8px)",
                HoneyAtRules.compile("honey-inline", "var(--gap, 8px)", THEME, 8d));
    }

    @Test
    public void sizeMakesASquareOrSetsBothSidesAndRoundsACircle() {
        assertEquals("width: 24px; height: 24px", HoneyAtRules.compile("honey-size", "24px", THEME, 8d));
        assertEquals("width: 100%; height: 100%", HoneyAtRules.compile("honey-size", "100%", THEME, 8d));
        assertEquals("width: 320px; height: auto", HoneyAtRules.compile("honey-size", "320px, auto", THEME, 8d));
        assertEquals("width: min(100%, 480px); height: 2rem",
                HoneyAtRules.compile("honey-size", "min(100%, 480px), 2rem", THEME, 8d));
        assertEquals("width: 32px; height: 32px; border-radius: 50%; flex-shrink: 0",
                HoneyAtRules.compile("honey-size", "circle, 32px", THEME, 8d));
        assertEquals("width: 0; height: 2px", HoneyAtRules.compile("honey-size", "0, 2px", THEME, null));
    }

    @Test
    public void sizeSkipsAnUnknownWordAndLeavesNoSizeWithoutAUnit() {
        assertEquals("width: 32px; height: 32px", HoneyAtRules.compile("honey-size", "32px, circel", THEME, 8d));
        assertNull(HoneyAtRules.compile("honey-size", "24", THEME, 8d));
        assertNull(HoneyAtRules.compile("honey-size", "circle", THEME, 8d));
        assertNull(HoneyAtRules.compile("honey-size", "", THEME, 8d));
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
