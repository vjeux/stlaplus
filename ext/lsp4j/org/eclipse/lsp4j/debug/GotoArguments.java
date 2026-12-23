package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class GotoArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private int targetId;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public int getTargetId() { return targetId; }
  public void setTargetId(int v) { targetId = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "targetId", targetId}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    targetId = In.integer(o.get("targetId"), 0);
  }
}
