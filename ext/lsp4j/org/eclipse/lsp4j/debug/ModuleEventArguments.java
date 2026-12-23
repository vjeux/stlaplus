package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ModuleEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private ModuleEventArgumentsReason reason;
  private Module module;
  public ModuleEventArgumentsReason getReason() { return reason; }
  public void setReason(ModuleEventArgumentsReason v) { if (v == null) throw missing("reason"); reason = v; }
  public Module getModule() { return module; }
  public void setModule(Module v) { if (v == null) throw missing("module"); module = v; }
  protected Object[] fields() { return new Object[] {"reason", reason, "module", module}; }
  public void read(com.google.gson.JsonObject o) {
    reason = In.constant(o.get("reason"), ModuleEventArgumentsReason.values());
    module = In.data(o.get("module"), Module::new);
  }
}
