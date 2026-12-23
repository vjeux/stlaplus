package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class TerminateArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean restart;
  public Boolean getRestart() { return restart; }
  public void setRestart(Boolean v) { restart = v; }
  protected Object[] fields() { return new Object[] {"restart", restart}; }
  public void read(com.google.gson.JsonObject o) {
    restart = In.bool(o.get("restart"), null);
  }
}
