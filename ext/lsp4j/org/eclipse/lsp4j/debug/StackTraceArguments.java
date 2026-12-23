package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StackTraceArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int threadId;
  private Integer startFrame;
  private Integer levels;
  private StackFrameFormat format;
  public int getThreadId() { return threadId; }
  public void setThreadId(int v) { threadId = v; }
  public Integer getStartFrame() { return startFrame; }
  public void setStartFrame(Integer v) { startFrame = v; }
  public Integer getLevels() { return levels; }
  public void setLevels(Integer v) { levels = v; }
  public StackFrameFormat getFormat() { return format; }
  public void setFormat(StackFrameFormat v) { format = v; }
  protected Object[] fields() { return new Object[] {"threadId", threadId, "startFrame", startFrame, "levels", levels, "format", format}; }
  public void read(com.google.gson.JsonObject o) {
    threadId = In.integer(o.get("threadId"), 0);
    startFrame = In.integer(o.get("startFrame"), null);
    levels = In.integer(o.get("levels"), null);
    format = In.data(o.get("format"), StackFrameFormat::new);
  }
}
