package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class BreakpointLocationsResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private BreakpointLocation[] breakpoints;
  public BreakpointLocation[] getBreakpoints() { return breakpoints; }
  public void setBreakpoints(BreakpointLocation[] v) { if (v == null) throw missing("breakpoints"); breakpoints = v; }
  protected Object[] fields() { return new Object[] {"breakpoints", breakpoints}; }
  public void read(com.google.gson.JsonObject o) {
    breakpoints = In.array(o.get("breakpoints"), e -> In.data(e, BreakpointLocation::new), BreakpointLocation[]::new);
  }
}
