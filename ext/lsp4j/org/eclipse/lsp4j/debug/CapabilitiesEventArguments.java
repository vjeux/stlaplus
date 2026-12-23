package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class CapabilitiesEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Capabilities capabilities;
  public Capabilities getCapabilities() { return capabilities; }
  public void setCapabilities(Capabilities v) { if (v == null) throw missing("capabilities"); capabilities = v; }
  protected Object[] fields() { return new Object[] {"capabilities", capabilities}; }
  public void read(com.google.gson.JsonObject o) {
    capabilities = In.data(o.get("capabilities"), Capabilities::new);
  }
}
