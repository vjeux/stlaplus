package org.eclipse.lsp4j.debug;

public enum SteppingGranularity implements org.eclipse.lsp4j.jsonrpc.json.Named {
  STATEMENT("statement"), LINE("line"), INSTRUCTION("instruction");

  private final String json;
  SteppingGranularity(String s) { json = s; }
  public String json() { return json; }
}
