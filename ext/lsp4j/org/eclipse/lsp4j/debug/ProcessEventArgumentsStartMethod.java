package org.eclipse.lsp4j.debug;

public enum ProcessEventArgumentsStartMethod implements org.eclipse.lsp4j.jsonrpc.json.Named {
  LAUNCH("launch"), ATTACH("attach"), ATTACH_FOR_SUSPENDED_LAUNCH("attachForSuspendedLaunch");

  private final String json;
  ProcessEventArgumentsStartMethod(String s) { json = s; }
  public String json() { return json; }
}
