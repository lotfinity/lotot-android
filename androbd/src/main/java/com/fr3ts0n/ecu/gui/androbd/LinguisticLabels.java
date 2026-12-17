package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import android.content.res.Configuration;
import org.json.JSONObject;

final class LinguisticLabels {
    // Populated exclusively from ContentOtaStore's verified, compatible envelope.
    private static volatile JSONObject dictionaries = new JSONObject();
    static void acceptVerified(String payload, Context context) throws Exception {
        JSONObject root = payload.isEmpty() ? new JSONObject() : new JSONObject(payload);
        JSONObject next = root.optBoolean("withdrawn") ? null : root.optJSONObject("dictionaries");
        com.dtcdatabase.DTCDatabase.getInstance(context).setVerifiedLinguisticOverlay(next);
        dictionaries = next == null ? new JSONObject() : next;
    }
    static String text(Context context, int resource, Object... args) {
        String fallback = args.length == 0 ? context.getString(resource) : context.getString(resource,args);
        try {
            String key = "native." + context.getResources().getResourceEntryName(resource);
            String locale = SettingsActivity.getResolvedLanguage(context);
            JSONObject current = dictionaries;
            JSONObject en = current.optJSONObject("en"), localized = current.optJSONObject(locale);
            if (en == null || localized == null) return fallback;
            Configuration config = new Configuration(context.getResources().getConfiguration());
            config.setLocale(Locale.ENGLISH);
            String source = context.createConfigurationContext(config).getString(resource);
            String candidate = localized.optString(key,"");
            // Exact English source binding; format type and multiplicity cannot drift.
            if (!source.equals(en.optString(key,"")) || candidate.trim().isEmpty()
                    || candidate.length()>12000 || !formatTokens(source).equals(formatTokens(candidate))) return fallback;
            return args.length == 0 ? candidate : String.format(Locale.forLanguageTag(locale),candidate,args);
        } catch (Exception e) { return fallback; }
    }
    private static List<String> formatTokens(String value) {
        List<String> result=new ArrayList<>();
        java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("%(?:[0-9]+\\$)?[-#+ 0,(]*[0-9]*(?:\\.[0-9]+)?[a-zA-Z]|%%|\\{[A-Za-z0-9_]+\\}").matcher(value);
        while(matcher.find()) result.add(matcher.group());
        java.util.Collections.sort(result);
        return result;
    }

    static String measurement(Context context, String id) {
        switch (id) {
            case "rpm": return text(context, R.string.ling_measure_rpm);
            case "speed": return text(context, R.string.ling_measure_speed);
            case "coolant": return text(context, R.string.ling_measure_coolant);
            case "map": return text(context, R.string.ling_measure_map);
            case "maf": return text(context, R.string.ling_measure_maf);
            case "voltage": return text(context, R.string.ling_measure_voltage);
            case "fuel_rate": return text(context, R.string.ling_measure_fuel_rate);
            case "load": return text(context, R.string.ling_measure_load);
            case "iat": return text(context, R.string.ling_measure_iat);
            case "throttle": return text(context, R.string.ling_measure_throttle);
            default: return id;
        }
    }
    static String measurements(Context context,List<String> ids) {
        List<String> labels = new ArrayList<>();
        for(String id:ids) labels.add(measurement(context,id));
        return String.join(", ",labels);
    }
}
