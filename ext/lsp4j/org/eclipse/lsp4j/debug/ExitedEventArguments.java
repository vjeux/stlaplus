package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExitedEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int exitCode;
  public int getExitCode() { return exitCode; }
  public void setExitCode(int v) { exitCode = v; }
  protected Object[] fields() { return new Object[] {"exitCode", exitCode}; }
  public void read(com.google.gson.JsonObject o) {
    exitCode = In.integer(o.get("exitCode"), 0);
  }
}
