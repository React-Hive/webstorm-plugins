package com.reacthive.honeystyle;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
                    "breakpoint[:up|:down], orientation, media type, dark | light | reduced-motion | hover | touch",
                    "a media query built from theme.breakpoints"),
            new AtRule("honey-stack", true,
                    "gap (optional), start | center | end | stretch | top | middle | bottom | between | around | evenly | wrap",
                    "display: flex; flex-direction: column; gap"),
            new AtRule("honey-inline", true,
                    "gap (optional), start | center | end | between | around | evenly | top | middle | bottom | stretch | baseline | wrap",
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
            new AtRule("honey-size", true, "width, height (optional), circle (optional)",
                    "width; height, plus border-radius: 50%; flex-shrink: 0 for a circle"),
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
                            + " that emulates hover on tap"),
            new MediaKeyword("touch", Map.of("pointer", "coarse"),
                    "the primary pointer is a finger on a touch screen, which wants larger hit areas"));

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

    /**
     * A keyword of {@code @honey-inline} or {@code @honey-stack}, and the declaration it sets.
     *
     * @param value       the keyword written in the parentheses
     * @param property    the property it sets
     * @param cssValue    the value it sets the property to
     * @param description what it does, for documentation
     */
    public record FlexKeyword(@NotNull String value,
                              @NotNull String property,
                              @NotNull String cssValue,
                              @NotNull String description) {

        public @NotNull String declaration() {
            return property + ": " + cssValue;
        }
    }

    /** Mirrors {@code INLINE_KEYWORDS} in {@code transform-inline-at-rule.ts}. */
    public static final List<FlexKeyword> INLINE_KEYWORDS = List.of(
            new FlexKeyword("start", "justify-content", "flex-start", "Places the children at the start of the row."),
            new FlexKeyword("center", "justify-content", "center", "Places the children in the middle of the row."),
            new FlexKeyword("end", "justify-content", "flex-end", "Places the children at the end of the row."),
            new FlexKeyword("between", "justify-content", "space-between",
                    "Spreads the children along the row, the first and last at its ends."),
            new FlexKeyword("around", "justify-content", "space-around",
                    "Spreads the children along the row, with half a space at its ends."),
            new FlexKeyword("evenly", "justify-content", "space-evenly",
                    "Spreads the children along the row, with equal space at its ends."),
            new FlexKeyword("top", "align-items", "flex-start", "Places the children at the top of the row."),
            new FlexKeyword("middle", "align-items", "center", "Centres the children down the row, as by default."),
            new FlexKeyword("bottom", "align-items", "flex-end", "Places the children at the bottom of the row."),
            new FlexKeyword("stretch", "align-items", "stretch", "Stretches the children to the row's height."),
            new FlexKeyword("baseline", "align-items", "baseline",
                    "Lines the children up on their text baseline, in place of centring them."),
            new FlexKeyword("wrap", "flex-wrap", "wrap", "Lets the children wrap onto more rows."));

    /** Mirrors {@code STACK_KEYWORDS} in {@code transform-stack-at-rule.ts}. */
    public static final List<FlexKeyword> STACK_KEYWORDS = List.of(
            new FlexKeyword("start", "align-items", "flex-start", "Places the children at the left of the column."),
            new FlexKeyword("center", "align-items", "center", "Centres the children across the column."),
            new FlexKeyword("end", "align-items", "flex-end", "Places the children at the right of the column."),
            new FlexKeyword("stretch", "align-items", "stretch",
                    "Stretches the children across the column, as by default."),
            new FlexKeyword("top", "justify-content", "flex-start", "Places the children at the top of the column."),
            new FlexKeyword("middle", "justify-content", "center", "Centres the children down the column."),
            new FlexKeyword("bottom", "justify-content", "flex-end", "Places the children at the bottom of the column."),
            new FlexKeyword("between", "justify-content", "space-between",
                    "Spreads the children down the column, the first and last at its ends."),
            new FlexKeyword("around", "justify-content", "space-around",
                    "Spreads the children down the column, with half a space at its ends."),
            new FlexKeyword("evenly", "justify-content", "space-evenly",
                    "Spreads the children down the column, with equal space at its ends."),
            new FlexKeyword("wrap", "flex-wrap", "wrap", "Lets the children wrap into more columns."));

    /** Bare words a gap may be, so they are not taken for a misspelled keyword. */
    private static final Set<String> WORD_GAP_VALUES =
            Set.of("normal", "inherit", "initial", "unset", "revert", "revert-layer");

    private static final Pattern BARE_WORD = Pattern.compile("[a-zA-Z-]+");

    /** The keywords a rule takes - none for a rule other than {@code @honey-inline} and {@code @honey-stack}. */
    public static @NotNull List<FlexKeyword> flexKeywords(@NotNull String rule) {
        return switch (rule) {
            case "honey-inline" -> INLINE_KEYWORDS;
            case "honey-stack" -> STACK_KEYWORDS;
            default -> List.of();
        };
    }

    public static @Nullable FlexKeyword flexKeyword(@NotNull String rule, @NotNull String value) {
        for (FlexKeyword keyword : flexKeywords(rule)) {
            if (keyword.value().equals(value)) {
                return keyword;
            }
        }
        return null;
    }

    /** {@code @honey-size}'s keyword: a round element that a flex row does not squeeze. */
    public static final String SIZE_CIRCLE = "circle";

    /** What {@code circle} adds after the width and height, as in {@code transform-size-at-rule.ts}. */
    public static final String SIZE_CIRCLE_DECLARATIONS = "border-radius: 50%; flex-shrink: 0";

    /** Bare words a width or height may be, so they are not taken for a misspelled keyword. */
    private static final Set<String> WORD_SIZE_VALUES = Set.of("auto", "min-content", "max-content",
            "fit-content", "stretch", "inherit", "initial", "unset", "revert", "revert-layer");

    private static final Pattern UNITLESS_NUMBER = Pattern.compile("-?\\d*\\.?\\d+");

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
            case "honey-stack", "honey-inline" -> compileFlex(rule, param, spacingBase);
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
            case "honey-size" -> compileSize(param);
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

    /**
     * A port of {@code parseFlexLayoutParams} and the {@code @honey-inline} / {@code @honey-stack}
     * transformers: comma-separated keywords and a gap in any order. A bare word that is neither a
     * keyword nor a CSS-wide value is a misspelled keyword and is skipped, as is a second gap.
     *
     * @return the declarations, or {@code null} when a bare-number gap has no spacing base
     */
    private static @Nullable String compileFlex(String rule, String param, @Nullable Double spacingBase) {
        Map<String, String> declarations = new HashMap<>();
        String gap = "";
        if (!param.isEmpty()) {
            for (String part : splitTopLevelCommas(param)) {
                if (part.isEmpty()) {
                    continue;
                }
                FlexKeyword keyword = flexKeyword(rule, part);
                if (keyword != null) {
                    declarations.put(keyword.property(), keyword.cssValue());
                } else if (!(BARE_WORD.matcher(part).matches() && !WORD_GAP_VALUES.contains(part))
                        && gap.isEmpty()) {
                    gap = part;
                }
            }
        }
        StringBuilder base = new StringBuilder("display: flex");
        List<String> order;
        if (rule.equals("honey-inline")) {
            base.append("; align-items: ").append(declarations.getOrDefault("align-items", "center"));
            order = List.of("justify-content", "flex-wrap");
        } else {
            base.append("; flex-direction: column");
            order = List.of("align-items", "justify-content", "flex-wrap");
        }
        for (String property : order) {
            String value = declarations.get(property);
            if (value != null) {
                base.append("; ").append(property).append(": ").append(value);
            }
        }
        return withGap(base.toString(), gap, spacingBase);
    }

    /**
     * A port of {@code transform-size-at-rule.ts}: one size makes a square, two set the width and
     * height, and {@code circle} anywhere rounds it. Sizes are used as written - the spacing pass
     * leaves {@code width} and {@code height} alone. An unknown bare word and a third size are
     * skipped.
     *
     * @return the declarations, or {@code null} when no size is left - none given, or a unitless
     *         one other than {@code 0}, which honey drops
     */
    static @Nullable String compileSize(String param) {
        List<String> sizes = new ArrayList<>();
        boolean circle = false;
        if (!param.isEmpty()) {
            for (String part : splitTopLevelCommas(param)) {
                if (part.equals(SIZE_CIRCLE)) {
                    circle = true;
                } else if (!(BARE_WORD.matcher(part).matches() && !WORD_SIZE_VALUES.contains(part))
                        && sizes.size() < 2 && !part.isEmpty()) {
                    sizes.add(part);
                }
            }
        }
        if (sizes.isEmpty()) {
            return null;
        }
        for (String size : sizes) {
            if (UNITLESS_NUMBER.matcher(size).matches() && Double.parseDouble(size) != 0) {
                return null;
            }
        }
        String width = sizes.getFirst();
        String height = sizes.size() > 1 ? sizes.get(1) : width;
        return "width: " + width + "; height: " + height + (circle ? "; " + SIZE_CIRCLE_DECLARATIONS : "");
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
