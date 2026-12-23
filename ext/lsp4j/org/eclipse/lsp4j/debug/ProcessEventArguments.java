package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ProcessEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String name;
  private Integer systemProcessId;
  private Boolean isLocalProcess;
  private ProcessEventArgumentsStartMethod startMethod;
  private Integer pointerSize;
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public Integer getSystemProcessId() { return systemProcessId; }
  public void setSystemProcessId(Integer v) { systemProcessId = v; }
  public Boolean getIsLocalProcess() { return isLocalProcess; }
  public void setIsLocalProcess(Boolean v) { isLocalProcess = v; }
  public ProcessEventArgumentsStartMethod getStartMethod() { return startMethod; }
  public void setStartMethod(ProcessEventArgumentsStartMethod v) { startMethod = v; }
  public Integer getPointerSize() { return pointerSize; }
  public void setPointerSize(Integer v) { pointerSize = v; }
  protected Object[] fields() { return new Object[] {"name", name, "systemProcessId", systemProcessId, "isLocalProcess", isLocalProcess, "startMethod", startMethod, "pointerSize", pointerSize}; }
  public void read(com.google.gson.JsonObject o) {
    name = In.string(o.get("name"));
    systemProcessId = In.integer(o.get("systemProcessId"), null);
    isLocalProcess = In.bool(o.get("isLocalProcess"), null);
    startMethod = In.constant(o.get("startMethod"), ProcessEventArgumentsStartMethod.values());
    pointerSize = In.integer(o.get("pointerSize"), null);
  }
}
