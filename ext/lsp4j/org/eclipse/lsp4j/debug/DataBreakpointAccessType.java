package org.eclipse.lsp4j.debug;

public enum DataBreakpointAccessType implements org.eclipse.lsp4j.jsonrpc.json.Named {
  READ("read"), WRITE("write"), READ_WRITE("readWrite");

  private final String json;
  DataBreakpointAccessType(String s) { json = s; }
  public String json() { return json; }
}
