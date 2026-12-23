package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StackTraceResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private StackFrame[] stackFrames;
  private Integer totalFrames;
  public StackFrame[] getStackFrames() { return stackFrames; }
  public void setStackFrames(StackFrame[] v) { if (v == null) throw missing("stackFrames"); stackFrames = v; }
  public Integer getTotalFrames() { return totalFrames; }
  public void setTotalFrames(Integer v) { totalFrames = v; }
  protected Object[] fields() { return new Object[] {"stackFrames", stackFrames, "totalFrames", totalFrames}; }
  public void read(com.google.gson.JsonObject o) {
    stackFrames = In.array(o.get("stackFrames"), e -> In.data(e, StackFrame::new), StackFrame[]::new);
    totalFrames = In.integer(o.get("totalFrames"), null);
  }
}
