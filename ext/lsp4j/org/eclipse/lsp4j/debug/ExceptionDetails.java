package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionDetails extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String message;
  private String typeName;
  private String fullTypeName;
  private String evaluateName;
  private String stackTrace;
  private ExceptionDetails[] innerException;
  public String getMessage() { return message; }
  public void setMessage(String v) { message = v; }
  public String getTypeName() { return typeName; }
  public void setTypeName(String v) { typeName = v; }
  public String getFullTypeName() { return fullTypeName; }
  public void setFullTypeName(String v) { fullTypeName = v; }
  public String getEvaluateName() { return evaluateName; }
  public void setEvaluateName(String v) { evaluateName = v; }
  public String getStackTrace() { return stackTrace; }
  public void setStackTrace(String v) { stackTrace = v; }
  public ExceptionDetails[] getInnerException() { return innerException; }
  public void setInnerException(ExceptionDetails[] v) { innerException = v; }
  protected Object[] fields() { return new Object[] {"message", message, "typeName", typeName, "fullTypeName", fullTypeName, "evaluateName", evaluateName, "stackTrace", stackTrace, "innerException", innerException}; }
  public void read(com.google.gson.JsonObject o) {
    message = In.string(o.get("message"));
    typeName = In.string(o.get("typeName"));
    fullTypeName = In.string(o.get("fullTypeName"));
    evaluateName = In.string(o.get("evaluateName"));
    stackTrace = In.string(o.get("stackTrace"));
    innerException = In.array(o.get("innerException"), e -> In.data(e, ExceptionDetails::new), ExceptionDetails[]::new);
  }
}
