package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ThreadEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String reason;
  private int threadId;
  public String getReason() { return reason; }
  public void setReason(String v) { if (v == null) throw missing("reason"); reason = v; }
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  protected Object[] fields() { return new Object[] {"reason", reason, "threadId", threadId}; }
  public void read(com.google.gson.JsonObject o) {
    reason = In.string(o.get("reason"));
    threadId = In.integer(o.get("threadId"), 0);
  }
}
