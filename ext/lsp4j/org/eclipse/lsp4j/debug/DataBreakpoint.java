package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DataBreakpoint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String dataId;
  private DataBreakpointAccessType accessType;
  private String condition;
  private String hitCondition;
  public String getDataId() { return dataId; }
  public void setDataId(String v) { if (v == null) throw missing("dataId"); dataId = v; }
  public DataBreakpointAccessType getAccessType() { return accessType; }
  public void setAccessType(DataBreakpointAccessType v) { accessType = v; }
  public String getCondition() { return condition; }
  public void setCondition(String v) { condition = v; }
  public String getHitCondition() { return hitCondition; }
  public void setHitCondition(String v) { hitCondition = v; }
  protected Object[] fields() { return new Object[] {"dataId", dataId, "accessType", accessType, "condition", condition, "hitCondition", hitCondition}; }
  public void read(com.google.gson.JsonObject o) {
    dataId = In.string(o.get("dataId"));
    accessType = In.constant(o.get("accessType"), DataBreakpointAccessType.values());
    condition = In.string(o.get("condition"));
    hitCondition = In.string(o.get("hitCondition"));
  }
}
