package com.premisave.developer.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the pieces of a parsed JSON document without casting. A reply from the wallet service or a sign in provider
 * arrives as Objects, and a cast such as (Map<String, Object>) cannot be checked by the compiler. These helpers look at
 * each entry and build a typed copy instead, so a field of an unexpected shape reads as empty and never as a
 * ClassCastException further on.
 */
public final class JsonValues {

    private JsonValues() {}

    /** The value as a map with text keys, or an empty map when it is not an object. The result is a copy. */
    public static Map<String, Object> asMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return Map.of();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }

    /** The objects in a list, or an empty list when the value is not a list. Entries that are not objects are left out. */
    public static List<Map<String, Object>> asMaps(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?>) {
                out.add(asMap(o));
            }
        }
        return out;
    }

    /** The objects in a list with every key and value as text, or an empty list when the value is not a list. */
    public static List<Map<String, String>> asTextMaps(Object value) {
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, Object> m : asMaps(value)) {
            Map<String, String> row = new LinkedHashMap<>();
            m.forEach((k, v) -> row.put(k, v == null ? null : String.valueOf(v)));
            out.add(row);
        }
        return out;
    }
}
