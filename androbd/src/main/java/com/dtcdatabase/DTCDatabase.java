package com.dtcdatabase;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.json.JSONObject;

/**
 * DTC Database Helper for Android
 *
 * Provides access to 28,220+ OBD-II diagnostic trouble codes including
 * generic SAE J2012 standard codes and manufacturer-specific definitions.
 *
 * Features:
 * - 9,415 generic OBD-II codes
 * - 18,805 manufacturer-specific codes for 33+ brands
 * - Fast lookup with built-in caching
 * - Full-text search capability
 * - Thread-safe singleton pattern
 * - Works completely offline (no network required)
 *
 * Example usage:
 * <pre>
 * DTCDatabase db = DTCDatabase.getInstance(context);
 *
 * // Single code lookup
 * String description = db.getDescription("P0420");
 *
 * // Search for codes
 * List&lt;DTC&gt; results = db.searchByKeyword("oxygen");
 *
 * // Get manufacturer-specific codes
 * List&lt;DTC&gt; fordCodes = db.getManufacturerCodes("FORD");
 * </pre>
 *
 * @author Wal33D
 * @email aquataze@yahoo.com
 */
public class DTCDatabase extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "dtc_codes.db";
    private static final int DATABASE_VERSION = 1;
    private static final String TABLE_NAME = "dtc_definitions";

    // Column names
    private static final String COL_CODE = "code";
    private static final String COL_DESCRIPTION = "description";
    private static final String COL_TYPE = "type";
    private static final String COL_MANUFACTURER = "manufacturer";
    private static final String COL_LOCALE = "locale";
    private static final String COL_IS_GENERIC = "is_generic";

    private Context context;
    private static DTCDatabase instance;
    private String databasePath;
    private volatile String currentLocale = "en";
    private DtcLocaleResolver localeResolver;
    private JSONObject bundledLinguistics;
    private String linguisticOverlayFingerprint = "";

    // Cache for frequently accessed codes (limit to 100 entries)
    private Map<String, String> descriptionCache = new HashMap<>();
    private final Map<String, DTC> definitionCache = new HashMap<>();
    private static final int CACHE_MAX_SIZE = 100;

    /**
     * Get singleton instance of DTCDatabase
     *
     * @param context Android context (will use application context)
     * @return DTCDatabase instance
     */
    public static synchronized DTCDatabase getInstance(Context context) {
        if (instance == null) {
            instance = new DTCDatabase(context.getApplicationContext());
        }
        return instance;
    }

    private DTCDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context;
        this.databasePath = context.getDatabasePath(DATABASE_NAME).getPath();

        // Copy database from assets on first run
        if (!checkDatabase()) {
            copyDatabaseFromAssets();
        }
        JSONObject catalog = new JSONObject();
        try (InputStream input = context.getAssets().open("dtc_translations.json")) {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            catalog = new JSONObject(output.toString("UTF-8"));
        } catch (Exception ignored) { /* Original English definitions remain usable. */ }
        bundledLinguistics = catalog;
        localeResolver = new DtcLocaleResolver(catalog);
    }

    /** Apply only generic translations bound to the exact bundled English source.
     * Caller is the native signed-content pipeline, never a WebView bridge method. */
    public synchronized void setVerifiedLinguisticOverlay(JSONObject dictionaries) throws Exception {
        JSONObject next=new JSONObject(bundledLinguistics.toString());
        JSONObject sources=next.optJSONObject("source_en"), translations=next.optJSONObject("translations");
        if(sources!=null && translations!=null && dictionaries!=null) {
            JSONObject en=dictionaries.optJSONObject("en");
            if(en!=null) for(String locale:new String[]{"fr","ar-DZ"}) {
                JSONObject supplied=dictionaries.optJSONObject(locale), target=translations.optJSONObject(locale);
                if(supplied==null || target==null) continue;
                java.util.Iterator<String> codes=sources.keys();
                while(codes.hasNext()){
                    String code=codes.next(), key="dtc."+code;
                    String candidate=supplied.optString(key,"");
                    if(sources.getString(code).equals(en.optString(key,"")) && !candidate.trim().isEmpty()
                        && candidate.length()<=12000) target.put(code,candidate);
                }
            }
        }
        String fingerprint=next.toString();
        if(!fingerprint.equals(linguisticOverlayFingerprint)){
            localeResolver=new DtcLocaleResolver(next);
            linguisticOverlayFingerprint=fingerprint;
            clearCache();
        }
    }

    /**
     * Check if database file exists
     */
    private boolean checkDatabase() {
        File dbFile = new File(databasePath);
        return dbFile.exists();
    }

    /**
     * Copy database from assets to app's database directory
     */
    private void copyDatabaseFromAssets() {
        try {
            InputStream inputStream = context.getAssets().open(DATABASE_NAME);

            // Ensure parent directory exists
            File dbFile = new File(databasePath);
            dbFile.getParentFile().mkdirs();

            OutputStream outputStream = new FileOutputStream(databasePath);

            byte[] buffer = new byte[8192];
            int length;
            while ((length = inputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, length);
            }

            outputStream.flush();
            outputStream.close();
            inputStream.close();
        } catch (IOException e) {
            throw new RuntimeException("Failed to copy database from assets", e);
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Database is copied from assets, so onCreate is not typically called
        // But we include the schema for reference
        String createTable = "CREATE TABLE IF NOT EXISTS " + TABLE_NAME + " (" +
                COL_CODE + " TEXT NOT NULL, " +
                COL_MANUFACTURER + " TEXT NOT NULL, " +
                COL_DESCRIPTION + " TEXT NOT NULL, " +
                COL_TYPE + " TEXT NOT NULL, " +
                COL_LOCALE + " TEXT NOT NULL DEFAULT 'en', " +
                COL_IS_GENERIC + " BOOLEAN DEFAULT 0, " +
                "PRIMARY KEY (" + COL_CODE + ", " + COL_MANUFACTURER + ", " + COL_LOCALE + "))";
        db.execSQL(createTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Handle database upgrades if needed in future versions
        if (newVersion > oldVersion) {
            copyDatabaseFromAssets();
        }

    }

    /**
     * Get description for a DTC code (generic codes only, current locale)
     *
     * @param code The DTC code (e.g., "P0420", case-insensitive)
     * @return Description or null if not found
     */
    public String getDescription(String code) {
        return getDescription(code, null);
    }

    /**
     * Get description for a DTC code with manufacturer context
     * Falls back to generic if manufacturer-specific not found
     *
     * @param code The DTC code (e.g., "P0420", case-insensitive)
     * @param manufacturer Manufacturer name (e.g., "FORD", null for generic only)
     * @return Description or null if not found
     */
    public synchronized String getDescription(String code, String manufacturer) {
        if (code == null || code.trim().isEmpty()) return null;
        String cacheKey = code.trim().toUpperCase(Locale.ROOT) + ":" + manufacturer + ":" + currentLocale;
        if (descriptionCache.containsKey(cacheKey)) return descriptionCache.get(cacheKey);
        DTC dtc = getDTC(code, manufacturer);
        String description = dtc == null ? null : dtc.description;
        if (description != null && descriptionCache.size() < CACHE_MAX_SIZE) descriptionCache.put(cacheKey, description);
        return description;
    }

    /**
     * Get full DTC object with all information (generic only)
     *
     * @param code The DTC code
     * @return DTC object or null if not found
     */
    public DTC getDTC(String code) {
        return getDTC(code, null);
    }

    /**
     * Get full DTC object with manufacturer context
     * Falls back to generic if manufacturer-specific not found
     *
     * @param code The DTC code
     * @param manufacturer Manufacturer name (null for generic only)
     * @return DTC object or null if not found
     */
    public synchronized DTC getDTC(String code, String manufacturer) {
        if (code == null || code.trim().isEmpty()) return null;
        String cacheKey = code.trim().toUpperCase(Locale.ROOT) + ":"
                + (manufacturer == null ? "" : manufacturer.trim().toUpperCase(Locale.ROOT)) + ":" + currentLocale;
        if (definitionCache.containsKey(cacheKey)) return definitionCache.get(cacheKey);
        DtcLocaleResolver.Definition resolved = localeResolver.resolve(code, manufacturer, currentLocale,
                (normalizedCode, make, locale) -> {
                    String query = "SELECT * FROM " + TABLE_NAME
                            + " WHERE " + COL_CODE + " = ? AND " + COL_MANUFACTURER
                            + " = ? AND " + COL_LOCALE + " = ?";
                    try (Cursor cursor = getReadableDatabase().rawQuery(query,
                            new String[]{normalizedCode, make, locale})) {
                        if (!cursor.moveToFirst()) return null;
                        return new DtcLocaleResolver.Definition(
                                cursor.getString(cursor.getColumnIndexOrThrow(COL_CODE)),
                                cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                                cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                                cursor.getString(cursor.getColumnIndexOrThrow(COL_MANUFACTURER)), locale);
                    }
                });
        DTC result = resolved == null ? null : new DTC(resolved.code, resolved.description,
                resolved.type, resolved.manufacturer, resolved.locale);
        if (result != null && definitionCache.size() < CACHE_MAX_SIZE) definitionCache.put(cacheKey, result);
        return result;
    }

    /** Browsing must remain usable even when a language has no stored DB rows. */
    private String getStoredLocale() {
        for (String locale : DtcLocaleResolver.chain(currentLocale)) {
            try (Cursor cursor = getReadableDatabase().rawQuery(
                    "SELECT 1 FROM " + TABLE_NAME + " WHERE " + COL_LOCALE + " = ? LIMIT 1",
                    new String[]{locale})) {
                if (cursor.moveToFirst()) return locale;
            }
        }
        return "en";
    }

    /**
     * Get multiple codes at once (batch lookup)
     *
     * @param codes List of DTC codes
     * @return Map of code to description (uppercase codes)
     */
    public Map<String, String> getDescriptions(List<String> codes) {
        Map<String, String> results = new HashMap<>();

        if (codes == null || codes.isEmpty()) {
            return results;
        }

        for (String code : codes) {
            String desc = getDescription(code);
            if (desc != null) {
                results.put(code.toUpperCase(), desc);
            }
        }

        return results;
    }

    /**
     * Search codes by keyword in code or description
     *
     * @param keyword Search term (case-insensitive)
     * @return List of matching DTCs (limited to 50 results)
     */
    public List<DTC> searchByKeyword(String keyword) {
        return searchByKeyword(keyword, 50);
    }

    /**
     * Search codes by keyword with custom limit
     * Searches in current locale only
     *
     * @param keyword Search term (case-insensitive)
     * @param limit Maximum number of results
     * @return List of matching DTCs
     */
    public List<DTC> searchByKeyword(String keyword, int limit) {
        List<DTC> results = new ArrayList<>();

        if (keyword == null || keyword.isEmpty()) {
            return results;
        }

        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT * FROM " + TABLE_NAME +
                      " WHERE (" + COL_DESCRIPTION + " LIKE ? OR " + COL_CODE + " LIKE ?) " +
                      " AND " + COL_LOCALE + " = ? LIMIT ?";
        String searchTerm = "%" + keyword + "%";
        Cursor cursor = db.rawQuery(query, new String[]{searchTerm, searchTerm, getStoredLocale(), String.valueOf(limit)});

        while (cursor.moveToNext()) {
            results.add(new DTC(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_CODE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MANUFACTURER))
            ));
        }
        cursor.close();

        return results;
    }

    /**
     * Get codes by type (P, B, C, U)
     *
     * @param type Code type character ('P', 'B', 'C', or 'U')
     * @return List of codes (limited to 100 results)
     */
    public List<DTC> getCodesByType(char type) {
        return getCodesByType(type, 100);
    }

    /**
     * Get codes by type with custom limit
     * Returns codes in current locale only
     *
     * @param type Code type character ('P', 'B', 'C', or 'U')
     * @param limit Maximum number of results
     * @return List of codes
     */
    public List<DTC> getCodesByType(char type, int limit) {
        List<DTC> results = new ArrayList<>();

        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT * FROM " + TABLE_NAME +
                      " WHERE " + COL_TYPE + " = ? AND " + COL_LOCALE + " = ? LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{String.valueOf(type), getStoredLocale(), String.valueOf(limit)});

        while (cursor.moveToNext()) {
            results.add(new DTC(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_CODE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MANUFACTURER))
            ));
        }
        cursor.close();

        return results;
    }

    /**
     * Get manufacturer-specific codes
     *
     * @param manufacturer Manufacturer name (e.g., "FORD", "TOYOTA", case-insensitive)
     * @return List of manufacturer codes (limited to 200 results)
     */
    public List<DTC> getManufacturerCodes(String manufacturer) {
        return getManufacturerCodes(manufacturer, 200);
    }

    /**
     * Get manufacturer-specific codes with custom limit
     * Returns codes in current locale only
     *
     * @param manufacturer Manufacturer name (case-insensitive)
     * @param limit Maximum number of results
     * @return List of manufacturer codes
     */
    public List<DTC> getManufacturerCodes(String manufacturer, int limit) {
        List<DTC> results = new ArrayList<>();

        if (manufacturer == null || manufacturer.isEmpty()) {
            return results;
        }

        SQLiteDatabase db = getReadableDatabase();
        String query = "SELECT * FROM " + TABLE_NAME +
                      " WHERE " + COL_MANUFACTURER + " = ? AND " + COL_LOCALE + " = ? LIMIT ?";
        Cursor cursor = db.rawQuery(query, new String[]{manufacturer.toUpperCase(Locale.ROOT), getStoredLocale(), String.valueOf(limit)});

        while (cursor.moveToNext()) {
            results.add(new DTC(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_CODE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_DESCRIPTION)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                cursor.getString(cursor.getColumnIndexOrThrow(COL_MANUFACTURER))
            ));
        }
        cursor.close();

        return results;
    }

    /**
     * Get database statistics
     *
     * @return Map with statistics (total_codes, generic_codes, manufacturer_codes)
     */
    public Map<String, Integer> getStatistics() {
        Map<String, Integer> stats = new HashMap<>();
        SQLiteDatabase db = getReadableDatabase();

        // Total codes
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_NAME, null);
        if (cursor.moveToFirst()) {
            stats.put("total_codes", cursor.getInt(0));
        }
        cursor.close();

        // Generic codes (no manufacturer)
        cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_NAME +
                           " WHERE " + COL_MANUFACTURER + " IS NULL", null);
        if (cursor.moveToFirst()) {
            stats.put("generic_codes", cursor.getInt(0));
        }
        cursor.close();

        // Manufacturer-specific codes
        cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_NAME +
                           " WHERE " + COL_MANUFACTURER + " IS NOT NULL", null);
        if (cursor.moveToFirst()) {
            stats.put("manufacturer_codes", cursor.getInt(0));
        }
        cursor.close();

        // Count by type
        for (char type : new char[]{'P', 'B', 'C', 'U'}) {
            cursor = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_NAME +
                               " WHERE " + COL_TYPE + " = ?", new String[]{String.valueOf(type)});
            if (cursor.moveToFirst()) {
                stats.put(type + "_codes", cursor.getInt(0));
            }
            cursor.close();
        }

        return stats;
    }

    /**
     * Clear the description cache
     */
    public void clearCache() {
        descriptionCache.clear();
        definitionCache.clear();
    }

    /**
     * Set the current locale for code lookups
     * Clears the cache when locale changes
     *
     * @param locale Locale code (e.g., "en", "es", "de")
     */
    public synchronized void setLocale(String locale) {
        locale = DtcLocaleResolver.normalize(locale);
        if (!locale.equals(this.currentLocale)) {
            this.currentLocale = locale;
            clearCache();
        }
    }

    /**
     * Get the current locale
     *
     * @return Current locale code
     */
    public String getLocale() {
        return currentLocale;
    }

    /**
     * Get code type (P/B/C/U) from code string
     *
     * @param code DTC code
     * @return Code type character or '?' if invalid
     */
    public static char getCodeType(String code) {
        if (code != null && code.length() > 0) {
            return Character.toUpperCase(code.charAt(0));
        }
        return '?';
    }

    /**
     * Format code for display with type name
     *
     * @param code DTC code
     * @return Formatted string like "P0420 (Powertrain)"
     */
    public static String formatCodeWithType(String code) {
        char type = getCodeType(code);
        String typeName;
        switch (type) {
            case 'P': typeName = "Powertrain"; break;
            case 'B': typeName = "Body"; break;
            case 'C': typeName = "Chassis"; break;
            case 'U': typeName = "Network"; break;
            default: typeName = "Unknown"; break;
        }
        return code + " (" + typeName + ")";
    }

    /**
     * DTC Data Class
     *
     * Represents a single diagnostic trouble code with all its information.
     */
    public static class DTC {
        public final String code;
        public final String description;
        public final String type;
        public final String manufacturer;
        public final String descriptionLocale;

        public DTC(String code, String description, String type, String manufacturer) {
            this(code, description, type, manufacturer, "en");
        }

        public DTC(String code, String description, String type, String manufacturer, String locale) {
            this.descriptionLocale = locale;
            this.code = code;
            this.description = description;
            this.type = type;
            this.manufacturer = manufacturer;
        }

        /**
         * Get human-readable type name
         */
        public String getTypeName() {
            if (type == null || type.isEmpty()) {
                return "Unknown";
            }
            switch (type.charAt(0)) {
                case 'P': return "Powertrain";
                case 'B': return "Body";
                case 'C': return "Chassis";
                case 'U': return "Network";
                default: return "Unknown";
            }
        }

        /**
         * Check if this is a generic OBD-II code
         */
        public boolean isGeneric() {
            return manufacturer == null || manufacturer.isEmpty() || "GENERIC".equalsIgnoreCase(manufacturer);
        }

        /**
         * Check if this is a manufacturer-specific code
         */
        public boolean isManufacturerSpecific() {
            return !isGeneric();
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(code).append(" - ").append(description);
            if (manufacturer != null && !manufacturer.isEmpty()) {
                sb.append(" [").append(manufacturer.toUpperCase()).append("]");
            }
            return sb.toString();
        }
    }
}
