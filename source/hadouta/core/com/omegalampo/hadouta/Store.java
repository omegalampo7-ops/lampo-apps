package com.omegalampo.hadouta;

/** Tiny key/value persistence, backed by SharedPreferences on Android. */
public interface Store {
    String get(String key, String def);
    void set(String key, String value);
}
