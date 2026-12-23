package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ContinuedEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private Boolean allThreadsContinued;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public Boolean getAllThreadsContinued() { return allThreadsContinued; }
  public void setAllThreadsContinued(Boolean v) { allThreadsContinued = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "allThreadsContinued", allThreadsContinued}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    allThreadsContinued = In.bool(o.get("allThreadsContinued"), null);
  }
}
