package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class FunctionBreakpoint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String name;
  private String condition;
  private String hitCondition;
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public String getCondition() { return condition; }
  public void setCondition(String v) { condition = v; }
  public String getHitCondition() { return hitCondition; }
  public void setHitCondition(String v) { hitCondition = v; }
  protected Object[] fields() { return new Object[] {"name", name, "condition", condition, "hitCondition", hitCondition}; }
  public void read(com.google.gson.JsonObject o) {
    name = In.string(o.get("name"));
    condition = In.string(o.get("condition"));
    hitCondition = In.string(o.get("hitCondition"));
  }
}
