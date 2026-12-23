package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ScopesResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Scope[] scopes;
  public Scope[] getScopes() { return scopes; }
  public void setScopes(Scope[] v) { if (v == null) throw missing("scopes"); scopes = v; }
  protected Object[] fields() { return new Object[] {"scopes", scopes}; }
  public void read(com.google.gson.JsonObject o) {
    scopes = In.array(o.get("scopes"), e -> In.data(e, Scope::new), Scope[]::new);
  }
}
