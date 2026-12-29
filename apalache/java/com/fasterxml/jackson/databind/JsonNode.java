package com.fasterxml.jackson.databind;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonPointer;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.core.TreeNode;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.io.IOException;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** A value of JSON. Jackson's own class has much more; this is what Apalache asks of it. */
public abstract class JsonNode implements TreeNode {
  @Override public boolean isObject() { return false; }
  @Override public boolean isArray() { return false; }
  public boolean isTextual() { return false; }
  public boolean isNull() { return false; }
  public boolean isBoolean() { return false; }
  public boolean isIntegralNumber() { return false; }
  public boolean canConvertToInt() { return false; }
  public boolean booleanValue() { return false; }
  public int intValue() { return 0; }
  public String textValue() { return null; }
  /** Whether the number stands in an int here, whatever its value. */
  public boolean isInt() { return false; }
  public boolean isLong() { return false; }
  /** As another kind of value, if that makes sense. */
  public int asInt() { return 0; }
  public String asText() { return ""; }
  public boolean asBoolean() { return false; }
  public boolean isEmpty() { return size() == 0; }
  @Override public int size() { return 0; }
  @Override public JsonNode get(String name) { return null; }
  @Override public JsonNode get(int i) { return null; }
  public boolean has(String name) { return get(name) != null; }
  @Override public Iterator<String> fieldNames() { return Collections.emptyIterator(); }
  public Iterator<JsonNode> elements() { return Collections.emptyIterator(); }
  public Set<Map.Entry<String, JsonNode>> properties() { return Collections.emptySet(); }
  @Override public boolean isContainerNode() { return isObject() || isArray(); }
  @Override public boolean isValueNode() { return !isContainerNode(); }
  @Override public boolean isMissingNode() { return false; }
  @Override public JsonParser.NumberType numberType() { return null; }
  /** As `get`, but never null. */
  @Override public JsonNode path(String name) { JsonNode n = get(name); return n == null ? MissingNode.getInstance() : n; }
  @Override public JsonNode path(int i) { JsonNode n = get(i); return n == null ? MissingNode.getInstance() : n; }
  /** Only objects and arrays can change. */
  @SuppressWarnings("unchecked") public <T extends JsonNode> T deepCopy() { return (T) this; }
  @Override public TreeNode at(JsonPointer p) { throw new UnsupportedOperationException(); }
  @Override public TreeNode at(String p) { throw new UnsupportedOperationException(); }
  @Override public JsonParser traverse() { throw new UnsupportedOperationException(); }
  @Override public JsonParser traverse(ObjectCodec c) { throw new UnsupportedOperationException(); }
  public abstract void serialize(JsonGenerator g) throws IOException;
  @Override public String toString() { try { return new ObjectMapper().writeValueAsString(this); } catch (IOException e) { throw new IllegalStateException(e); } }
}
