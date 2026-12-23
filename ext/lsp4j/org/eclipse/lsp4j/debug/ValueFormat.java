package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ValueFormat extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean hex;
  public Boolean getHex() { return hex; }
  public void setHex(Boolean v) { hex = v; }
  protected Object[] fields() { return new Object[] {"hex", hex}; }
  public void read(com.google.gson.JsonObject o) {
    hex = In.bool(o.get("hex"), null);
  }
}
