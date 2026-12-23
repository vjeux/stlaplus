package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DataBreakpointInfoArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer variablesReference;
  private String name;
  private int frameId;
  public Integer getVariablesReference() { return variablesReference; }
  public void setVariablesReference(Integer v) { variablesReference = v; }
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public int getFrameId() { return frameId; }
  public void setFrameId(int v) { frameId = v; }
  protected Object[] fields() { return new Object[] {"variablesReference", variablesReference, "name", name, "frameId", frameId}; }
  public void read(com.google.gson.JsonObject o) {
    variablesReference = In.integer(o.get("variablesReference"), null);
    name = In.string(o.get("name"));
    frameId = In.integer(o.get("frameId"), 0);
  }
}
