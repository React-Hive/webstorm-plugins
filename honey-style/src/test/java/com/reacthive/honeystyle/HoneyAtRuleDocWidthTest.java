package com.reacthive.honeystyle;

import com.intellij.codeInsight.documentation.DocumentationEditorPane;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * Measures documentation width with the platform's own {@link DocumentationEditorPane}, through the
 * package-private {@code getPreferredWidth()} the popup calls.
 *
 * <p>The popup is sized from the definition block, clamped to 300-900px; body text only nudges it
 * from 300px upward in proportion to its length. These tests keep the definition wide enough that
 * the popup does not fall back to the 300px floor it had before.
 */
public class HoneyAtRuleDocWidthTest extends BasePlatformTestCase {

    private static final int FLOOR = 300;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // A theme like portalui's, so breakpoints and spacing resolve as they do in the editor.
        myFixture.addFileToProject("src/honey-theme/index.ts",
                "export const theme = {\n"
                        + "  breakpoints: { xs: 480, sm: 768, md: 992 },\n"
                        + "  spacings: { base: 8 },\n"
                        + "  colors: { primary: { royalBlue: '#318BFA' } },\n"
                        + "};\n");
    }

    private int width(String rule, String args) {
        String html = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget(rule, null, args), getProject());
        assertNotNull(rule + " rendered nothing", html);
        DocumentationEditorPane pane = new DocumentationEditorPane(Map.of(), url -> null, key -> null) {
        };
        pane.setText(html);
        try {
            Method preferredWidth = DocumentationEditorPane.class.getDeclaredMethod("getPreferredWidth");
            preferredWidth.setAccessible(true);
            int width = (int) preferredWidth.invoke(pane);
            System.err.println("WIDTH " + rule + " (" + args + ") = " + width);
            return width;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public void testRulesWithSomethingToSayAreWellAboveTheFloor() {
        for (String rule : new String[]{"honey-media", "honey-stack", "honey-inline", "honey-center", "honey-if",
                "honey-ellipsis", "honey-grid", "honey-size", "honey-visually-hidden"}) {
            int width = width(rule, null);
            assertTrue(rule + " is " + width + "px, barely above the " + FLOOR + "px floor", width >= 400);
        }
    }

    public void testTheRuleUnderThePointerIsShownAtItsCompiledWidth() {
        assertTrue(width("honey-media", "sm:up landscape") >= 500);
        assertTrue(width("honey-if", "${disabled}") > FLOOR);
        width("honey-stack", "2");
        width("honey-absolute-fill", null);
        assertTrue(width("honey-grid", "auto-fill, 200px") >= 400);
        assertTrue(width("honey-media", "sm:up dark") >= 500);
    }

    public void testTheNewRulesShowWhatTheyCompileTo() {
        assertRenders("honey-grid", "3, 2", "repeat(3, minmax(0, 1fr))");
        assertRenders("honey-grid", "3, 2", "gap: 16px");
        assertRenders("honey-ellipsis", "2", "-webkit-line-clamp: 2");
        assertRenders("honey-visually-hidden", null, "clip-path: inset(50%)");
        assertRenders("honey-size", "32px, circle", "border-radius: 50%");
        assertRenders("honey-media", "dark", "@media screen and (prefers-color-scheme: dark)");
    }

    public void testKeywordAndGridModeParametersAreExplained() {
        String dark = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-media", "dark", null), getProject());
        assertNotNull(dark);
        assertTrue(dark, dark.contains("(prefers-color-scheme: dark)"));

        String autoFit = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-grid", "auto-fit", null), getProject());
        assertNotNull(autoFit);
        assertTrue(autoFit, autoFit.contains("collapse"));

        assertNull("a non-count ellipsis parameter has nothing to explain", HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-ellipsis", "wide", null), getProject()));
    }

    public void testNoDefinitionIsWiderThanThePopupCap() {
        for (HoneyAtRules.AtRule rule : HoneyAtRules.ALL) {
            int width = width(rule.name(), null);
            assertTrue(rule.name() + " is " + width + "px, over the 900px cap, so its definition scrolls",
                    width <= 900);
        }
        assertTrue(width("honey-ellipsis", "3") <= 900);
        assertTrue(width("honey-grid", "auto-fit, min(100%, 12rem), 2") <= 900);
    }

    public void testLongDeclarationListsBreakAfterASemicolon() {
        String wrapped = HoneyAtRuleDocumentationProvider.wrapDeclarations(HoneyAtRules.VISUALLY_HIDDEN);
        assertTrue(wrapped, wrapped.contains(";<br/>  "));
        assertEquals("a short list stays on one line", "position: absolute; inset: 0",
                HoneyAtRuleDocumentationProvider.wrapDeclarations("position: absolute; inset: 0"));
    }

    private void assertRenders(String rule, String args, String expected) {
        String html = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget(rule, null, args), getProject());
        assertNotNull(rule + " rendered nothing", html);
        assertTrue(html, html.contains(expected));
    }

    public void testTheCompiledOutputUsesTheTheme() {
        String media = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-media", null, "sm:up landscape"), getProject());
        assertNotNull(media);
        assertTrue(media, media.contains("@media screen and (min-width: 768px) and (orientation: landscape)"));

        String stack = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-stack", null, "2"), getProject());
        assertNotNull(stack);
        assertTrue(stack, stack.contains("gap: 16px"));
    }

    public void testAFlexKeywordIsExplainedForItsRule() {
        String inline = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-inline", "center", null), getProject());
        assertNotNull(inline);
        assertTrue(inline, inline.contains("justify-content: center"));

        String stack = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-stack", "center", null), getProject());
        assertNotNull(stack);
        assertTrue(stack, stack.contains("align-items: center"));

        String rule = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-inline", null, "1, between"), getProject());
        assertNotNull(rule);
        assertTrue(rule, rule.contains("justify-content: space-between"));
        assertTrue(rule, rule.contains("Keywords"));
    }

    public void testAnInterpolatedConditionIsDescribedNotEvaluated() {
        String html = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-if", null, "${disabled}"), getProject());
        assertNotNull(html);
        assertTrue(html, html.contains("decided at runtime"));
        assertFalse("an interpolation must not be reported as always truthy", html.contains("unchanged"));
    }
}
