package org.eclipse.lsp4j.debug;

public enum ExceptionBreakMode implements org.eclipse.lsp4j.jsonrpc.json.Named {
  NEVER("never"), ALWAYS("always"), UNHANDLED("unhandled"), USER_UNHANDLED("userUnhandled");

  private final String json;
  ExceptionBreakMode(String s) { json = s; }
  public String json() { return json; }
}
