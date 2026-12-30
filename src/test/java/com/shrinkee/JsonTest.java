package com.shrinkee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonTest {
    @Test
    void readsObjectsArraysAndScalars() throws Exception {
        Object value = Json.parse(" {\"a\":[1,2.5,-3e2,true,false,null,\"x\"],\"b\":{\"c\":{}} } ");
        Map<?, ?> map = (Map<?, ?>) value;
        List<?> list = (List<?>) map.get("a");
        assertEquals(1L, list.get(0));
        assertEquals(2.5, list.get(1));
        assertEquals(-300.0, list.get(2));
        assertEquals(Boolean.TRUE, list.get(3));
        assertEquals(Boolean.FALSE, list.get(4));
        assertNull(list.get(5));
        assertEquals("x", list.get(6));
        assertTrue(((Map<?, ?>) ((Map<?, ?>) map.get("b")).get("c")).isEmpty());
    }

    @Test
    void readsEscapesAndUnicode() throws Exception {
        assertEquals("a\"b\\c/d\b\f\n\r\t", Json.parse("\"a\\\"b\\\\c\\/d\\b\\f\\n\\r\\t\""));
        assertEquals("é€", Json.parse("\"\\u00e9\\u20ac\""));
        assertEquals("😀", Json.parse("\"\\ud83d\\ude00\""));
        assertEquals("Športový deň 日本語", Json.parse("\"Športový deň 日本語\""));
    }

    @Test
    void bigNumbersBecomeDoubles() throws Exception {
        assertEquals(9223372036854775807L, Json.parse("9223372036854775807"));
        assertEquals(9.223372036854775808E18, Json.parse("9223372036854775808"));
        assertEquals(0L, Json.parse("0"));
        assertEquals(-0.5, Json.parse("-0.5"));
        assertEquals(100.0, Json.parse("1E2"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "{", "[1,]", "{\"a\":1,}", "{'a':1}", "[1 2]", "01", "1.", ".5", "+1", "-", "\"abc", "\"\\x\"", "\"\\u12\"",
        "\"\\uZZZZ\"", "tru", "nul", "{\"a\" 1}", "{1:2}", "[1]x", "\"tab\there\"", "1e", "--1", "{\"a\":}"
    })
    void rejectsBrokenInput(String text) {
        assertThrows(Json.ParseException.class, () -> Json.parse(text));
    }

    @Test
    void rejectsAbsurdNesting() {
        String deep = "[".repeat(1000) + "]".repeat(1000);
        assertThrows(Json.ParseException.class, () -> Json.parse(deep));
        String fine = "[".repeat(100) + "]".repeat(100);
        assertTrue(assertDoesNotThrow(fine));
    }

    private static boolean assertDoesNotThrow(String text) {
        try {
            Json.parse(text);
            return true;
        } catch (Json.ParseException e) {
            return false;
        }
    }

    @Test
    void multipartQuotesNamesLikeABrowser() {
        assertEquals("a%22b%0D%0Ac", Multipart.quote("a\"b\r\nc"));
    }
}
