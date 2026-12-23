package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class RunInTerminalResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer processId;
  private Integer shellProcessId;
  public Integer getProcessId() { return processId; }
  public void setProcessId(Integer v) { processId = v; }
  public Integer getShellProcessId() { return shellProcessId; }
  public void setShellProcessId(Integer v) { shellProcessId = v; }
  protected Object[] fields() { return new Object[] {"processId", processId, "shellProcessId", shellProcessId}; }
  public void read(com.google.gson.JsonObject o) {
    processId = In.integer(o.get("processId"), null);
    shellProcessId = In.integer(o.get("shellProcessId"), null);
  }
}
