package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionInfoArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
  }
}
