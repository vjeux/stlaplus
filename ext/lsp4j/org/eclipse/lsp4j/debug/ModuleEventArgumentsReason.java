package org.eclipse.lsp4j.debug;

public enum ModuleEventArgumentsReason implements org.eclipse.lsp4j.jsonrpc.json.Named {
  NEW("new"), CHANGED("changed"), REMOVED("removed");

  private final String json;
  ModuleEventArgumentsReason(String s) { json = s; }
  public String json() { return json; }
}
