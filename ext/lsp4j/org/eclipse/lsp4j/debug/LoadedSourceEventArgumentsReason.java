package org.eclipse.lsp4j.debug;

public enum LoadedSourceEventArgumentsReason implements org.eclipse.lsp4j.jsonrpc.json.Named {
  NEW("new"), CHANGED("changed"), REMOVED("removed");

  private final String json;
  LoadedSourceEventArgumentsReason(String s) { json = s; }
  public String json() { return json; }
}
