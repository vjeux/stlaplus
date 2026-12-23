package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class TerminatedEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Object restart;
  public Object getRestart() { return restart; }
  public void setRestart(Object v) { restart = v; }
  protected Object[] fields() { return new Object[] {"restart", restart}; }
  public void read(com.google.gson.JsonObject o) {
    restart = In.any(o.get("restart"));
  }
}
