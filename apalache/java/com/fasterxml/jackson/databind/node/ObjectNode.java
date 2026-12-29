package com.fasterxml.jackson.databind.node;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** The fields keep the order in which they came. */
public final class ObjectNode extends JsonNode {
  private final Map<String, JsonNode> map = new LinkedHashMap<>();
  @Override public boolean isObject() { return true; }
  @Override public int size() { return map.size(); }
  @Override public boolean isEmpty() { return map.isEmpty(); }
  @Override public JsonNode get(String name) { return map.get(name); }
  @Override public Iterator<String> fieldNames() { return map.keySet().iterator(); }
  @Override public Iterator<JsonNode> elements() { return map.values().iterator(); }
  @Override public Set<Map.Entry<String, JsonNode>> properties() { return map.entrySet(); }
  @SuppressWarnings("unchecked") public <T extends JsonNode> T set(String name, JsonNode v) { map.put(name, v == null ? new ValueNode(null) : v); return (T) this; }
  public ObjectNode put(String name, String v) { return set(name, v == null ? null : new TextNode(v)); }
  public ObjectNode put(String name, int v) { return set(name, new ValueNode(v)); }
  public ObjectNode put(String name, boolean v) { return set(name, new ValueNode(v)); }
  public ArrayNode putArray(String name) { ArrayNode n = new ArrayNode(); map.put(name, n); return n; }
  public ObjectNode putObject(String name) { ObjectNode n = new ObjectNode(); map.put(name, n); return n; }
  @SuppressWarnings("unchecked") @Override public <T extends JsonNode> T deepCopy() { ObjectNode r = new ObjectNode(); for (Map.Entry<String, JsonNode> e : map.entrySet()) r.map.put(e.getKey(), e.getValue().deepCopy()); return (T) r; }
  @Override public JsonToken asToken() { return JsonToken.START_OBJECT; }
  @Override public void serialize(JsonGenerator g) throws IOException { g.writeStartObject(this); for (Map.Entry<String, JsonNode> e : map.entrySet()) { g.writeFieldName(e.getKey()); e.getValue().serialize(g); } g.writeEndObject(); }
}
