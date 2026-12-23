package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionBreakpointsFilter extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String filter;
  private String label;
  private String description;
  private Boolean default_;
  private Boolean supportsCondition;
  private String conditionDescription;
  public String getFilter() { return filter; }
  public void setFilter(String v) { if (v == null) throw missing("filter"); filter = v; }
  public String getLabel() { return label; }
  public void setLabel(String v) { if (v == null) throw missing("label"); label = v; }
  public String getDescription() { return description; }
  public void setDescription(String v) { description = v; }
  public Boolean getDefault_() { return default_; }
  public void setDefault_(Boolean v) { default_ = v; }
  public Boolean getSupportsCondition() { return supportsCondition; }
  public void setSupportsCondition(Boolean v) { supportsCondition = v; }
  public String getConditionDescription() { return conditionDescription; }
  public void setConditionDescription(String v) { conditionDescription = v; }
  protected Object[] fields() { return new Object[] {"filter", filter, "label", label, "description", description, "default_", default_, "supportsCondition", supportsCondition, "conditionDescription", conditionDescription}; }
  public void read(com.google.gson.JsonObject o) {
    filter = In.string(o.get("filter"));
    label = In.string(o.get("label"));
    description = In.string(o.get("description"));
    default_ = In.bool(o.get("default"), null);
    supportsCondition = In.bool(o.get("supportsCondition"), null);
    conditionDescription = In.string(o.get("conditionDescription"));
  }
}
