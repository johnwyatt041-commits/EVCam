package com.kooo.evcam;

import android.content.SharedPreferences;

import com.kooo.evcam.surround.SurroundExtrinsicAdjustment;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Verifies one-time migration from legacy Xingjian 7 built-in surround calibration (rev < 2)
 * to Galaxy E5 real-car built-in calibration (rev = 2).
 */
public class SurroundBuiltinCalibrationMigrationTest {

    private static final class InMemoryPrefs implements SharedPreferences {
        private final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = data.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @SuppressWarnings("unchecked")
        @Override
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = data.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = data.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new Editor() {
                private final Map<String, Object> pending = new HashMap<>();
                private final Set<String> removals = new HashSet<>();
                private boolean clearAll = false;

                @Override
                public Editor putString(String key, String value) {
                    pending.put(key, value);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor putStringSet(String key, Set<String> values) {
                    pending.put(key, values != null ? new HashSet<>(values) : null);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor putLong(String key, long value) {
                    pending.put(key, value);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor putFloat(String key, float value) {
                    pending.put(key, value);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    removals.remove(key);
                    return this;
                }

                @Override
                public Editor remove(String key) {
                    removals.add(key);
                    pending.remove(key);
                    return this;
                }

                @Override
                public Editor clear() {
                    clearAll = true;
                    pending.clear();
                    removals.clear();
                    return this;
                }

                @Override
                public boolean commit() {
                    if (clearAll) {
                        data.clear();
                    }
                    for (String r : removals) {
                        data.remove(r);
                    }
                    for (Map.Entry<String, Object> e : pending.entrySet()) {
                        if (e.getValue() == null) {
                            data.remove(e.getKey());
                        } else {
                            data.put(e.getKey(), e.getValue());
                        }
                    }
                    return true;
                }

                @Override
                public void apply() {
                    commit();
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }
    }

    @Test
    public void migratesLegacyBuiltinExtrinsicsAndGroundDimensionsOnceWhilePreservingCustomSlot() {
        InMemoryPrefs prefs = new InMemoryPrefs();
        String staleBuiltinJson = SurroundExtrinsicAdjustment.IDENTITY
                .withCamera("front", new SurroundExtrinsicAdjustment.CameraOffset(-10.0f, 2.0f, 0f, 0, -40, 0))
                .toJson();
        String customJson = SurroundExtrinsicAdjustment.IDENTITY
                .withCamera("left", new SurroundExtrinsicAdjustment.CameraOffset(1.5f, 0f, 0f, 0, 0, 0))
                .toJson();

        prefs.edit()
                .putString("surround_extrinsics_builtin_json", staleBuiltinJson)
                .putString("surround_extrinsics_custom_json", customJson)
                .putInt("surround_ground_width_cm", 260)
                .putInt("surround_ground_length_cm", 600)
                .putInt("surround_ground_front_ext_cm", 100)
                .commit();

        AppConfig config = new AppConfig(prefs);

        // First read triggers rev=0 -> rev=2 migration
        assertTrue(config.getSurroundExtrinsicAdjustmentForSlot(AppConfig.SURROUND_CALIBRATION_E5_BUILTIN).isIdentity());
        assertEquals(AppConfig.DEFAULT_SURROUND_GROUND_WIDTH_CM, config.getSurroundGroundWidthCm());
        assertEquals(AppConfig.DEFAULT_SURROUND_GROUND_LENGTH_CM, config.getSurroundGroundLengthCm());
        assertEquals(AppConfig.DEFAULT_SURROUND_GROUND_FRONT_EXT_CM, config.getSurroundGroundFrontExtensionCm());
        assertEquals(AppConfig.CURRENT_SURROUND_BUILTIN_CALIB_REVISION,
                prefs.getInt("surround_builtin_calib_revision", 0));

        // Custom slot extrinsics must remain untouched
        SurroundExtrinsicAdjustment customAdj =
                config.getSurroundExtrinsicAdjustmentForSlot(AppConfig.SURROUND_CALIBRATION_E5_CUSTOM);
        assertFalse(customAdj.isIdentity());
        assertEquals(1.5f, customAdj.getCamera("left").pitchDeg, 1e-4f);

        // Subsequent edits after rev=2 must persist without being wiped
        SurroundExtrinsicAdjustment newTweak = SurroundExtrinsicAdjustment.IDENTITY
                .withCamera("front", new SurroundExtrinsicAdjustment.CameraOffset(0.5f, 0f, 0f, 0, 0, 0));
        config.setSurroundExtrinsicAdjustmentForSlot(AppConfig.SURROUND_CALIBRATION_E5_BUILTIN, newTweak);
        config.setSurroundGroundWidthCm(220);

        AppConfig reloaded = new AppConfig(prefs);
        assertEquals(0.5f, reloaded.getSurroundExtrinsicAdjustmentForSlot(AppConfig.SURROUND_CALIBRATION_E5_BUILTIN)
                .getCamera("front").pitchDeg, 1e-4f);
        assertEquals(220, reloaded.getSurroundGroundWidthCm());
    }
}
