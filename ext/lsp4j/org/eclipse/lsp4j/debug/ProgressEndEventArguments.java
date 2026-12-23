package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ProgressEndEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String progressId;
  private String message;
  public String getProgressId() { return progressId; }
  public void setProgressId(String v) { if (v == null) throw missing("progressId"); progressId = v; }
  public String getMessage() { return message; }
  public void setMessage(String v) { message = v; }
  protected Object[] fields() { return new Object[] {"progressId", progressId, "message", message}; }
  public void read(com.google.gson.JsonObject o) {
    progressId = In.string(o.get("progressId"));
    message = In.string(o.get("message"));
  }
}
