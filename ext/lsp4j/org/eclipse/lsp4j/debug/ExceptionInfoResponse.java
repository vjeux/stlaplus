package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionInfoResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String exceptionId;
  private String description;
  private ExceptionBreakMode breakMode;
  private ExceptionDetails details;
  public String getExceptionId() { return exceptionId; }
  public void setExceptionId(String v) { if (v == null) throw missing("exceptionId"); exceptionId = v; }
  public String getDescription() { return description; }
  public void setDescription(String v) { description = v; }
  public ExceptionBreakMode getBreakMode() { return breakMode; }
  public void setBreakMode(ExceptionBreakMode v) { if (v == null) throw missing("breakMode"); breakMode = v; }
  public ExceptionDetails getDetails() { return details; }
  public void setDetails(ExceptionDetails v) { details = v; }
  protected Object[] fields() { return new Object[] {"exceptionId", exceptionId, "description", description, "breakMode", breakMode, "details", details}; }
  public void read(com.google.gson.JsonObject o) {
    exceptionId = In.string(o.get("exceptionId"));
    description = In.string(o.get("description"));
    breakMode = In.constant(o.get("breakMode"), ExceptionBreakMode.values());
    details = In.data(o.get("details"), ExceptionDetails::new);
  }
}
