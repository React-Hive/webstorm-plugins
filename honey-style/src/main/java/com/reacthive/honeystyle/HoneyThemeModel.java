package com.reacthive.honeystyle;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Everything the plugin reads out of the project's theme sources.
 *
 * @param palette     color paths
 * @param breakpoints breakpoint keys in declaration order, used by {@code @honey-media}
 * @param spacingBase {@code spacings.base}, which scales a bare-number gap; {@code null} if absent
 */
public record HoneyThemeModel(@NotNull HoneyPalette palette,
                              @NotNull List<HoneyBreakpoint> breakpoints,
                              @Nullable Double spacingBase) {

    public static final HoneyThemeModel EMPTY = new HoneyThemeModel(HoneyPalette.EMPTY, List.of(), null);

    public boolean isEmpty() {
        return palette.isEmpty() && breakpoints.isEmpty();
    }
}
