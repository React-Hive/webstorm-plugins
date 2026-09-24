package com.reacthive.honeystyle;

import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider;
import com.intellij.platform.backend.documentation.DocumentationTarget;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.List;

/**
 * Boots a headless IDE and asks the platform for documentation targets at an offset, through the
 * same {@link IdeDocumentationTargetProvider} entry point that hover and Ctrl+Q use. If a target for
 * the at-rule comes back here, hover has it; unit tests on the parsing alone cannot show that.
 *
 * <p>This is how the first hover implementation's bug was diagnosed: with only the legacy
 * {@code getCustomDocumentationElement} registered, this entry point never calls it.
 *
 * <p>Limitation: the light fixture does not inject CSS into the template, even with the
 * styled-components plugin loaded, so these tests cover the host-file path only. The provider
 * converts an injected position to the host before doing anything else, so the injected case runs
 * the same code - but that conversion is not exercised here.
 */
public class HoneyAtRuleHoverIntegrationTest extends BasePlatformTestCase {

    private List<? extends DocumentationTarget> targetsAtCaret(String code) {
        myFixture.configureByText("Tabs.styled.tsx", code);
        return IdeDocumentationTargetProvider.getInstance(getProject())
                .documentationTargets(myFixture.getEditor(), myFixture.getFile(), myFixture.getCaretOffset());
    }

    private static boolean hasTarget(List<? extends DocumentationTarget> targets, String name) {
        return targets.stream().anyMatch(t -> name.equals(t.computePresentation().getPresentableText()));
    }

    public void testHoverInAStyledComponentTemplate() {
        List<? extends DocumentationTarget> targets = targetsAtCaret(
                "import styled from 'styled-components';\n"
                        + "export const Box = styled.div`\n"
                        + "  @honey-me<caret>dia (sm:up) {\n    color: red;\n  }\n`;\n");
        assertTrue("targets: " + targets, hasTarget(targets, "@honey-media"));
    }

    public void testHoverOnARuleNameFindsItsDocumentation() {
        List<? extends DocumentationTarget> targets = targetsAtCaret(
                "import { css } from '@react-hive/honey-style';\n"
                        + "export const s = css`\n  @honey-me<caret>dia (sm:up) {\n    color: red;\n  }\n`;\n");
        assertTrue("targets: " + targets, hasTarget(targets, "@honey-media"));
    }

    public void testHoverOnAParameterFindsItsDocumentation() {
        List<? extends DocumentationTarget> targets = targetsAtCaret(
                "export const s = css`\n  @honey-center (blo<caret>ck);\n`;\n");
        assertTrue("targets: " + targets, hasTarget(targets, "@honey-center"));
    }

    public void testPlainCssAtRulesAreLeftAlone() {
        List<? extends DocumentationTarget> targets = targetsAtCaret(
                "export const s = css`\n  @me<caret>dia (hover: hover) {\n  }\n`;\n");
        assertFalse("targets: " + targets, hasTarget(targets, "@media"));
    }

    public void testOutsideATemplateLiteralNothingIsClaimed() {
        List<? extends DocumentationTarget> targets = targetsAtCaret(
                "// @honey-me<caret>dia (sm:up)\nexport const x = 1;\n");
        assertFalse("targets: " + targets, hasTarget(targets, "@honey-media"));
    }
}
