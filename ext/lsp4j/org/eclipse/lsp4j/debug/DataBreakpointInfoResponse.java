package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DataBreakpointInfoResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String dataId;
  private String description;
  private DataBreakpointAccessType[] accessTypes;
  private Boolean canPersist;
  public String getDataId() { return dataId; }
  public void setDataId(String v) { dataId = v; }
  public String getDescription() { return description; }
  public void setDescription(String v) { if (v == null) throw missing("description"); description = v; }
  public DataBreakpointAccessType[] getAccessTypes() { return accessTypes; }
  public void setAccessTypes(DataBreakpointAccessType[] v) { accessTypes = v; }
  public Boolean getCanPersist() { return canPersist; }
  public void setCanPersist(Boolean v) { canPersist = v; }
  protected Object[] fields() { return new Object[] {"dataId", dataId, "description", description, "accessTypes", accessTypes, "canPersist", canPersist}; }
  public void read(com.google.gson.JsonObject o) {
    dataId = In.string(o.get("dataId"));
    description = In.string(o.get("description"));
    accessTypes = In.array(o.get("accessTypes"), e -> In.constant(e, DataBreakpointAccessType.values()), DataBreakpointAccessType[]::new);
    canPersist = In.bool(o.get("canPersist"), null);
  }
}
