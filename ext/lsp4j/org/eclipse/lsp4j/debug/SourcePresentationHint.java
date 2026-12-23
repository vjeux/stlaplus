package org.eclipse.lsp4j.debug;

public enum SourcePresentationHint implements org.eclipse.lsp4j.jsonrpc.json.Named {
  NORMAL("normal"), EMPHASIZE("emphasize"), DEEMPHASIZE("deemphasize");

  private final String json;
  SourcePresentationHint(String s) { json = s; }
  public String json() { return json; }
}
