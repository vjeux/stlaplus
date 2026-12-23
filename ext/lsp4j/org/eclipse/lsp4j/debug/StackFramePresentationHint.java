package org.eclipse.lsp4j.debug;

public enum StackFramePresentationHint implements org.eclipse.lsp4j.jsonrpc.json.Named {
  NORMAL("normal"), LABEL("label"), SUBTLE("subtle");

  private final String json;
  StackFramePresentationHint(String s) { json = s; }
  public String json() { return json; }
}
