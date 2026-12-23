package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ModulesResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Module[] modules;
  private Integer totalModules;
  public Module[] getModules() { return modules; }
  public void setModules(Module[] v) { if (v == null) throw missing("modules"); modules = v; }
  public Integer getTotalModules() { return totalModules; }
  public void setTotalModules(Integer v) { totalModules = v; }
  protected Object[] fields() { return new Object[] {"modules", modules, "totalModules", totalModules}; }
  public void read(com.google.gson.JsonObject o) {
    modules = In.array(o.get("modules"), e -> In.data(e, Module::new), Module[]::new);
    totalModules = In.integer(o.get("totalModules"), null);
  }
}
