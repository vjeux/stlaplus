package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class LaunchRequestArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean noDebug;
  private Object __restart;
  public Boolean getNoDebug() { return noDebug; }
  public void setNoDebug(Boolean v) { noDebug = v; }
  public Object get__restart() { return __restart; }
  public void set__restart(Object v) { __restart = v; }
  protected Object[] fields() { return new Object[] {"noDebug", noDebug, "__restart", __restart}; }
  public void read(com.google.gson.JsonObject o) {
    noDebug = In.bool(o.get("noDebug"), null);
    __restart = In.any(o.get("__restart"));
  }
}
