package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class AttachRequestArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Object __restart;
  public Object get__restart() { return __restart; }
  public void set__restart(Object v) { __restart = v; }
  protected Object[] fields() { return new Object[] {"__restart", __restart}; }
  public void read(com.google.gson.JsonObject o) {
    __restart = In.any(o.get("__restart"));
  }
}
