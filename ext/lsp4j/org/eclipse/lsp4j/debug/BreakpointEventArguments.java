package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class BreakpointEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String reason;
  private Breakpoint breakpoint;
  public String getReason() { return reason; }
  public void setReason(String v) { if (v == null) throw missing("reason"); reason = v; }
  public Breakpoint getBreakpoint() { return breakpoint; }
  public void setBreakpoint(Breakpoint v) { if (v == null) throw missing("breakpoint"); breakpoint = v; }
  protected Object[] fields() { return new Object[] {"reason", reason, "breakpoint", breakpoint}; }
  public void read(com.google.gson.JsonObject o) {
    reason = In.string(o.get("reason"));
    breakpoint = In.data(o.get("breakpoint"), Breakpoint::new);
  }
}
