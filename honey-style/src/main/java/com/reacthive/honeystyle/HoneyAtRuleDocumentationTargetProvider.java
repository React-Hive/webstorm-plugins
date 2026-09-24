package com.reacthive.honeystyle;

import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.model.Pointer;
import com.intellij.openapi.project.Project;
import com.intellij.platform.backend.documentation.DocumentationResult;
import com.intellij.platform.backend.documentation.DocumentationTarget;
import com.intellij.platform.backend.documentation.DocumentationTargetProvider;
import com.intellij.platform.backend.presentation.TargetPresentation;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.List;

/**
 * Hover and Ctrl+Q documentation for {@code @honey-*} rules in the editor.
 *
 * <p>Uses the offset-based documentation target API rather than the legacy
 * {@code DocumentationProvider.getCustomDocumentationElement}: hover consults target providers
 * first, and documentation on hover never appeared through the legacy hook.
 *
 * <p>The platform may pass the host TypeScript file or the injected CSS, depending on where the
 * pointer lands. An injected position is converted to the host first, so both go through the same
 * host-file logic that {@code HoneyAtRuleHoverIntegrationTest} exercises.
 */
public final class HoneyAtRuleDocumentationTargetProvider implements DocumentationTargetProvider {

    @Override
    public @NotNull List<? extends @NotNull DocumentationTarget> documentationTargets(@NotNull PsiFile file,
                                                                                      int offset) {
        Project project = file.getProject();
        if (!HoneyStyleSettings.getInstance(project).isEnabled()) {
            return List.of();
        }
        PsiFile host = file;
        int hostOffset = offset;
        InjectedLanguageManager injection = InjectedLanguageManager.getInstance(project);
        if (injection.isInjectedFragment(file)) {
            host = injection.getTopLevelFile(file);
            hostOffset = injection.injectedToHost(file, offset);
        }
        if (host == null) {
            return List.of();
        }
        HoneyAtRuleDocumentationProvider.HoverTarget target =
                HoneyAtRuleDocumentationProvider.hoverTarget(host.getViewProvider().getContents(), hostOffset);
        if (target == null) {
            return List.of();
        }
        PsiElement leaf = leafAt(host, hostOffset);
        if (leaf == null
                || !HoneyAtRuleDocumentationProvider.inCssText(leaf)
                || !HoneyAtRuleCompletionContributor.insideTemplateLiteral(project, leaf)) {
            return List.of();
        }
        String html = HoneyAtRuleDocumentationProvider.render(target, project);
        return html == null ? List.of() : List.of(new Target(target, html));
    }

    /**
     * At the end of a token the caret sits after its last character, so look one back too.
     */
    private static @Nullable PsiElement leafAt(PsiFile file, int offset) {
        PsiElement leaf = file.findElementAt(offset);
        return leaf != null || offset == 0 ? leaf : file.findElementAt(offset - 1);
    }

    /**
     * The documentation is rendered up front, so the target holds no PSI and a hard pointer is safe.
     */
    private record Target(HoneyAtRuleDocumentationProvider.HoverTarget target, String html)
            implements DocumentationTarget {

        @Override
        public @NotNull Pointer<? extends DocumentationTarget> createPointer() {
            return Pointer.hardPointer(this);
        }

        @Override
        public @NotNull TargetPresentation computePresentation() {
            return TargetPresentation.builder("@" + target.rule()).presentation();
        }

        @Override
        public @NonNull DocumentationResult computeDocumentation() {
            return DocumentationResult.documentation(html);
        }
    }
}
