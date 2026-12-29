package com.fasterxml.jackson.databind;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.TreeNode;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.fasterxml.jackson.databind.node.ValueNode;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayDeque;
import java.util.Deque;

/** Between JSON as text and as a tree of nodes. Jackson's own class also knows all other classes, by reflection. */
public final class ObjectMapper {
  private final JsonFactory factory; private Module module;
  public ObjectMapper() { this(new JsonFactory()); }
  public ObjectMapper(JsonFactory f) { factory = f; }
  public ObjectMapper registerModule(Module m) { module = m; return this; }
  public JsonNodeFactory getNodeFactory() { return JsonNodeFactory.instance; }
  public ObjectNode createObjectNode() { return new ObjectNode(); }
  public ArrayNode createArrayNode() { return new ArrayNode(); }
  /** For a number, a text, a truth value, and what the module knows. */
  @SuppressWarnings("unchecked") public <T extends JsonNode> T valueToTree(Object v) {
    if (v instanceof String) return (T) new TextNode((String) v); if (v instanceof Integer || v instanceof Boolean) return (T) new ValueNode(v); if (module != null) return (T) module.write(v); throw new IllegalArgumentException(String.valueOf(v));
  }
  @SuppressWarnings("unchecked") public <T> T treeToValue(TreeNode n, Class<T> c) throws JsonProcessingException { return n == null ? null : (T) module.read((JsonNode) n, c); }
  /** The first value of a stream; it can be in UTF-8, UTF-16 or UTF-32. */
  public JsonNode readTree(java.io.InputStream in) throws IOException { try (JsonParser p = factory.createParser(in)) { JsonNode n = readTree(p); return n == null ? com.fasterxml.jackson.databind.node.MissingNode.getInstance() : n; } }
  public JsonParser createParser(String s) throws IOException { return factory.createParser(s); }

  /** The next value, or null if there is none. */
  public JsonNode readTree(String s) throws IOException { try (JsonParser p = createParser(s)) { JsonNode n = readTree(p); return n; } }
  @SuppressWarnings("unchecked") public <T extends TreeNode> T readTree(JsonParser p) throws IOException {
    JsonToken t = p.currentToken(); if (t == null) t = p.nextToken(); if (t == null) return null;
    if (t == JsonToken.FIELD_NAME) throw new IllegalStateException(); // never in Apalache
    JsonNode r = null; Deque<JsonNode> open = new ArrayDeque<>(); Deque<String> names = new ArrayDeque<>();
    // In an object the parser is asked for a name, not for a token: some errors have another text then.
    for (; ; ) {
      if (t == null) { boolean named = !open.isEmpty() && open.peek().isObject(); String n = named ? p.nextFieldName() : null; if (n != null) { names.push(n); t = p.nextToken(); } else t = named ? p.currentToken() : p.nextToken(); }
      JsonNode v = null; boolean end = false;
      switch (t) {
        case START_OBJECT: v = new ObjectNode(); break;
        case START_ARRAY: v = new ArrayNode(); break;
        case END_OBJECT: case END_ARRAY: end = true; open.pop(); if (!open.isEmpty() && open.peek().isObject()) names.pop(); break;
        case VALUE_STRING: v = new TextNode(p.getText()); break;
        case VALUE_NUMBER_INT: v = new ValueNode(p.getNumberType() == JsonParser.NumberType.INT ? (Object) p.getIntValue() : p.getNumberType() == JsonParser.NumberType.LONG ? (Object) p.getLongValue() : p.getBigIntegerValue()); break;
        case VALUE_NUMBER_FLOAT: v = new ValueNode(p.getDoubleValue()); break;
        case VALUE_TRUE: v = new ValueNode(true); break;
        case VALUE_FALSE: v = new ValueNode(false); break;
        default: v = new ValueNode(null);
      }
      if (!end) {
        if (open.isEmpty()) r = v; else if (open.peek().isObject()) ((ObjectNode) open.peek()).set(names.peek(), v); else ((ArrayNode) open.peek()).add(v);
        if (v.isContainerNode()) { open.push(v); t = null; continue; }
        if (!open.isEmpty() && open.peek().isObject()) names.pop();
      }
      if (open.isEmpty()) { p.clearCurrentToken(); return (T) r; }
      t = null;
    }
  }

  public String writeValueAsString(Object v) throws JsonProcessingException { return write(v, false); }
  public ObjectWriter writerWithDefaultPrettyPrinter() { return new ObjectWriter(this); }
  String write(Object v, boolean pretty) throws JsonProcessingException {
    StringWriter w = new StringWriter();
    try (JsonGenerator g = factory.createGenerator(w)) { if (pretty) g.setPrettyPrinter(new DefaultPrettyPrinter()); ((JsonNode) v).serialize(g); }
    catch (JsonProcessingException e) { throw e; } catch (IOException e) { throw new IllegalStateException(e); }
    return w.toString();
  }
}
