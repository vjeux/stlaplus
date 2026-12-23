package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class InvalidatedEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String[] areas;
  private Integer threadId;
  private Integer stackFrameId;
  public String[] getAreas() { return areas; }
  public void setAreas(String[] v) { areas = v; }
  public Integer getThreadId() { return threadId; }
  public void setThreadId(Integer v) { threadId = v; }
  public Integer getStackFrameId() { return stackFrameId; }
  public void setStackFrameId(Integer v) { stackFrameId = v; }
  protected Object[] fields() { return new Object[] {"areas", areas, "threadId", threadId, "stackFrameId", stackFrameId}; }
  public void read(com.google.gson.JsonObject o) {
    areas = In.array(o.get("areas"), e -> In.string(e), String[]::new);
    threadId = In.integer(o.get("threadId"), null);
    stackFrameId = In.integer(o.get("stackFrameId"), null);
  }
}
