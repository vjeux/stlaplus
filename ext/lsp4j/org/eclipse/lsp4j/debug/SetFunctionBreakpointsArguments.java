package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetFunctionBreakpointsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private FunctionBreakpoint[] breakpoints;
  public FunctionBreakpoint[] getBreakpoints() { return breakpoints; }
  public void setBreakpoints(FunctionBreakpoint[] v) { if (v == null) throw missing("breakpoints"); breakpoints = v; }
  protected Object[] fields() { return new Object[] {"breakpoints", breakpoints}; }
  public void read(com.google.gson.JsonObject o) {
    breakpoints = In.array(o.get("breakpoints"), e -> In.data(e, FunctionBreakpoint::new), FunctionBreakpoint[]::new);
  }
}
