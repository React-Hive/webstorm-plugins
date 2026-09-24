package com.reacthive.honeystyle;

import com.intellij.lang.documentation.AbstractDocumentationProvider;
import com.intellij.lang.documentation.DocumentationMarkup;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.ecma6.JSStringTemplateExpression;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiManager;
import com.intellij.psi.impl.FakePsiElement;
import com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Documentation for honey at-rules. This class renders it; two entry points use it.
 *
 * <p>Completion items go through this legacy provider: they are plain strings with no PSI, so a
 * {@link FakePsiElement} carries the key across, the approach the platform's live template
 * documentation takes. Editor positions - hover and Ctrl+Q - go through
 * {@link HoneyAtRuleDocumentationTargetProvider} instead, because hover consults target providers
 * first and the legacy {@code getCustomDocumentationElement} was never reached there.
 *
 * <p>The content mirrors honey-style's transformers in {@code packages/react-hive/honey-style/src/css},
 * and the project-specific parts - breakpoints and {@code spacings.base} - are read from the theme.
 */
public final class HoneyAtRuleDocumentationProvider extends AbstractDocumentationProvider {

    private static final int LOOKBACK = 200;

    /**
     * What the pointer is on.
     *
     * @param rule  the at-rule name without the leading {@code @}
     * @param param the parameter token under the pointer, or {@code null} for the rule name itself
     * @param args  when on the rule name, the text inside its parentheses; {@code null} if it has none
     */
    record HoverTarget(@NotNull String rule, @Nullable String param, @Nullable String args) {
    }

    @Override
    public @Nullable PsiElement getDocumentationElementForLookupItem(@NotNull PsiManager psiManager,
                                                                     Object object,
                                                                     @Nullable PsiElement element) {
        if (!(object instanceof String key) || element == null) {
            return null;
        }
        Project project = element.getProject();
        if (HoneyAtRules.byName(key) != null) {
            return new DocElement(element, key, null, null);
        }
        return lookupParamDoc(key, project) == null ? null : new DocElement(element, null, key, null);
    }

    @Override
    public @Nullable String generateDoc(PsiElement element, @Nullable PsiElement originalElement) {
        if (!(element instanceof DocElement doc)) {
            return null;
        }
        Project project = doc.getProject();
        if (doc.rule == null) {
            return doc.param == null ? null : lookupParamDoc(doc.param, project);
        }
        return doc.param == null ? ruleDoc(doc.rule, doc.args, project) : paramDoc(doc.rule, doc.param, project);
    }

    @Override
    public @Nullable String generateHoverDoc(@NotNull PsiElement element, @Nullable PsiElement originalElement) {
        return generateDoc(element, originalElement);
    }

    /** Documentation for an editor position, used by {@link HoneyAtRuleDocumentationTargetProvider}. */
    static @Nullable String render(@NotNull HoverTarget target, @NotNull Project project) {
        return target.param() == null
                ? ruleDoc(target.rule(), target.args(), project)
                : paramDoc(target.rule(), target.param(), project);
    }

    /**
     * Resolves the token under {@code offset}: an {@code @honey-*} name, or a parameter inside an
     * {@code @honey-*} rule's still-open parentheses. Plain CSS at-rules such as {@code @media} and
     * words outside a honey rule's parameters return {@code null}.
     */
    static @Nullable HoverTarget hoverTarget(@NotNull CharSequence text, int offset) {
        TextRange range = tokenRange(text, offset);
        if (range == null) {
            return null;
        }
        String token = range.subSequence(text).toString();
        if (token.startsWith("@")) {
            String name = token.substring(1);
            return HoneyAtRules.byName(name) == null
                    ? null
                    : new HoverTarget(name, null, argsAfter(text, range.getEndOffset()));
        }
        int from = Math.max(0, range.getStartOffset() - LOOKBACK);
        String before = text.subSequence(from, range.getStartOffset()).toString();
        String[] params = HoneyAtRuleCompletionContributor.ruleParams(before);
        if (params == null || HoneyAtRules.byName(params[0]) == null) {
            return null;
        }
        return new HoverTarget(params[0], token, null);
    }

    /** The text inside the parentheses that follow a rule name, or {@code null} if there are none. */
    private static @Nullable String argsAfter(CharSequence text, int from) {
        int i = from;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        if (i >= text.length() || text.charAt(i) != '(') {
            return null;
        }
        int close = i + 1;
        while (close < text.length()) {
            char c = text.charAt(close);
            if (c == '$' && close + 1 < text.length() && text.charAt(close + 1) == '{') {
                int end = skipInterpolation(text, close + 2);
                if (end < 0) {
                    return null;
                }
                close = end;
                continue;
            }
            if (c == ')') {
                return text.subSequence(i + 1, close).toString();
            }
            if (c == '{' || c == ';') {
                return null;
            }
            close++;
        }
        return null;
    }

    /** @return the index just past the {@code }} closing an interpolation, or -1 if it never closes */
    private static int skipInterpolation(CharSequence text, int from) {
        int depth = 1;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }

    private static @Nullable TextRange tokenRange(CharSequence text, int offset) {
        if (offset < 0 || offset > text.length()) {
            return null;
        }
        int start = offset;
        while (start > 0 && isTokenChar(text.charAt(start - 1))) {
            start--;
        }
        int end = offset;
        while (end < text.length() && isTokenChar(text.charAt(end))) {
            end++;
        }
        return start < end ? new TextRange(start, end) : null;
    }

    private static boolean isTokenChar(char c) {
        return Character.isLetterOrDigit(c) || c == '@' || c == '-' || c == ':' || c == '.' || c == '_';
    }

    /**
     * True for CSS text - a string part of the template, or the injected CSS itself - and false for
     * JS inside a {@code ${...}} interpolation, whose own documentation must not be replaced.
     */
    static boolean inCssText(PsiElement element) {
        JSExpression nearest = PsiTreeUtil.getParentOfType(element, JSExpression.class, false);
        return nearest == null || nearest instanceof JSStringTemplateExpression;
    }

    // --- rules ---------------------------------------------------------------------------------

    /**
     * The definition is two lines - the rule, then what it compiles to - because the platform sizes
     * the popup from the definition's width. Code blocks and sections in the body are not measured,
     * and short text keeps the popup at its 300px floor, so this is what gives the popup room.
     */
    private static @Nullable String ruleDoc(String rule, @Nullable String args, Project project) {
        String written = args == null ? syntax(rule) : "@" + rule + " (" + args.trim() + ")" + tail(rule);
        String compiled = compiledLine(rule, args, project);
        if (written == null || compiled == null) {
            return null;
        }
        Doc doc = new Doc().definition(escape(written) + "<br/>→ " + compiled);
        return switch (rule) {
            case "honey-media" -> mediaBody(doc, project);
            case "honey-stack" -> gapBody(doc, project, "Lays the children out in a column.");
            case "honey-inline" -> gapBody(doc, project, "Lays the children out in a row, centred vertically.");
            case "honey-center" -> centerBody(doc);
            case "honey-if" -> doc
                    .content("Keeps the block when the condition is truthy, and drops it otherwise.")
                    .section("Truthiness", "Dropped for an empty value, <code>false</code> or <code>0</code>."
                            + " Kept for anything else.")
                    .section("Usage", "<code>@honey-if (${isActive}) { … }</code> — the condition is normally"
                            + " an interpolation, evaluated when the style is built.")
                    .build();
            case "honey-ellipsis" -> doc
                    .content("Truncates overflowing text on one line, with an ellipsis. Takes no parameters.")
                    .build();
            case "honey-absolute-fill" -> doc
                    .content("Positions the element to fill its nearest positioned ancestor. Takes no parameters.")
                    .build();
            default -> null;
        };
    }

    private static @Nullable String syntax(String rule) {
        return switch (rule) {
            case "honey-media" -> "@honey-media (token …) { … }";
            case "honey-stack" -> "@honey-stack (gap) { … }";
            case "honey-inline" -> "@honey-inline (gap) { … }";
            case "honey-center" -> "@honey-center (mode);";
            case "honey-if" -> "@honey-if (condition) { … }";
            case "honey-ellipsis" -> "@honey-ellipsis;";
            case "honey-absolute-fill" -> "@honey-absolute-fill;";
            default -> null;
        };
    }

    private static String tail(String rule) {
        return switch (rule) {
            case "honey-center", "honey-ellipsis", "honey-absolute-fill" -> ";";
            default -> " { … }";
        };
    }

    /**
     * What the rule compiles to: for the arguments under the pointer when there are any, otherwise
     * in general. An interpolation is only known when the style is built, so it is described rather
     * than evaluated - any non-empty text would otherwise count as truthy.
     */
    private static @Nullable String compiledLine(String rule, @Nullable String args, Project project) {
        if (args == null) {
            return switch (rule) {
                case "honey-media" -> "@media screen and (min-width | max-width: <i>breakpoint</i>)";
                case "honey-stack" -> "display: flex; flex-direction: column; gap: <i>gap</i>";
                case "honey-inline" -> "display: flex; align-items: center; gap: <i>gap</i>";
                case "honey-center" -> escape(HoneyAtRules.CENTER_DEFAULT);
                case "honey-if" -> "the block when the condition is truthy, nothing otherwise";
                case "honey-ellipsis" -> "white-space: nowrap; overflow: hidden; text-overflow: ellipsis";
                case "honey-absolute-fill" -> "position: absolute; inset: 0";
                default -> null;
            };
        }
        String param = args.trim();
        if (param.contains("${")) {
            String expression = "<code>" + escape(param) + "</code>";
            return switch (rule) {
                case "honey-if" -> "the block when " + expression + " is truthy, decided at runtime";
                case "honey-stack" -> "display: flex; flex-direction: column; gap from " + expression;
                case "honey-inline" -> "display: flex; align-items: center; gap from " + expression;
                default -> "depends on " + expression + ", decided at runtime";
            };
        }
        HoneyThemeService theme = HoneyThemeService.getInstance(project);
        String compiled = HoneyAtRules.compile(rule, param, theme.getBreakpoints(), theme.getSpacingBase());
        if (compiled != null) {
            return escape(compiled);
        }
        return switch (rule) {
            case "honey-media" -> "nothing — no valid token, so the rule <b>and its block</b> are dropped";
            case "honey-stack", "honey-inline" -> "gap: " + escape(param) + " × <code>spacings.base</code>,"
                    + " which is not in the theme";
            default -> null;
        };
    }

    private static String mediaBody(Doc doc, Project project) {
        List<HoneyBreakpoint> breakpoints = HoneyThemeService.getInstance(project).getBreakpoints();
        doc.content("Wraps the block in a media query built from the theme's breakpoints.")
                .section("Breakpoint", "<code>sm</code> or <code>sm:up</code> → <code>min-width</code><br/>"
                        + "<code>sm:down</code> → <code>max-width</code><br/>"
                        + "Both use the breakpoint's value unchanged.")
                .section("Orientation", "<code>portrait</code>, <code>landscape</code>")
                .section("Media type", "<code>all</code>, <code>print</code>, <code>screen</code>,"
                        + " <code>speech</code> — <code>screen</code> when omitted");
        if (!breakpoints.isEmpty()) {
            StringBuilder list = new StringBuilder();
            for (HoneyBreakpoint breakpoint : breakpoints) {
                if (!list.isEmpty()) {
                    list.append(", ");
                }
                list.append("<code>").append(escape(breakpoint.name())).append("</code> ")
                        .append(escape(breakpoint.cssValue()));
            }
            doc.section("In this theme", list.toString());
        }
        return doc
                .section("Several tokens", "Each breakpoint becomes its own query, joined with a comma — an"
                        + " <b>OR</b>. <code>sm:up md:down</code> is not a range; it matches every width.")
                .section("Unknown tokens", "Skipped, with a warning in development builds. With no valid"
                        + " token at all, the rule and its whole block are dropped.")
                .build();
    }

    private static String gapBody(Doc doc, Project project, String summary) {
        Double base = HoneyThemeService.getInstance(project).getSpacingBase();
        String gap = "Optional. A bare number is a multiple of <code>spacings.base</code>";
        if (base != null) {
            gap += " (" + formatNumber(base) + "px here) — <code>2</code> → <code>"
                    + HoneyAtRules.resolveGap("2", base) + "</code>";
        }
        gap += ". A value with a unit, such as <code>12px</code>, is used as-is.";
        return doc.content(summary).section("Gap", gap).build();
    }

    private static String centerBody(Doc doc) {
        StringBuilder modes = new StringBuilder("<i>none</i> → ").append(code(HoneyAtRules.CENTER_DEFAULT));
        for (HoneyAtRules.Mode mode : HoneyAtRules.CENTER_MODES) {
            modes.append("<br/><code>").append(mode.value()).append("</code> → ").append(code(mode.output()));
        }
        return doc
                .content("Centres the element's content.")
                .section("Modes", modes.toString())
                .section("Aliases", "<code>x</code> = <code>horizontal</code>, <code>y</code> = <code>vertical</code>")
                .build();
    }

    // --- parameters ----------------------------------------------------------------------------

    /** A parameter inside a known rule, so {@code block} is only explained within {@code @honey-center}. */
    private static @Nullable String paramDoc(String rule, String param, Project project) {
        return switch (rule) {
            case "honey-media" -> mediaParamDoc(param, project);
            case "honey-center" -> {
                HoneyAtRules.Mode mode = HoneyAtRules.centerMode(param);
                yield mode == null ? null : new Doc()
                        .definition("@honey-center (" + mode.value() + ")")
                        .section("Compiles to", code(mode.output()))
                        .build();
            }
            case "honey-stack", "honey-inline" -> {
                Double base = HoneyThemeService.getInstance(project).getSpacingBase();
                String resolved = HoneyAtRules.resolveGap(param, base);
                yield resolved == null ? null : new Doc()
                        .definition("gap: " + escape(resolved))
                        .content(resolved.equals(param.trim())
                                ? "Used as written."
                                : escape(param.trim()) + " × <code>spacings.base</code>.")
                        .build();
            }
            case "honey-if" -> new Doc()
                    .definition("@honey-if (" + escape(param) + ")")
                    .content(HoneyAtRules.isTruthyCondition(param)
                            ? "Truthy — the block is kept."
                            : "Falsy — the block is dropped.")
                    .build();
            default -> null;
        };
    }

    private static @Nullable String mediaParamDoc(String param, Project project) {
        if (HoneyAtRules.MEDIA_ORIENTATIONS.contains(param)) {
            return new Doc().definition("orientation: " + param)
                    .content("Applies only in " + param + " orientation.").build();
        }
        if (HoneyAtRules.MEDIA_TYPES.contains(param)) {
            return new Doc().definition("media type " + param)
                    .content("Restricts the query to the <code>" + param + "</code> media type.").build();
        }
        return breakpointDoc(param, project);
    }

    /** A completion item carries no rule, so any parameter it could be is looked up. */
    private static @Nullable String lookupParamDoc(String key, Project project) {
        String media = mediaParamDoc(key, project);
        if (media != null) {
            return media;
        }
        HoneyAtRules.Mode mode = HoneyAtRules.centerMode(key);
        return mode == null ? null : paramDoc("honey-center", key, project);
    }

    private static @Nullable String breakpointDoc(String key, Project project) {
        String[] parts = HoneyAtRules.splitBreakpointToken(key);
        String direction = parts[1];
        if (direction != null && !HoneyAtRules.BREAKPOINT_DIRECTIONS.contains(direction)) {
            return null;
        }
        for (HoneyBreakpoint breakpoint : HoneyThemeService.getInstance(project).getBreakpoints()) {
            if (!breakpoint.name().equals(parts[0])) {
                continue;
            }
            Doc doc = new Doc()
                    .definition(escape(HoneyAtRules.mediaQuery(breakpoint, direction)))
                    .content("Breakpoint <code>" + escape(breakpoint.name()) + "</code> is <code>"
                            + escape(breakpoint.cssValue()) + "</code> in the project theme.");
            if (direction == null) {
                doc.section("Direction", "None given, so <code>:up</code> is used.");
            }
            return doc.build();
        }
        return null;
    }

    // --- markup --------------------------------------------------------------------------------

    private static String code(String css) {
        return "<code>" + css + "</code>";
    }

    private static String escape(String text) {
        return StringUtil.escapeXmlEntities(text);
    }

    private static String formatNumber(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    /** Builds documentation in the platform's own markup, so the popup matches built-in docs. */
    private static final class Doc {

        private final StringBuilder html = new StringBuilder();
        private boolean sectionsOpen;

        Doc definition(String code) {
            html.append(DocumentationMarkup.DEFINITION_START).append("<code>").append(code)
                    .append("</code>").append(DocumentationMarkup.DEFINITION_END);
            return this;
        }

        Doc content(String text) {
            html.append(DocumentationMarkup.CONTENT_START).append(text).append(DocumentationMarkup.CONTENT_END);
            return this;
        }

        Doc section(String header, String body) {
            if (!sectionsOpen) {
                html.append(DocumentationMarkup.SECTIONS_START);
                sectionsOpen = true;
            }
            html.append(DocumentationMarkup.SECTION_HEADER_START).append(header).append(':')
                    .append(DocumentationMarkup.SECTION_SEPARATOR).append(body)
                    .append(DocumentationMarkup.SECTION_END);
            return this;
        }

        String build() {
            if (sectionsOpen) {
                html.append(DocumentationMarkup.SECTIONS_END);
            }
            return html.toString();
        }
    }

    /**
     * Carries a rule and parameter so {@link #generateDoc} can describe them.
     *
     * <p>{@code serial} is suppressed because the platform's PSI base classes are incidentally
     * {@link java.io.Serializable}; PSI is never actually serialized.
     */
    @SuppressWarnings("serial")
    private static final class DocElement extends FakePsiElement {

        private final PsiElement context;
        private final @Nullable String rule;
        private final @Nullable String param;
        private final @Nullable String args;

        private DocElement(PsiElement context, @Nullable String rule, @Nullable String param, @Nullable String args) {
            this.context = context;
            this.rule = rule;
            this.param = param;
            this.args = args;
        }

        @Override
        public PsiElement getParent() {
            return context;
        }
    }
}
