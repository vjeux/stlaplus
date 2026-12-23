package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionFilterOptions extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String filterId;
  private String condition;
  public String getFilterId() { return filterId; }
  public void setFilterId(String v) { if (v == null) throw missing("filterId"); filterId = v; }
  public String getCondition() { return condition; }
  public void setCondition(String v) { condition = v; }
  protected Object[] fields() { return new Object[] {"filterId", filterId, "condition", condition}; }
  public void read(com.google.gson.JsonObject o) {
    filterId = In.string(o.get("filterId"));
    condition = In.string(o.get("condition"));
  }
}
