package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StepBackArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private Boolean singleThread;
  private SteppingGranularity granularity;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public Boolean getSingleThread() { return singleThread; }
  public void setSingleThread(Boolean v) { singleThread = v; }
  public SteppingGranularity getGranularity() { return granularity; }
  public void setGranularity(SteppingGranularity v) { granularity = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "singleThread", singleThread, "granularity", granularity}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    singleThread = In.bool(o.get("singleThread"), null);
    granularity = In.constant(o.get("granularity"), SteppingGranularity.values());
  }
}
