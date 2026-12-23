package org.eclipse.lsp4j.debug;

public enum VariablesArgumentsFilter implements org.eclipse.lsp4j.jsonrpc.json.Named {
  INDEXED("indexed"), NAMED("named");

  private final String json;
  VariablesArgumentsFilter(String s) { json = s; }
  public String json() { return json; }
}
