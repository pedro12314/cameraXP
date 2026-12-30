package com.example.ui.camera

import android.content.Context
import android.content.SharedPreferences

/**
 * Robust, persistent settings storage using SharedPreferences.
 * Ensures all user configurations (language, visual style, colors, resolution, etc.)
 * are preserved across application restarts and lifecycle events.
 */
object CameraPreferences {
    private const val PREFS_NAME = "cameraxp_preferences"

    private const val KEY_LANGUAGE = "pref_language"
    private const val KEY_ACCENT_COLOR = "pref_accent_color"
    private const val KEY_VISUAL_STYLE = "pref_visual_style"
    private const val KEY_WATERMARK = "pref_watermark"
    private const val KEY_STABILIZATION = "pref_stabilization"
    private const val KEY_PHOTO_HORIZON_LEVEL = "pref_photo_horizon_level"
    private const val KEY_VOICE_SHUTTER = "pref_voice_shutter"
    private const val KEY_SEAMLESS_ZOOM = "pref_seamless_zoom_v2"
    private const val KEY_GEMINI_RAW = "pref_gemini_raw_v2"
    private const val KEY_MEGAPIXELS = "pref_megapixels"
    private const val KEY_RESOLUTION = "pref_resolution"
    private const val KEY_FPS = "pref_fps"
    private const val KEY_SLOWMO_RESOLUTION = "pref_slowmo_resolution"
    private const val KEY_SLOWMO_FPS = "pref_slowmo_fps"
    private const val KEY_FLASH_MODE = "pref_flash_mode"
    private const val KEY_GRID = "pref_grid"
    private const val KEY_FILTER = "pref_filter"
    private const val KEY_FOCUS_PEAKING = "pref_focus_peaking"
    private const val KEY_FOCUS_PEAKING_COLOR = "pref_focus_peaking_color"
    private const val KEY_ASPECT_RATIO = "pref_aspect_ratio"

    private fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getLanguage(context: Context): String {
        return prefs(context).getString(KEY_LANGUAGE, "Italiano") ?: "Italiano"
    }

    fun setLanguage(context: Context, language: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun getAccentColor(context: Context): Long {
        return prefs(context).getLong(KEY_ACCENT_COLOR, 0xFFFFD54FL)
    }

    fun setAccentColor(context: Context, color: Long) {
        prefs(context).edit().putLong(KEY_ACCENT_COLOR, color).apply()
    }

    fun getVisualStyle(context: Context): String {
        return prefs(context).getString(KEY_VISUAL_STYLE, "liquid_glass") ?: "liquid_glass"
    }

    fun setVisualStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_VISUAL_STYLE, style).apply()
    }

    fun isWatermarkEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_WATERMARK, true)
    }

    fun setWatermarkEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WATERMARK, enabled).apply()
    }

    fun isStabilizationEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_STABILIZATION, true)
    }

    fun setStabilizationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_STABILIZATION, enabled).apply()
    }

    // Disattivato di default: livellare l'orizzonte sulla foto richiede crop e seconda compressione JPEG
    fun isPhotoHorizonLevelEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_PHOTO_HORIZON_LEVEL, false)
    }

    fun setPhotoHorizonLevelEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHOTO_HORIZON_LEVEL, enabled).apply()
    }

    fun isSeamlessZoomEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_SEAMLESS_ZOOM, true)
    }

    fun setSeamlessZoomEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SEAMLESS_ZOOM, enabled).apply()
    }

    fun isGeminiRawPipelineEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_GEMINI_RAW, false)
    }

    fun setGeminiRawPipelineEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GEMINI_RAW, enabled).apply()
    }

    fun getMegapixels(context: Context): String {
        return prefs(context).getString(KEY_MEGAPIXELS, "12 MP") ?: "12 MP"
    }

    fun setMegapixels(context: Context, megapixels: String) {
        prefs(context).edit().putString(KEY_MEGAPIXELS, megapixels).apply()
    }

    fun getAspectRatio(context: Context): String {
        return prefs(context).getString(KEY_ASPECT_RATIO, "Full") ?: "Full"
    }

    fun setAspectRatio(context: Context, ratio: String) {
        prefs(context).edit().putString(KEY_ASPECT_RATIO, ratio).apply()
    }

    fun getResolution(context: Context): String {
        return prefs(context).getString(KEY_RESOLUTION, "4K") ?: "4K"
    }

    fun setResolution(context: Context, resolution: String) {
        prefs(context).edit().putString(KEY_RESOLUTION, resolution).apply()
    }

    fun getFps(context: Context): Int {
        return prefs(context).getInt(KEY_FPS, 120)
    }

    fun setFps(context: Context, fps: Int) {
        prefs(context).edit().putInt(KEY_FPS, fps).apply()
    }

    fun getSlowMoResolution(context: Context): String {
        return prefs(context).getString(KEY_SLOWMO_RESOLUTION, "1080p") ?: "1080p"
    }

    fun setSlowMoResolution(context: Context, resolution: String) {
        prefs(context).edit().putString(KEY_SLOWMO_RESOLUTION, resolution).apply()
    }

    fun getSlowMoFps(context: Context): Int {
        return prefs(context).getInt(KEY_SLOWMO_FPS, 450)
    }

    fun setSlowMoFps(context: Context, fps: Int) {
        prefs(context).edit().putInt(KEY_SLOWMO_FPS, fps).apply()
    }

    fun getFlashMode(context: Context): Int {
        return prefs(context).getInt(KEY_FLASH_MODE, 0)
    }

    fun setFlashMode(context: Context, mode: Int) {
        prefs(context).edit().putInt(KEY_FLASH_MODE, mode).apply()
    }

    fun isGridEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_GRID, false)
    }

    fun setGridEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GRID, enabled).apply()
    }

    fun getFilter(context: Context): String {
        return prefs(context).getString(KEY_FILTER, "Normale") ?: "Normale"
    }

    fun setFilter(context: Context, filter: String) {
        prefs(context).edit().putString(KEY_FILTER, filter).apply()
    }

    fun isFocusPeakingEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_FOCUS_PEAKING, false)
    }

    fun setFocusPeakingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FOCUS_PEAKING, enabled).apply()
    }

    fun getFocusPeakingColor(context: Context): Long {
        return prefs(context).getLong(KEY_FOCUS_PEAKING_COLOR, 0xFF00FF66L)
    }

    fun setFocusPeakingColor(context: Context, color: Long) {
        prefs(context).edit().putLong(KEY_FOCUS_PEAKING_COLOR, color).apply()
    }

    private const val KEY_PHOTO_POST_STRENGTH = "pref_photo_post_strength"
    private const val KEY_CHRISTMAS_THEME = "pref_christmas_theme"
    private const val KEY_ENTERED_CODE = "pref_entered_code"
    private const val KEY_AUTO_UPDATE_CHECK = "pref_auto_update_check"
    private const val KEY_APP_ICON = "pref_app_icon"

    fun getPhotoPostStrength(context: Context): Float {
        return prefs(context).getFloat(KEY_PHOTO_POST_STRENGTH, 0.9f)
    }

    fun setPhotoPostStrength(context: Context, strength: Float) {
        prefs(context).edit().putFloat(KEY_PHOTO_POST_STRENGTH, strength).apply()
        PhotoPostProcessor.defaultStrength = strength
    }

    // ---- tema natalizio: riscatto con codice, scadenza al 6 gennaio, blocco definitivo ----
    private const val KEY_XMAS_REDEEMED = "pref_xmas_redeemed"
    private const val KEY_XMAS_EXPIRY_MS = "pref_xmas_expiry_ms"
    const val CHRISTMAS_CODE = "724"

    enum class ChristmasStatus { NOT_REDEEMED, ACTIVE, EXPIRED }
    enum class ChristmasRedeem { SUCCESS, WRONG_CODE, ALREADY_REDEEMED, OUT_OF_SEASON }

    /**
     * Fine della stagione: 6 gennaio alle 23:59:59 locali.
     * Il codice si riscatta dall'1 dicembre al 6 gennaio: dicembre dà il 6 gennaio dell'anno dopo,
     * gennaio (1-6) dà il 6 gennaio dell'anno in corso. Fuori da queste date: null.
     */
    private fun christmasSeasonEndAfter(nowMs: Long): Long? {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH)
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val endYear = when {
            month == java.util.Calendar.DECEMBER -> year + 1
            month == java.util.Calendar.JANUARY && day <= 6 -> year
            else -> return null
        }
        return java.util.Calendar.getInstance().apply {
            set(endYear, java.util.Calendar.JANUARY, 6, 23, 59, 59)
            set(java.util.Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun redeemChristmasCode(context: Context, input: String, nowMs: Long = System.currentTimeMillis()): ChristmasRedeem {
        if (input.trim() != CHRISTMAS_CODE) return ChristmasRedeem.WRONG_CODE
        if (prefs(context).getBoolean(KEY_XMAS_REDEEMED, false)) return ChristmasRedeem.ALREADY_REDEEMED
        val end = christmasSeasonEndAfter(nowMs) ?: return ChristmasRedeem.OUT_OF_SEASON
        prefs(context).edit()
            .putBoolean(KEY_XMAS_REDEEMED, true)
            .putLong(KEY_XMAS_EXPIRY_MS, end)
            .putBoolean(KEY_CHRISTMAS_THEME, true)
            .apply()
        return ChristmasRedeem.SUCCESS
    }

    fun christmasStatus(context: Context, nowMs: Long = System.currentTimeMillis()): ChristmasStatus {
        val p = prefs(context)
        if (!p.getBoolean(KEY_XMAS_REDEEMED, false)) return ChristmasStatus.NOT_REDEEMED
        if (nowMs <= p.getLong(KEY_XMAS_EXPIRY_MS, 0L)) return ChristmasStatus.ACTIVE
        // scaduto: spegne il tema e resta bloccato per sempre
        if (p.getBoolean(KEY_CHRISTMAS_THEME, false)) p.edit().putBoolean(KEY_CHRISTMAS_THEME, false).apply()
        return ChristmasStatus.EXPIRED
    }

    /** Millisecondi che mancano alla scadenza (0 se non attivo). */
    fun christmasRemainingMs(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        val p = prefs(context)
        if (!p.getBoolean(KEY_XMAS_REDEEMED, false)) return 0L
        val end = p.getLong(KEY_XMAS_EXPIRY_MS, 0L)
        return (end - nowMs).coerceAtLeast(0L)
    }

    fun isChristmasThemeEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_CHRISTMAS_THEME, false) &&
            christmasStatus(context) == ChristmasStatus.ACTIVE
    }

    fun setChristmasThemeEnabled(context: Context, enabled: Boolean) {
        // si può accendere solo con il codice riscattato e non scaduto
        if (enabled && christmasStatus(context) != ChristmasStatus.ACTIVE) return
        prefs(context).edit().putBoolean(KEY_CHRISTMAS_THEME, enabled).apply()
    }

    fun getEnteredCode(context: Context): String {
        return prefs(context).getString(KEY_ENTERED_CODE, "") ?: ""
    }

    fun setEnteredCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_ENTERED_CODE, code).apply()
    }

    fun isAutoUpdateCheckEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_AUTO_UPDATE_CHECK, true)
    }

    fun setAutoUpdateCheckEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
    }

    fun getAppIcon(context: Context): String {
        return prefs(context).getString(KEY_APP_ICON, "glossyXP") ?: "glossyXP"
    }

    fun setAppIcon(context: Context, iconId: String) {
        prefs(context).edit().putString(KEY_APP_ICON, iconId).apply()
    }

    private const val KEY_TABLET_DECK_ON_LEFT = "pref_tablet_deck_on_left"

    fun isTabletDeckOnLeft(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TABLET_DECK_ON_LEFT, false)

    fun setTabletDeckOnLeft(context: Context, onLeft: Boolean) {
        prefs(context).edit().putBoolean(KEY_TABLET_DECK_ON_LEFT, onLeft).apply()
    }

    // ---- cornice Gatto Luna: sblocco con codice 683 ----
    private const val KEY_MOON_CAT_UNLOCKED = "pref_moon_cat_frame_unlocked"
    const val MOON_CAT_CODE = "683"

    enum class FrameCodeRedeem { SUCCESS, ALREADY_REDEEMED, WRONG_CODE }

    fun isMoonCatFrameUnlocked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MOON_CAT_UNLOCKED, false)

    fun isFrameUnlocked(context: Context, frame: ProfileFrame): Boolean =
        frame != ProfileFrame.MOON_CAT || isMoonCatFrameUnlocked(context)

    fun redeemMoonCatFrameCode(context: Context, input: String): FrameCodeRedeem {
        if (input.trim() != MOON_CAT_CODE) return FrameCodeRedeem.WRONG_CODE
        if (isMoonCatFrameUnlocked(context)) return FrameCodeRedeem.ALREADY_REDEEMED
        prefs(context).edit().putBoolean(KEY_MOON_CAT_UNLOCKED, true).apply()
        return FrameCodeRedeem.SUCCESS
    }

    // ---- modalità "Animazioni fluide" (PerfTier.override): null = automatico ----
    private const val KEY_SMOOTH_ANIMATIONS = "pref_smooth_animations"

    fun getSmoothAnimationsOverride(context: Context): Boolean? {
        val p = prefs(context)
        return if (p.contains(KEY_SMOOTH_ANIMATIONS)) p.getBoolean(KEY_SMOOTH_ANIMATIONS, false) else null
    }

    fun setSmoothAnimationsOverride(context: Context, enabled: Boolean?) {
        val editor = prefs(context).edit()
        if (enabled == null) editor.remove(KEY_SMOOTH_ANIMATIONS)
        else editor.putBoolean(KEY_SMOOTH_ANIMATIONS, enabled)
        editor.apply()
    }
}

/** "12 MP" -> 12f, "100 MP Ultra" -> 100f, "12.5 MP" -> 12.5f. Null se non c'è alcun numero. */
fun parseMegapixels(value: String): Float? =
    Regex("""\d+(?:[.,]\d+)?""").find(value)?.value?.replace(',', '.')?.toFloatOrNull()

/** 12f -> "12 MP", 12.5f -> "12.5 MP". */
fun formatMegapixels(mp: Float): String =
    (if (mp % 1f == 0f) mp.toInt().toString() else String.format(java.util.Locale.US, "%.1f", mp)) + " MP"

