package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

/** Where nothing is. */
public final class MissingNode extends JsonNode {
  private static final MissingNode instance = new MissingNode();
  private MissingNode() { }
  public static MissingNode getInstance() { return instance; }
  @Override public boolean isMissingNode() { return true; }
  @Override public JsonToken asToken() { return JsonToken.NOT_AVAILABLE; }
  @Override public void serialize(JsonGenerator g) throws IOException { g.writeNull(); }
}
