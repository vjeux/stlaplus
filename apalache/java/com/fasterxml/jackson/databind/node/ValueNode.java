package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.math.BigInteger;

/** `null`, a truth value or a number. Jackson has a class for each of them. */
public final class ValueNode extends JsonNode {
  private final Object value;
  public ValueNode(Object v) { value = v; }
  @Override public boolean isNull() { return value == null; }
  @Override public boolean isBoolean() { return value instanceof Boolean; }
  @Override public boolean booleanValue() { return value instanceof Boolean && (Boolean) value; }
  @Override public boolean isIntegralNumber() { return value instanceof Integer || value instanceof Long || value instanceof BigInteger; }
  @Override public boolean canConvertToInt() {
    if (value instanceof BigInteger) return ((BigInteger) value).bitLength() < 32;
    if (value instanceof Double) return (Double) value >= Integer.MIN_VALUE && (Double) value <= Integer.MAX_VALUE;
    return value instanceof Number && ((Number) value).longValue() == ((Number) value).intValue();
  }
  @Override public boolean isLong() { return value instanceof Long; }
  @Override public boolean isInt() { return value instanceof Integer; }
  @Override public int asInt() { return value instanceof Boolean ? (Boolean) value ? 1 : 0 : intValue(); }
  @Override public String asText() { return String.valueOf(value); }
  @Override public boolean asBoolean() { return value instanceof Boolean ? (Boolean) value : value instanceof Double ? false : value instanceof BigInteger ? ((BigInteger) value).signum() != 0 : value != null && ((Number) value).longValue() != 0; }
  @Override public int intValue() { return value instanceof Number ? ((Number) value).intValue() : 0; }
  @Override public JsonToken asToken() { return value == null ? JsonToken.VALUE_NULL : value instanceof Boolean ? (Boolean) value ? JsonToken.VALUE_TRUE : JsonToken.VALUE_FALSE : value instanceof Double ? JsonToken.VALUE_NUMBER_FLOAT : JsonToken.VALUE_NUMBER_INT; }
  @Override public void serialize(JsonGenerator g) throws IOException {
    if (value == null) g.writeNull(); else if (value instanceof Boolean) g.writeBoolean((Boolean) value); else if (value instanceof Integer) g.writeNumber((Integer) value); else if (value instanceof Long) g.writeNumber((Long) value); else if (value instanceof BigInteger) g.writeNumber((BigInteger) value); else g.writeNumber((Double) value);
  }
}
