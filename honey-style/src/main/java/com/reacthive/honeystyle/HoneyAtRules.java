package com.reacthive.honeystyle;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
                    "breakpoint[:up|:down], orientation, media type",
                    "a media query built from theme.breakpoints"),
            new AtRule("honey-stack", true, "gap (optional)",
                    "display: flex; flex-direction: column; gap"),
            new AtRule("honey-inline", true, "gap (optional)",
                    "display: flex; align-items: center; gap"),
            new AtRule("honey-center", true, "horizontal | vertical | block | inline",
                    "display: flex; align-items: center; justify-content: center"),
            new AtRule("honey-if", true, "condition",
                    "the block when the condition is truthy, nothing otherwise"),
            new AtRule("honey-ellipsis", false, "",
                    "white-space: nowrap; overflow: hidden; text-overflow: ellipsis"),
            new AtRule("honey-absolute-fill", false, "",
                    "position: absolute; inset: 0"));

    public static final List<String> MEDIA_ORIENTATIONS = List.of("portrait", "landscape");
    public static final List<String> MEDIA_TYPES = List.of("all", "print", "screen", "speech");
    public static final List<String> BREAKPOINT_DIRECTIONS = List.of("up", "down");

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

    private HoneyAtRules() {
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
     *
     * @param args the text inside the parentheses
     * @return the {@code @media} query, or {@code null} when honey would drop the rule and its block
     */
    public static @Nullable String compileMedia(@NotNull String args, @NotNull List<HoneyBreakpoint> breakpoints) {
        String orientation = null;
        String mediaType = null;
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
                queries.add(query(mediaType, width, orientation));
            }
        } else {
            if (mediaType != null) {
                queries.add(query(mediaType, null, null));
            }
            if (orientation != null) {
                queries.add(query(null, null, orientation));
            }
        }
        return queries.isEmpty() ? null : "@media " + String.join(", ", queries);
    }

    private static String query(@Nullable String mediaType, @Nullable String width, @Nullable String orientation) {
        StringBuilder query = new StringBuilder(mediaType == null ? "screen" : mediaType);
        if (width != null) {
            query.append(" and (").append(width).append(')');
        }
        if (orientation != null) {
            query.append(" and (orientation: ").append(orientation).append(')');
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
            case "honey-ellipsis" -> "white-space: nowrap; overflow: hidden; text-overflow: ellipsis";
            case "honey-absolute-fill" -> "position: absolute; inset: 0";
            default -> null;
        };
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
