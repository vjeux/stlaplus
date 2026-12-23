package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ModulesArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer startModule;
  private Integer moduleCount;
  public Integer getStartModule() { return startModule; }
  public void setStartModule(Integer v) { startModule = v; }
  public Integer getModuleCount() { return moduleCount; }
  public void setModuleCount(Integer v) { moduleCount = v; }
  protected Object[] fields() { return new Object[] {"startModule", startModule, "moduleCount", moduleCount}; }
  public void read(com.google.gson.JsonObject o) {
    startModule = In.integer(o.get("startModule"), null);
    moduleCount = In.integer(o.get("moduleCount"), null);
  }
}
