package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StepInTargetsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int frameId;
  public int getFrameId() { return frameId; }
  public void setFrameId(int v) { frameId = v; }
  protected Object[] fields() { return new Object[] {"frameId", frameId}; }
  public void read(com.google.gson.JsonObject o) {
    frameId = In.integer(o.get("frameId"), 0);
  }
}
