package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetExceptionBreakpointsResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Breakpoint[] breakpoints;
  public Breakpoint[] getBreakpoints() { return breakpoints; }
  public void setBreakpoints(Breakpoint[] v) { breakpoints = v; }
  protected Object[] fields() { return new Object[] {"breakpoints", breakpoints}; }
  public void read(com.google.gson.JsonObject o) {
    breakpoints = In.array(o.get("breakpoints"), e -> In.data(e, Breakpoint::new), Breakpoint[]::new);
  }
}
