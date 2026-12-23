package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ReverseContinueArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private Boolean singleThread;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public Boolean getSingleThread() { return singleThread; }
  public void setSingleThread(Boolean v) { singleThread = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "singleThread", singleThread}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    singleThread = In.bool(o.get("singleThread"), null);
  }
}
