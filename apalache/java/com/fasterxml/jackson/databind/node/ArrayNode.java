package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class ArrayNode extends JsonNode {
  private final List<JsonNode> list = new ArrayList<>();
  @Override public boolean isArray() { return true; }
  @Override public int size() { return list.size(); }
  @Override public JsonNode get(int i) { return i >= 0 && i < list.size() ? list.get(i) : null; }
  @Override public Iterator<JsonNode> elements() { return list.iterator(); }
  public ArrayNode add(JsonNode v) { list.add(v == null ? new ValueNode(null) : v); return this; }
  public ArrayNode add(String s) { return add(s == null ? null : new TextNode(s)); }
  @SuppressWarnings("unchecked") @Override public <T extends JsonNode> T deepCopy() { ArrayNode r = new ArrayNode(); for (JsonNode v : list) r.list.add(v.deepCopy()); return (T) r; }
  @Override public JsonToken asToken() { return JsonToken.START_ARRAY; }
  @Override public void serialize(JsonGenerator g) throws IOException { g.writeStartArray(this, list.size()); for (JsonNode v : list) v.serialize(g); g.writeEndArray(); }
}
