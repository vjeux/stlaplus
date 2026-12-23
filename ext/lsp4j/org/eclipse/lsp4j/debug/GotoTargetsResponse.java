package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class GotoTargetsResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private GotoTarget[] targets;
  public GotoTarget[] getTargets() { return targets; }
  public void setTargets(GotoTarget[] v) { if (v == null) throw missing("targets"); targets = v; }
  protected Object[] fields() { return new Object[] {"targets", targets}; }
  public void read(com.google.gson.JsonObject o) {
    targets = In.array(o.get("targets"), e -> In.data(e, GotoTarget::new), GotoTarget[]::new);
  }
}
