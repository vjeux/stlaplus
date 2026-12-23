package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DisconnectArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean restart;
  private Boolean terminateDebuggee;
  private Boolean suspendDebuggee;
  public Boolean getRestart() { return restart; }
  public void setRestart(Boolean v) { restart = v; }
  public Boolean getTerminateDebuggee() { return terminateDebuggee; }
  public void setTerminateDebuggee(Boolean v) { terminateDebuggee = v; }
  public Boolean getSuspendDebuggee() { return suspendDebuggee; }
  public void setSuspendDebuggee(Boolean v) { suspendDebuggee = v; }
  protected Object[] fields() { return new Object[] {"restart", restart, "terminateDebuggee", terminateDebuggee, "suspendDebuggee", suspendDebuggee}; }
  public void read(com.google.gson.JsonObject o) {
    restart = In.bool(o.get("restart"), null);
    terminateDebuggee = In.bool(o.get("terminateDebuggee"), null);
    suspendDebuggee = In.bool(o.get("suspendDebuggee"), null);
  }
}
