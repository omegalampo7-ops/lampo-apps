package com.omegalampo.makhrag;

import android.content.SharedPreferences;

public class PrefsStore implements Store {
    private final SharedPreferences sp;
    public PrefsStore(SharedPreferences sp) { this.sp = sp; }
    public String get(String key, String def) { return sp.getString(key, def); }
    public void set(String key, String value) { sp.edit().putString(key, value).apply(); }
}
