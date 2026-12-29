package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.io.NumberInput;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

public final class TextNode extends JsonNode {
  private final String value;
  public TextNode(String s) { value = s; }
  @Override public boolean isTextual() { return true; }
  @Override public String textValue() { return value; }
  @Override public int asInt() { return NumberInput.parseAsInt(value, 0); }
  @Override public String asText() { return value; }
  @Override public boolean asBoolean() { return value != null && value.trim().equals("true"); }
  @Override public JsonToken asToken() { return JsonToken.VALUE_STRING; }
  @Override public void serialize(JsonGenerator g) throws IOException { if (value == null) g.writeNull(); else g.writeString(value); }
}
