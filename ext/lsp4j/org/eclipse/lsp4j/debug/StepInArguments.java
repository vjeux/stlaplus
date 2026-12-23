package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StepInArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private Boolean singleThread;
  private Integer targetId;
  private SteppingGranularity granularity;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public Boolean getSingleThread() { return singleThread; }
  public void setSingleThread(Boolean v) { singleThread = v; }
  public Integer getTargetId() { return targetId; }
  public void setTargetId(Integer v) { targetId = v; }
  public SteppingGranularity getGranularity() { return granularity; }
  public void setGranularity(SteppingGranularity v) { granularity = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "singleThread", singleThread, "targetId", targetId, "granularity", granularity}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    singleThread = In.bool(o.get("singleThread"), null);
    targetId = In.integer(o.get("targetId"), null);
    granularity = In.constant(o.get("granularity"), SteppingGranularity.values());
  }
}
