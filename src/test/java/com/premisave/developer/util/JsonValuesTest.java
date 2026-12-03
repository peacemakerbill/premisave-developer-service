package com.premisave.developer.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonValuesTest {

    @Test
    void anObjectBecomesATypedCopy() {
        Map<Object, Object> source = new LinkedHashMap<>();
        source.put("a", 1);
        source.put(2, "two");
        Map<String, Object> out = JsonValues.asMap(source);
        assertEquals(1, out.get("a"));
        assertEquals("two", out.get("2"));
        source.put("b", 3);
        assertTrue(!out.containsKey("b"));
    }

    @Test
    void anythingElseReadsAsEmpty() {
        assertTrue(JsonValues.asMap(null).isEmpty());
        assertTrue(JsonValues.asMap("text").isEmpty());
        assertTrue(JsonValues.asMap(List.of(1)).isEmpty());
        assertTrue(JsonValues.asMaps(null).isEmpty());
        assertTrue(JsonValues.asMaps(Map.of()).isEmpty());
    }

    @Test
    void aListKeepsOnlyItsObjects() {
        List<Map<String, Object>> out = JsonValues.asMaps(List.of(Map.of("id", "x"), "stray", 5, Map.of("id", "y")));
        assertEquals(2, out.size());
        assertEquals("x", out.get(0).get("id"));
        assertEquals("y", out.get(1).get("id"));
    }

    @Test
    void detailsBecomeTextOnly() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("field", "tax");
        row.put("limit", 5);
        row.put("note", null);
        List<Map<String, String>> out = JsonValues.asTextMaps(List.of(row));
        assertEquals("tax", out.get(0).get("field"));
        assertEquals("5", out.get(0).get("limit"));
        assertEquals(null, out.get(0).get("note"));
        assertTrue(out.get(0).containsKey("note"));
    }
}
