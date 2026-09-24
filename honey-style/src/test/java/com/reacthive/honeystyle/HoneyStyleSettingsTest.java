package com.reacthive.honeystyle;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HoneyStyleSettingsTest {

    private static HoneyStyleSettings settingsWith(List<String> customColors, List<String> colorProps) {
        HoneyStyleSettings settings = new HoneyStyleSettings();
        settings.update(true, true, "theme", List.of(), customColors, colorProps, List.of());
        return settings;
    }

    @Test
    public void colorPropsFallBackToHoneyLayoutDefaults() {
        HoneyStyleSettings settings = settingsWith(List.of(), List.of());
        assertEquals(HoneyStyleSettings.DEFAULT_COLOR_PROPS, settings.getColorProps());
        assertTrue(settings.getColorPropNames().contains("backgroundcolor"));
        assertTrue(settings.getColorPropNames().contains("fill"));
        assertFalse(settings.getColorPropNames().contains("caretcolor"));
    }

    @Test
    public void colorPropsAcceptTheDollarPrefixEitherWay() {
        HoneyStyleSettings settings = settingsWith(List.of(), List.of("$brandColor", "accentColor"));
        assertTrue(settings.getColorPropNames().contains("brandcolor"));
        assertTrue(settings.getColorPropNames().contains("accentcolor"));
        // Configuring props replaces the defaults rather than adding to them.
        assertFalse(settings.getColorPropNames().contains("backgroundcolor"));
    }

    @Test
    public void normalizesPropNames() {
        assertEquals("backgroundcolor", HoneyStyleSettings.normalizeProp("$backgroundColor"));
        assertEquals("fill", HoneyStyleSettings.normalizeProp("  fill  "));
        assertEquals("", HoneyStyleSettings.normalizeProp(null));
        assertEquals("", HoneyStyleSettings.normalizeProp("$"));
    }

    @Test
    public void colorFunctionsDefaultToResolveColorOnly() {
        HoneyStyleSettings settings = settingsWith(List.of(), List.of());
        assertEquals(List.of("resolveColor"), settings.getColorFunctions());
        assertTrue(settings.getColorFunctionNames().contains("resolveColor"));
        // getColor/getContrastColor are portalui's deprecated helpers, not honey-style API.
        assertFalse(settings.getColorFunctionNames().contains("getColor"));
    }

    @Test
    public void parsesCustomColorLines() {
        Map<String, String> colors = settingsWith(
                List.of("brand = #318BFA", "overlay: rgba(0, 0, 0, 0.5)", "  Spaced  =  #FFF  "),
                List.of()).getCustomColorMap();
        assertEquals("#318BFA", colors.get("brand"));
        assertEquals("rgba(0, 0, 0, 0.5)", colors.get("overlay"));
        assertEquals("#FFF", colors.get("spaced"));
    }

    @Test
    public void ignoresMalformedCustomColorLines() {
        Map<String, String> colors = settingsWith(
                List.of("no-separator", "= #318BFA", "trailing =", ""), List.of()).getCustomColorMap();
        assertTrue(colors.isEmpty());
    }
}
