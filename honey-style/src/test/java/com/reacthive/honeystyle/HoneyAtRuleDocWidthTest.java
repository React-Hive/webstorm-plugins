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
                "honey-ellipsis"}) {
            int width = width(rule, null);
            assertTrue(rule + " is " + width + "px, barely above the " + FLOOR + "px floor", width >= 400);
        }
    }

    public void testTheRuleUnderThePointerIsShownAtItsCompiledWidth() {
        assertTrue(width("honey-media", "sm:up landscape") >= 500);
        assertTrue(width("honey-if", "${disabled}") > FLOOR);
        width("honey-stack", "2");
        width("honey-absolute-fill", null);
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

    public void testAnInterpolatedConditionIsDescribedNotEvaluated() {
        String html = HoneyAtRuleDocumentationProvider.render(
                new HoneyAtRuleDocumentationProvider.HoverTarget("honey-if", null, "${disabled}"), getProject());
        assertNotNull(html);
        assertTrue(html, html.contains("decided at runtime"));
        assertFalse("an interpolation must not be reported as always truthy", html.contains("unchanged"));
    }
}
