package com.reacthive.honeystyle;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class HoneyAtRuleHoverTest {

    /** Hovers {@code needle} in {@code text}, {@code into} characters in. */
    private static HoneyAtRuleDocumentationProvider.HoverTarget hover(String text, String needle, int into) {
        int at = text.indexOf(needle);
        if (at < 0) {
            throw new AssertionError("'" + needle + "' not in text");
        }
        return HoneyAtRuleDocumentationProvider.hoverTarget(text, at + into);
    }

    private static void assertTarget(String rule, String param, String args,
                                     HoneyAtRuleDocumentationProvider.HoverTarget target) {
        assertEquals(new HoneyAtRuleDocumentationProvider.HoverTarget(rule, param, args), target);
    }

    @Test
    public void onTheRuleNameCapturesItsArguments() {
        String css = "  @honey-media (sm:up landscape) {\n    color: red;\n  }";
        assertTarget("honey-media", null, "sm:up landscape", hover(css, "@honey-media", 0));
        assertTarget("honey-media", null, "sm:up landscape", hover(css, "@honey-media", 8));
    }

    @Test
    public void onAParameterResolvesTheWholeToken() {
        String css = "@honey-media (sm:up landscape) {";
        assertTarget("honey-media", "sm:up", null, hover(css, "sm:up", 0));
        // On "up" after the colon, the token is still the whole "sm:up".
        assertTarget("honey-media", "sm:up", null, hover(css, "sm:up", 4));
        assertTarget("honey-media", "landscape", null, hover(css, "landscape", 3));
    }

    @Test
    public void gapAndModeParameters() {
        assertTarget("honey-stack", "0.5", null, hover("@honey-stack (0.5) {", "0.5", 1));
        assertTarget("honey-center", "block", null, hover("@honey-center(block);", "block", 2));
        assertTarget("honey-grid", "auto-fit", null, hover("@honey-grid (auto-fit, 200px);", "auto-fit", 5));
        assertTarget("honey-ellipsis", "3", null, hover("@honey-ellipsis (3);", "3", 0));
        assertTarget("honey-media", "reduced-motion", null,
                hover("@honey-media (sm reduced-motion) {", "reduced-motion", 8));
        assertTarget("honey-inline", "between", null, hover("@honey-inline (1, between, wrap) {", "between", 3));
    }

    @Test
    public void rulesWithoutParenthesesHaveNoArguments() {
        assertTarget("honey-ellipsis", null, null, hover("  @honey-ellipsis;\n", "@honey-ellipsis", 2));
        assertTarget("honey-center", null, "", hover("@honey-center();", "@honey-center", 1));
    }

    @Test
    public void anInterpolationInsideTheParenthesesIsPartOfTheArguments() {
        // The brace in "${" must not be mistaken for the start of the rule's block.
        String css = "  @honey-if (${disabled}) {\n    cursor: not-allowed;\n  }";
        assertTarget("honey-if", null, "${disabled}", hover(css, "@honey-if", 3));
        assertTarget("honey-if", null, "${a ? {b: 1} : c}",
                hover("@honey-if (${a ? {b: 1} : c}) {", "@honey-if", 1));
    }

    @Test
    public void unclosedParenthesesAreNotTreatedAsArguments() {
        assertTarget("honey-media", null, null, hover("@honey-media (sm {\n", "@honey-media", 1));
    }

    @Test
    public void plainCssIsLeftAlone() {
        assertNull(hover("@media (hover: hover) {", "@media", 2));
        assertNull(hover("@media (hover: hover) {", "hover", 1));
        assertNull(hover("  display: screen;", "screen", 1));
        assertNull(hover("@honey-nope (x) {", "@honey-nope", 2));
    }

    @Test
    public void aParameterOfAClosedRuleIsNotAParameter() {
        // Past the closing parenthesis, "landscape" is ordinary css text.
        assertNull(hover("@honey-media (sm) {\n  content: landscape;", "landscape", 1));
    }
}
