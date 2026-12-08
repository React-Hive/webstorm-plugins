package com.reacthive.honeystyle;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The honey-style at-rule surface, shared by completion and quick documentation.
 *
 * <p>Rule names are part of the library's API and are versioned with it, so they live here.
 * Breakpoints are project configuration and are read from {@code theme.breakpoints} instead.
 */
public final class HoneyAtRules {

    /**
     * @param name        rule name without the leading {@code @}
     * @param takesParams whether the rule reads parameters from its parentheses
     * @param params      short description of accepted parameters, empty when there are none
     * @param expansion   what the rule compiles to
     */
    public record AtRule(@NotNull String name,
                         boolean takesParams,
                         @NotNull String params,
                         @NotNull String expansion) {
    }

    public static final List<AtRule> ALL = List.of(
            new AtRule("honey-media", true,
                    "breakpoint[:up|:down], orientation, media type, dark | light | reduced-motion | hover",
                    "a media query built from theme.breakpoints"),
            new AtRule("honey-stack", true, "gap (optional)",
                    "display: flex; flex-direction: column; gap"),
            new AtRule("honey-inline", true, "gap (optional)",
                    "display: flex; align-items: center; gap"),
            new AtRule("honey-center", true, "horizontal | vertical | block | inline",
                    "display: flex; align-items: center; justify-content: center"),
            new AtRule("honey-if", true, "condition",
                    "the block when the condition is truthy, nothing otherwise"),
            new AtRule("honey-grid", true, "columns | auto-fill, min | auto-fit, min (optional), gap (optional)",
                    "display: grid; grid-template-columns; gap"),
            new AtRule("honey-ellipsis", true, "lines (optional)",
                    "white-space: nowrap; overflow: hidden; text-overflow: ellipsis, or a line clamp"),
            new AtRule("honey-absolute-fill", false, "",
                    "position: absolute; inset: 0"),
            new AtRule("honey-visually-hidden", false, "",
                    "hides the element visually, keeping it readable by screen readers"));

    public static final List<String> MEDIA_ORIENTATIONS = List.of("portrait", "landscape");
    public static final List<String> MEDIA_TYPES = List.of("all", "print", "screen", "speech");
    public static final List<String> BREAKPOINT_DIRECTIONS = List.of("up", "down");

    /**
     * A user-preference or input-capability keyword and the media features it adds to every query.
     *
     * @param value       the token written in the parentheses
     * @param features    media feature name to value
     * @param description what the keyword targets, for documentation
     */
    public record MediaKeyword(@NotNull String value,
                               @NotNull Map<String, String> features,
                               @NotNull String description) {
    }

    /** Mirrors {@code MEDIA_FEATURE_TOKENS} in {@code create-media-at-rule-transformer.ts}. */
    public static final List<MediaKeyword> MEDIA_KEYWORDS = List.of(
            new MediaKeyword("dark", Map.of("prefers-color-scheme", "dark"),
                    "the user prefers a dark color scheme"),
            new MediaKeyword("light", Map.of("prefers-color-scheme", "light"),
                    "the user prefers a light color scheme"),
            new MediaKeyword("reduced-motion", Map.of("prefers-reduced-motion", "reduce"),
                    "the user asked the system to minimise animation"),
            new MediaKeyword("hover", Map.of("hover", "hover", "pointer", "fine"),
                    "the primary pointer is precise and can hover — a mouse or trackpad, not a touch screen"
                            + " that emulates hover on tap"));

    /** The order {@code mediaQuery} in {@code media-query.ts} writes the keyword features in. */
    private static final List<String> MEDIA_FEATURE_ORDER =
            List.of("prefers-color-scheme", "prefers-reduced-motion", "hover", "pointer");

    /** {@code isBreakpointToken} in honey: a letters-only key with an optional direction. */
    private static final Pattern BREAKPOINT_TOKEN = Pattern.compile("(?i)[a-z]+(:up|:down)?");
    /**
     * A parameter value and exactly what honey emits for it.
     *
     * @param value  the token written in the parentheses
     * @param output the declarations it compiles to
     */
    public record Mode(@NotNull String value, @NotNull String output) {
    }

    /** {@code @honey-center} with no parameter. */
    public static final String CENTER_DEFAULT = "display: flex; align-items: center; justify-content: center";

    /** Mirrors {@code transform-center-at-rule.ts}, including its {@code x} / {@code y} aliases. */
    public static final List<Mode> CENTER_MODES = List.of(
            new Mode("horizontal", "display: flex; justify-content: center"),
            new Mode("vertical", "display: flex; align-items: center"),
            new Mode("block", "display: block; text-align: center"),
            new Mode("inline", "display: inline-flex; align-items: center; justify-content: center"),
            new Mode("x", "display: flex; justify-content: center"),
            new Mode("y", "display: flex; align-items: center"));
    public static final List<String> IF_VALUES = List.of("true", "false");

    /** {@code @honey-grid}'s responsive modes: as many columns as fit, each at least the given width. */
    public static final List<String> GRID_MODES = List.of("auto-fill", "auto-fit");

    /** {@code isPositiveIntegerParam} in honey: a line or column count, in plain digits. */
    private static final Pattern POSITIVE_INTEGER = Pattern.compile("[1-9]\\d*");

    /** {@code @honey-ellipsis} with no parameter, or with one that is not a line count. */
    public static final String ELLIPSIS_SINGLE_LINE = "white-space: nowrap; overflow: hidden; text-overflow: ellipsis";

    /**
     * Mirrors {@code transform-visually-hidden-at-rule.ts}. The spacing pass that runs after it turns
     * {@code padding: 0} into {@code 0px}.
     */
    public static final String VISUALLY_HIDDEN = "position: absolute; width: 1px; height: 1px; margin: -1px; "
            + "padding: 0px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; border: 0";

    private HoneyAtRules() {
    }

    public static @Nullable MediaKeyword mediaKeyword(@Nullable String value) {
        for (MediaKeyword keyword : MEDIA_KEYWORDS) {
            if (keyword.value().equals(value)) {
                return keyword;
            }
        }
        return null;
    }

    /** Whether a parameter is a line or column count, as {@code isPositiveIntegerParam} decides. */
    public static boolean isPositiveInteger(@NotNull String param) {
        return POSITIVE_INTEGER.matcher(param).matches();
    }

    public static @Nullable Mode centerMode(@Nullable String value) {
        if (value == null) {
            return null;
        }
        for (Mode mode : CENTER_MODES) {
            if (mode.value().equals(value)) {
                return mode;
            }
        }
        return null;
    }

    /**
     * {@code @honey-if}'s truthiness, from {@code transform-if-at-rule.ts}: the block is dropped for
     * an empty value, {@code false} or {@code 0}, and kept for anything else.
     */
    public static boolean isTruthyCondition(@Nullable String param) {
        String trimmed = param == null ? "" : param.trim();
        return !trimmed.isEmpty() && !"false".equals(trimmed) && !"0".equals(trimmed);
    }

    /**
     * A {@code gap} param as honey resolves it: a bare number is a multiple of
     * {@code spacings.base} in px, and anything with a unit passes through unchanged.
     *
     * @return the resolved value, or {@code null} when a bare number has no base to scale by
     */
    public static @Nullable String resolveGap(@NotNull String param, @Nullable Double spacingBase) {
        String trimmed = param.trim();
        if (trimmed.matches(".*[a-zA-Z%]$")) {
            return trimmed;
        }
        if (trimmed.matches("-?\\d*\\.?\\d+")) {
            if (spacingBase == null) {
                return null;
            }
            double px = Double.parseDouble(trimmed) * spacingBase;
            return (px == Math.rint(px) ? String.valueOf((long) px) : String.valueOf(px)) + "px";
        }
        return trimmed;
    }

    /**
     * The full query {@code @honey-media} emits for one breakpoint token. honey always writes the
     * media type, defaulting to {@code screen}, so this is never a bare {@code (min-width: ...)}.
     */
    public static @NotNull String mediaQuery(@NotNull HoneyBreakpoint breakpoint, @Nullable String direction) {
        return "@media screen and (" + mediaFeature(breakpoint, direction) + ")";
    }

    /**
     * A port of {@code create-media-at-rule-transformer.ts} and {@code mediaQuery}, so documentation
     * can show exactly what a rule compiles to. Each breakpoint token becomes its own query and the
     * queries are joined with {@code ", "} - an OR - with orientation and media type applied to every
     * one. Without a breakpoint, a media type and an orientation are separate queries, also an OR.
     * Keywords such as {@code dark} narrow every query; on their own they make one {@code screen}
     * query, so a keyword alone does not drop the rule.
     *
     * @param args the text inside the parentheses
     * @return the {@code @media} query, or {@code null} when honey would drop the rule and its block
     */
    public static @Nullable String compileMedia(@NotNull String args, @NotNull List<HoneyBreakpoint> breakpoints) {
        String orientation = null;
        String mediaType = null;
        Map<String, String> features = new HashMap<>();
        List<String> widths = new ArrayList<>();
        for (String token : args.trim().split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (MEDIA_ORIENTATIONS.contains(token)) {
                orientation = token;
                continue;
            }
            if (MEDIA_TYPES.contains(token)) {
                mediaType = token;
                continue;
            }
            MediaKeyword keyword = mediaKeyword(token);
            if (keyword != null) {
                features.putAll(keyword.features());
                continue;
            }
            if (!BREAKPOINT_TOKEN.matcher(token).matches()) {
                continue;
            }
            int colon = token.indexOf(':');
            String key = colon < 0 ? token : token.substring(0, colon);
            String direction = colon < 0 ? "up" : token.substring(colon + 1);
            HoneyBreakpoint breakpoint = breakpointNamed(breakpoints, key);
            // Unknown keys are skipped, and the direction comparison is case-sensitive, as in honey.
            if (breakpoint == null || !BREAKPOINT_DIRECTIONS.contains(direction)) {
                continue;
            }
            widths.add(mediaFeature(breakpoint, direction));
        }

        List<String> queries = new ArrayList<>();
        if (!widths.isEmpty()) {
            for (String width : widths) {
                queries.add(query(mediaType, width, orientation, features));
            }
        } else {
            if (mediaType != null) {
                queries.add(query(mediaType, null, null, features));
            }
            if (orientation != null) {
                queries.add(query(null, null, orientation, features));
            }
            if (queries.isEmpty() && !features.isEmpty()) {
                queries.add(query(null, null, null, features));
            }
        }
        return queries.isEmpty() ? null : "@media " + String.join(", ", queries);
    }

    private static String query(@Nullable String mediaType,
                                @Nullable String width,
                                @Nullable String orientation,
                                @NotNull Map<String, String> features) {
        StringBuilder query = new StringBuilder(mediaType == null ? "screen" : mediaType);
        if (width != null) {
            query.append(" and (").append(width).append(')');
        }
        if (orientation != null) {
            query.append(" and (orientation: ").append(orientation).append(')');
        }
        for (String feature : MEDIA_FEATURE_ORDER) {
            String value = features.get(feature);
            if (value != null) {
                query.append(" and (").append(feature).append(": ").append(value).append(')');
            }
        }
        return query.toString();
    }

    private static @Nullable HoneyBreakpoint breakpointNamed(List<HoneyBreakpoint> breakpoints, String name) {
        for (HoneyBreakpoint breakpoint : breakpoints) {
            if (breakpoint.name().equals(name)) {
                return breakpoint;
            }
        }
        return null;
    }

    /**
     * What a whole rule compiles to, for the rule under the pointer.
     *
     * @return the declarations or query, or {@code null} when it cannot be worked out - a gap that is
     *         a bare number with no {@code spacings.base} to scale it by
     */
    public static @Nullable String compile(@NotNull String rule,
                                           @Nullable String args,
                                           @NotNull List<HoneyBreakpoint> breakpoints,
                                           @Nullable Double spacingBase) {
        String param = args == null ? "" : args.trim();
        return switch (rule) {
            case "honey-media" -> compileMedia(param, breakpoints);
            case "honey-stack" -> withGap("display: flex; flex-direction: column", param, spacingBase);
            case "honey-inline" -> withGap("display: flex; align-items: center", param, spacingBase);
            case "honey-center" -> {
                if (param.isEmpty()) {
                    yield CENTER_DEFAULT;
                }
                Mode mode = centerMode(param);
                yield mode == null ? CENTER_DEFAULT : mode.output();
            }
            case "honey-if" -> isTruthyCondition(param) ? "the block, unchanged" : "nothing - the block is dropped";
            case "honey-grid" -> compileGrid(param, spacingBase);
            case "honey-ellipsis" -> isPositiveInteger(param)
                    ? "display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: " + param
                    + "; overflow: hidden"
                    : ELLIPSIS_SINGLE_LINE;
            case "honey-absolute-fill" -> "position: absolute; inset: 0";
            case "honey-visually-hidden" -> VISUALLY_HIDDEN;
            default -> null;
        };
    }

    /**
     * A port of {@code transform-grid-at-rule.ts}: a column count or a responsive mode with its
     * minimum width, then an optional gap. Anything it cannot read leaves only {@code display: grid}.
     *
     * @return the declarations, or {@code null} when a bare-number gap has no spacing base
     */
    private static @Nullable String compileGrid(String param, @Nullable Double spacingBase) {
        String base = "display: grid";
        if (param.isEmpty()) {
            return base;
        }
        List<String> parts = splitTopLevelCommas(param);
        String first = parts.getFirst();
        String columns;
        String gap;
        if (isPositiveInteger(first)) {
            columns = "repeat(" + first + ", minmax(0, 1fr))";
            gap = parts.size() > 1 ? parts.get(1) : "";
        } else if (GRID_MODES.contains(first) && parts.size() > 1 && !parts.get(1).isEmpty()) {
            columns = "repeat(" + first + ", minmax(" + parts.get(1) + ", 1fr))";
            gap = parts.size() > 2 ? parts.get(2) : "";
        } else {
            return base;
        }
        return withGap(base + "; grid-template-columns: " + columns, gap, spacingBase);
    }

    /** {@code splitTopLevelCommas} in honey: a comma inside {@code min(100%, 200px)} is not a separator. */
    static @NotNull List<String> splitTopLevelCommas(@NotNull String input) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '(') {
                depth++;
            } else if (ch == ')') {
                depth--;
            } else if (ch == ',' && depth == 0) {
                parts.add(input.substring(start, i).trim());
                start = i + 1;
            }
        }
        parts.add(input.substring(start).trim());
        return parts;
    }

    private static @Nullable String withGap(String base, String param, @Nullable Double spacingBase) {
        if (param.isEmpty()) {
            return base;
        }
        String gap = resolveGap(param, spacingBase);
        return gap == null ? null : base + "; gap: " + gap;
    }

    public static @Nullable AtRule byName(@Nullable String name) {
        if (name == null) {
            return null;
        }
        for (AtRule rule : ALL) {
            if (rule.name().equals(name)) {
                return rule;
            }
        }
        return null;
    }

    /**
     * The media feature a breakpoint token compiles to. {@code up} is the default direction, and
     * neither direction adjusts the boundary - honey-style emits the raw value for both.
     */
    public static @NotNull String mediaFeature(@NotNull HoneyBreakpoint breakpoint, @Nullable String direction) {
        String property = "down".equals(direction) ? "max-width" : "min-width";
        return property + ": " + breakpoint.cssValue();
    }

    /**
     * Splits {@code sm:up} into its breakpoint key and direction.
     */
    public static String @NotNull [] splitBreakpointToken(@NotNull String token) {
        int colon = token.indexOf(':');
        return colon < 0
                ? new String[]{token, null}
                : new String[]{token.substring(0, colon), token.substring(colon + 1).toLowerCase(Locale.ROOT)};
    }
}
