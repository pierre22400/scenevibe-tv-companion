package com.scenevibe.tvcompanionpoc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.json.JSONObject;

/**
 * TEXT 001 styles are optional data in the verified editorial snapshot.
 * This adapter applies them to the existing manifest model only in memory.
 * Stored manifest bytes and the historical styling remain readable by v48.
 */
final class SubtitleStyle {
    static final double SAFE = 0.05;
    static final int PADDING = 24;
    static final int RADIUS = 12;
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    final int size;
    final String color;
    final boolean italic;
    final String background;
    final double x;
    final double y;

    /** Keep only validated drawing parameters, with positions in the usable travel interval. */
    private SubtitleStyle(int size, String color, boolean italic, String background, double x, double y) {
        this.size = size;
        this.color = color;
        this.italic = italic;
        this.background = background;
        this.x = x;
        this.y = y;
    }

    /** Absent extension means no change. A present extension has exactly the six bounded values. */
    static SubtitleStyle read(JSONObject presentation) {
        if (presentation == null || !presentation.has("subtitle")) return null;
        JSONObject data = presentation.optJSONObject("subtitle");
        if (data == null || data.length() != 5) throw invalid();
        Object size = data.opt("size"), color = data.opt("color"), background = data.opt("background");
        Object italic = data.opt("italic");
        JSONObject position = data.optJSONObject("position");
        if (!(size instanceof Number points) || points.doubleValue() != points.intValue()
                || points.intValue() < 30 || points.intValue() > 76
                || !(color instanceof String ink) || !HEX.matcher(ink).matches()
                || !(background instanceof String fill) || !("transparent".equals(fill) || HEX.matcher(fill).matches())
                || !(italic instanceof Boolean slanted) || position == null || position.length() != 2) throw invalid();
        return new SubtitleStyle(points.intValue(), ink, slanted, fill, unit(position.opt("x")), unit(position.opt("y")));
    }

    /** Reject coercion of strings or non-finite/out-of-bounds fractions. */
    private static double unit(Object value) {
        if (!(value instanceof Number number)) throw invalid();
        double unit = number.doubleValue();
        if (!Double.isFinite(unit) || unit < 0 || unit > 1) throw invalid();
        return unit;
    }

    /** Keep one diagnostic code, without including editorial content. */
    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("INVALID_SUBTITLE_STYLE");
    }

    /** Match Studio's three content-dependent widths in logical 1920×1080 units. */
    static int width(String text) {
        return text.length() <= 120 ? 922 : text.length() <= 260 ? 1344 : 1690;
    }

    /** Map a normalized position to an absolute pixel origin after measuring the actual view. */
    static int origin(int surface, int extent, double position) {
        int margin = (int) Math.round(surface * SAFE);
        return margin + (int) Math.round(Math.max(0, surface - 2 * margin - extent) * position);
    }

    /** Pass historical scenes through by identity and restyle only the corresponding single TEXT. */
    static OverlayManifest project(OverlayManifest original, Map<String, SubtitleStyle> styles) {
        if (styles.isEmpty()) return original;
        List<OverlayManifest.Scene> scenes = new ArrayList<>();
        for (OverlayManifest.Scene scene : original.scenes) {
            SubtitleStyle style = styles.get(scene.id);
            if (style == null) {
                scenes.add(scene);
                continue;
            }
            if (scene.elements.size() != 1 || scene.elements.get(0).type != OverlayManifest.PrimitiveType.TEXT) throw invalid();
            scenes.add(new OverlayManifest.Scene(scene.id, scene.startMs, scene.durationMs,
                    Collections.singletonList(new OverlayManifest.Element(scene.elements.get(0), style))));
        }
        return new OverlayManifest(original.manifestId, original.product, original.sourceId,
                original.clockMode, original.pauseBehavior, scenes);
    }
}
