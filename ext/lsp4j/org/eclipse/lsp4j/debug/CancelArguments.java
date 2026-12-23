package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class CancelArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer requestId;
  private String progressId;
  public Integer getRequestId() { return requestId; }
  public void setRequestId(Integer v) { requestId = v; }
  public String getProgressId() { return progressId; }
  public void setProgressId(String v) { progressId = v; }
  protected Object[] fields() { return new Object[] {"requestId", requestId, "progressId", progressId}; }
  public void read(com.google.gson.JsonObject o) {
    requestId = In.integer(o.get("requestId"), null);
    progressId = In.string(o.get("progressId"));
  }
}
