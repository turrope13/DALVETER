package ru.dikora.app.data.map;

import com.google.openlocationcode.OpenLocationCode;
import java.util.Locale;
import java.util.regex.Pattern;

/** Offline adapter for full, unpadded Plus Codes; no geocoding or location acquisition. */
public final class FieldPlusCode {
    private static final Pattern FULL = Pattern.compile("[23456789CFGHJMPQRVWX]{8}\\+[23456789CFGHJMPQRVWX]{2,7}");
    private FieldPlusCode() {}

    public static String encode(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) return null;
        return OpenLocationCode.encode(latitude, longitude, 10);
    }

    public static OpenLocationCode.CodeArea decode(String raw) {
        if (raw == null || raw.length() > 32) return null;
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (!FULL.matcher(code).matches() || !OpenLocationCode.isFullCode(code)) return null;
        return OpenLocationCode.decode(code);
    }
}
