package org.eclipse.lsp4j.debug;

public enum CompletionItemType implements org.eclipse.lsp4j.jsonrpc.json.Named {
  METHOD("method"), FUNCTION("function"), CONSTRUCTOR("constructor"), FIELD("field"), VARIABLE("variable"), CLASS("class"), INTERFACE("interface"), MODULE("module"), PROPERTY("property"), UNIT("unit"), VALUE("value"), ENUM("enum"), KEYWORD("keyword"), SNIPPET("snippet"), TEXT("text"), COLOR("color"), FILE("file"), REFERENCE("reference"), CUSTOMCOLOR("customcolor");

  private final String json;
  CompletionItemType(String s) { json = s; }
  public String json() { return json; }
}
