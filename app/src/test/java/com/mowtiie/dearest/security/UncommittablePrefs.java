package com.mowtiie.dearest.security;

import android.content.SharedPreferences;

import java.util.Map;
import java.util.Set;

/** Changes the values in memory but reports the first write as not saved, as a full disk does. */
final class UncommittablePrefs implements SharedPreferences {

    private final SharedPreferences real;
    private boolean failed;

    UncommittablePrefs(SharedPreferences real) {
        this.real = real;
    }

    @Override public Map<String, ?> getAll() { return real.getAll(); }
    @Override public String getString(String k, String d) { return real.getString(k, d); }
    @Override public Set<String> getStringSet(String k, Set<String> d) { return real.getStringSet(k, d); }
    @Override public int getInt(String k, int d) { return real.getInt(k, d); }
    @Override public long getLong(String k, long d) { return real.getLong(k, d); }
    @Override public float getFloat(String k, float d) { return real.getFloat(k, d); }
    @Override public boolean getBoolean(String k, boolean d) { return real.getBoolean(k, d); }
    @Override public boolean contains(String k) { return real.contains(k); }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}

    @Override
    public Editor edit() {
        Editor edit = real.edit();
        return new Editor() {
            @Override public Editor putString(String k, String v) { edit.putString(k, v); return this; }
            @Override public Editor putStringSet(String k, Set<String> v) { edit.putStringSet(k, v); return this; }
            @Override public Editor putInt(String k, int v) { edit.putInt(k, v); return this; }
            @Override public Editor putLong(String k, long v) { edit.putLong(k, v); return this; }
            @Override public Editor putFloat(String k, float v) { edit.putFloat(k, v); return this; }
            @Override public Editor putBoolean(String k, boolean v) { edit.putBoolean(k, v); return this; }
            @Override public Editor remove(String k) { edit.remove(k); return this; }
            @Override public Editor clear() { edit.clear(); return this; }
            @Override public void apply() { edit.apply(); }
            @Override public boolean commit() {
                boolean saved = edit.commit();
                if (failed) return saved;
                failed = true;
                return false;
            }
        };
    }
}
