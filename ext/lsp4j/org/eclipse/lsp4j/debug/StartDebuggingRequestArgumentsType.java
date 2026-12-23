package org.eclipse.lsp4j.debug;

public enum StartDebuggingRequestArgumentsType implements org.eclipse.lsp4j.jsonrpc.json.Named {
  LAUNCH("launch"), ATTACH("attach");

  private final String json;
  StartDebuggingRequestArgumentsType(String s) { json = s; }
  public String json() { return json; }
}
