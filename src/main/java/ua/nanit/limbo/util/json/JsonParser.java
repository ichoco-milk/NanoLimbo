package ua.nanit.limbo.util.json;

import java.util.*;

/**
 * JSON decoder into plain Java values: Map, List, String, Number, Boolean or null.
 * Not thread-safe: it reuses an internal reader, so create one parser per call or per thread.
 */
public final class JsonParser {

  private static final int MAX_DEPTH = 512;

  private final ByteReader reader = new ByteReader();

  /**
   * Parses any JSON value (object, array or primitive) and returns it as is.
   *
   * @throws IllegalArgumentException if the input is not valid JSON
   */
  public Object parse(final byte[] buf, final int offset, final int length) {
    return parseRoot(buf, offset, length);
  }

  /** Parses a JSON object into plain maps and lists. */
  @SuppressWarnings("unchecked")
  public Map<String, Object> parseMap(final byte[] buf, final int offset, final int length) {
    final Object value = parseRoot(buf, offset, length);
    if (value instanceof Map<?, ?>) {
      return (Map<String, Object>) value;
    }
    throw reader.error("the JSON root must be an object");
  }

  private Object parseRoot(final byte[] buf, final int offset, final int length) {
    final ByteReader r = this.reader;
    r.reset(buf, offset, length);
    r.skipJsonWhitespace();

    if (r.pos >= r.end) {
      throw r.error("empty JSON");
    }

    final Object value = readValue(r, 0);

    r.skipJsonWhitespace();
    if (r.pos < r.end) {
      throw r.error("unexpected content after the root value");
    }
    return value;
  }

  private Object readValue(final ByteReader r, final int depth) {
    if (r.pos >= r.end) {
      throw r.error("unexpected end of input");
    }
    final byte b = r.buf[r.pos];
    return switch (b) {
      case '"' -> StringDecodeUtil.readDoubleQuoted(r, false, true);
      case '{' -> readObject(r, depth + 1);
      case '[' -> readArray(r, depth + 1);
      case 't' -> readTrue(r);
      case 'f' -> readFalse(r);
      case 'n' -> readNull(r);
      case '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> NumberParser.readJsonNumber(r);
      default -> throw r.error("unexpected JSON character: '" + (char) b + "'");
    };
  }

  private Map<String, Object> readObject(final ByteReader r, final int depth) {
    if (depth > MAX_DEPTH) {
      throw r.error("maximum nesting depth exceeded (" + MAX_DEPTH + ")");
    }
    final byte[] buf = r.buf;
    final int end = r.end;

    r.pos++; // Consume '{'
    if (r.pos < end && buf[r.pos] == '}') {
      r.pos++;
      return new LinkedHashMap<>(0);
    }
    r.skipJsonWhitespace();
    if (r.pos < end && buf[r.pos] == '}') {
      r.pos++;
      return new LinkedHashMap<>(0);
    }

    final Map<String, Object> map = new LinkedHashMap<>(8);
    for (; ; ) {
      if (r.pos >= end || buf[r.pos] != '"') {
        throw r.error("expected a key in double quotes '\"'");
      }
      final String key = StringDecodeUtil.readJsonKeyAndColon(r);
      final Object value = readValue(r, depth);
      map.put(key, value);

      int p = r.pos;
      if (p < end && buf[p] <= ' ') {
        r.skipJsonWhitespace();
        p = r.pos;
      }
      if (p >= end) {
        throw r.error("unclosed object '{'");
      }
      final byte next = buf[p++];
      r.pos = p;
      if (next == '}') {
        return map;
      }
      if (next != ',') {
        throw r.error("expected ',' or '}' in object");
      }
      if (p < end && buf[p] <= ' ') {
        r.skipJsonWhitespace();
      }
      // Support trailing comma in JSON objects (e.g. {"a": 1, })
      if (r.pos < end && buf[r.pos] == '}') {
        r.pos++;
        return map;
      }
    }
  }

  private List<Object> readArray(final ByteReader r, final int depth) {
    if (depth > MAX_DEPTH) {
      throw r.error("maximum nesting depth exceeded (" + MAX_DEPTH + ")");
    }
    final byte[] buf = r.buf;
    final int end = r.end;

    r.pos++; // Consume '['
    if (r.pos < end && buf[r.pos] == ']') {
      r.pos++;
      return new ArrayList<>(0);
    }
    r.skipJsonWhitespace();
    if (r.pos < end && buf[r.pos] == ']') {
      r.pos++;
      return new ArrayList<>(0);
    }

    final List<Object> list = new ArrayList<>(8);
    for (; ; ) {
      list.add(readValue(r, depth));

      int p = r.pos;
      if (p < end && buf[p] <= ' ') {
        r.skipJsonWhitespace();
        p = r.pos;
      }
      if (p >= end) {
        throw r.error("unclosed array '['");
      }
      final byte next = buf[p++];
      r.pos = p;
      if (next == ']') {
        return list;
      }
      if (next != ',') {
        throw r.error("expected ',' or ']' in array");
      }
      if (p < end && buf[p] <= ' ') {
        r.skipJsonWhitespace();
      }
      // Support trailing comma in JSON arrays (e.g. [1, 2, ])
      if (r.pos < end && buf[r.pos] == ']') {
        r.pos++;
        return list;
      }
    }
  }

  private static Boolean readTrue(final ByteReader r) {
    final int p = r.pos;
    if (p + 4 <= r.end && ByteReader.getIntLE(r.buf, p) == ByteReader.INT_TRUE) {
      r.pos = p + 4;
      return Boolean.TRUE;
    }
    throw r.error("expected 'true'");
  }

  private static Boolean readFalse(final ByteReader r) {
    final int p = r.pos;
    final byte[] buf = r.buf;
    if (p + 5 <= r.end && buf[p + 4] == 'e' && ByteReader.getIntLE(buf, p) == ByteReader.INT_FALS) {
      r.pos = p + 5;
      return Boolean.FALSE;
    }
    throw r.error("expected 'false'");
  }

  private static Object readNull(final ByteReader r) {
    final int p = r.pos;
    if (p + 4 <= r.end && ByteReader.getIntLE(r.buf, p) == ByteReader.INT_NULL) {
      r.pos = p + 4;
      return null;
    }
    throw r.error("expected 'null'");
  }
}
