package com.shrinkee;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small strict JSON reader for the error envelope and the whoami answer. Objects become
 * {@code Map<String, Object>}, arrays {@code List<Object>}, numbers {@code Long} or {@code Double}.
 */
final class Json {
    private static final int MAX_DEPTH = 256;

    static final class ParseException extends Exception {
        private static final long serialVersionUID = 1L;

        ParseException(String message, int at) {
            super(message + " at " + at);
        }
    }

    private final String text;
    private int at;

    private Json(String text) {
        this.text = text;
    }

    /** Reads one JSON value. Anything after it, except white space, is an error. */
    static Object parse(String text) throws ParseException {
        Json reader = new Json(text);
        reader.skipSpace();
        Object value = reader.value(0);
        reader.skipSpace();
        if (reader.at != text.length()) {
            throw new ParseException("Unexpected text after the value", reader.at);
        }
        return value;
    }

    private Object value(int depth) throws ParseException {
        if (depth > MAX_DEPTH) {
            throw new ParseException("Nested too deep", at);
        }
        if (at >= text.length()) {
            throw new ParseException("Unexpected end", at);
        }
        char c = text.charAt(at);
        switch (c) {
            case '{':
                return object(depth);
            case '[':
                return array(depth);
            case '"':
                return string();
            case 't':
                return literal("true", Boolean.TRUE);
            case 'f':
                return literal("false", Boolean.FALSE);
            case 'n':
                return literal("null", null);
            default:
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return number();
                }
                throw new ParseException("Unexpected character '" + c + "'", at);
        }
    }

    private Object literal(String word, Object value) throws ParseException {
        if (!text.startsWith(word, at)) {
            throw new ParseException("Unexpected text", at);
        }
        at += word.length();
        return value;
    }

    private Map<String, Object> object(int depth) throws ParseException {
        Map<String, Object> out = new LinkedHashMap<>();
        at++;
        skipSpace();
        if (peek() == '}') {
            at++;
            return out;
        }
        while (true) {
            skipSpace();
            if (peek() != '"') {
                throw new ParseException("Expected a string key", at);
            }
            String key = string();
            skipSpace();
            if (peek() != ':') {
                throw new ParseException("Expected ':'", at);
            }
            at++;
            skipSpace();
            out.put(key, value(depth + 1));
            skipSpace();
            char c = peek();
            at++;
            if (c == '}') {
                return out;
            }
            if (c != ',') {
                throw new ParseException("Expected ',' or '}'", at - 1);
            }
        }
    }

    private List<Object> array(int depth) throws ParseException {
        List<Object> out = new ArrayList<>();
        at++;
        skipSpace();
        if (peek() == ']') {
            at++;
            return out;
        }
        while (true) {
            skipSpace();
            out.add(value(depth + 1));
            skipSpace();
            char c = peek();
            at++;
            if (c == ']') {
                return out;
            }
            if (c != ',') {
                throw new ParseException("Expected ',' or ']'", at - 1);
            }
        }
    }

    private String string() throws ParseException {
        StringBuilder out = new StringBuilder();
        at++;
        while (true) {
            if (at >= text.length()) {
                throw new ParseException("Unterminated string", at);
            }
            char c = text.charAt(at++);
            if (c == '"') {
                return out.toString();
            }
            if (c < 0x20) {
                throw new ParseException("Control character in a string", at - 1);
            }
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (at >= text.length()) {
                throw new ParseException("Unterminated escape", at);
            }
            char e = text.charAt(at++);
            switch (e) {
                case '"':
                case '\\':
                case '/':
                    out.append(e);
                    break;
                case 'b':
                    out.append('\b');
                    break;
                case 'f':
                    out.append('\f');
                    break;
                case 'n':
                    out.append('\n');
                    break;
                case 'r':
                    out.append('\r');
                    break;
                case 't':
                    out.append('\t');
                    break;
                case 'u':
                    out.append(unicode());
                    break;
                default:
                    throw new ParseException("Bad escape '\\" + e + "'", at - 1);
            }
        }
    }

    private char unicode() throws ParseException {
        if (at + 4 > text.length()) {
            throw new ParseException("Short \\u escape", at);
        }
        int value = 0;
        for (int i = 0; i < 4; i++) {
            int digit = Character.digit(text.charAt(at + i), 16);
            if (digit < 0) {
                throw new ParseException("Bad \\u escape", at);
            }
            value = value * 16 + digit;
        }
        at += 4;
        return (char) value;
    }

    private Object number() throws ParseException {
        int start = at;
        if (peek() == '-') {
            at++;
        }
        if (peek() == '0') {
            at++;
        } else if (peek() >= '1' && peek() <= '9') {
            while (peek() >= '0' && peek() <= '9') {
                at++;
            }
        } else {
            throw new ParseException("Bad number", at);
        }
        boolean integral = true;
        if (peek() == '.') {
            integral = false;
            at++;
            int digits = at;
            while (peek() >= '0' && peek() <= '9') {
                at++;
            }
            if (at == digits) {
                throw new ParseException("Bad number", at);
            }
        }
        if (peek() == 'e' || peek() == 'E') {
            integral = false;
            at++;
            if (peek() == '+' || peek() == '-') {
                at++;
            }
            int digits = at;
            while (peek() >= '0' && peek() <= '9') {
                at++;
            }
            if (at == digits) {
                throw new ParseException("Bad number", at);
            }
        }
        String token = text.substring(start, at);
        if (integral) {
            try {
                return Long.valueOf(token);
            } catch (NumberFormatException tooBig) {
                return Double.valueOf(token);
            }
        }
        return Double.valueOf(token);
    }

    private char peek() {
        return at < text.length() ? text.charAt(at) : '\0';
    }

    private void skipSpace() {
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                at++;
            } else {
                break;
            }
        }
    }
}
