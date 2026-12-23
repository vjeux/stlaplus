package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class TerminateThreadsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int[] threadIds;
  public int[] getThreadIds() { return threadIds; }
  public void setThreadIds(int[] v) { threadIds = v; }
  protected Object[] fields() { return new Object[] {"threadIds", threadIds}; }
  public void read(com.google.gson.JsonObject o) {
    threadIds = In.integers(o.get("threadIds"));
  }
}
