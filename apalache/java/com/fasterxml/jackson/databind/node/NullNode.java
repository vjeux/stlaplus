package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

/** `null`, where Apalache asks for it by this name. */
public final class NullNode extends JsonNode {
  public static final NullNode instance = new NullNode();
  private NullNode() { }
  public static NullNode getInstance() { return instance; }
  @Override public boolean isNull() { return true; }
  @Override public String asText() { return "null"; }
  @Override public JsonToken asToken() { return JsonToken.VALUE_NULL; }
  @Override public void serialize(JsonGenerator g) throws IOException { g.writeNull(); }
}
