package org.eclipse.lsp4j.debug;

public enum RunInTerminalRequestArgumentsKind implements org.eclipse.lsp4j.jsonrpc.json.Named {
  INTEGRATED("integrated"), EXTERNAL("external");

  private final String json;
  RunInTerminalRequestArgumentsKind(String s) { json = s; }
  public String json() { return json; }
}
