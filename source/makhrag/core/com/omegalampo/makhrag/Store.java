package com.omegalampo.makhrag;

/** Tiny key/value store the app persists through. */
public interface Store {
    String get(String key, String def);
    void set(String key, String value);
}
