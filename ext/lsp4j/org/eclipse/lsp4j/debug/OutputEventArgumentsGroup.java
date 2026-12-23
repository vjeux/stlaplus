package org.eclipse.lsp4j.debug;

public enum OutputEventArgumentsGroup implements org.eclipse.lsp4j.jsonrpc.json.Named {
  START("start"), START_COLLAPSED("startCollapsed"), END("end");

  private final String json;
  OutputEventArgumentsGroup(String s) { json = s; }
  public String json() { return json; }
}
