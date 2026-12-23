package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ProgressStartEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String progressId;
  private String title;
  private Integer requestId;
  private Boolean cancellable;
  private String message;
  private Double percentage;
  public String getProgressId() { return progressId; }
  public void setProgressId(String v) { if (v == null) throw missing("progressId"); progressId = v; }
  public String getTitle() { return title; }
  public void setTitle(String v) { if (v == null) throw missing("title"); title = v; }
  public Integer getRequestId() { return requestId; }
  public void setRequestId(Integer v) { requestId = v; }
  public Boolean getCancellable() { return cancellable; }
  public void setCancellable(Boolean v) { cancellable = v; }
  public String getMessage() { return message; }
  public void setMessage(String v) { message = v; }
  public Double getPercentage() { return percentage; }
  public void setPercentage(Double v) { percentage = v; }
  protected Object[] fields() { return new Object[] {"progressId", progressId, "title", title, "requestId", requestId, "cancellable", cancellable, "message", message, "percentage", percentage}; }
  public void read(com.google.gson.JsonObject o) {
    progressId = In.string(o.get("progressId"));
    title = In.string(o.get("title"));
    requestId = In.integer(o.get("requestId"), null);
    cancellable = In.bool(o.get("cancellable"), null);
    message = In.string(o.get("message"));
    percentage = In.number(o.get("percentage"));
  }
}
