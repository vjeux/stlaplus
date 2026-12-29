package com.fasterxml.jackson.databind.node;

public final class JsonNodeFactory {
  public static final JsonNodeFactory instance = new JsonNodeFactory();
  private JsonNodeFactory() { }
  public TextNode textNode(String s) { return s == null ? null : new TextNode(s); }
}
