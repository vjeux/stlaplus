package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class EvaluateArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String expression;
  private Integer frameId;
  private String context;
  private ValueFormat format;
  public String getExpression() { return expression; }
  public void setExpression(String v) { if (v == null) throw missing("expression"); expression = v; }
  public Integer getFrameId() { return frameId; }
  public void setFrameId(Integer v) { frameId = v; }
  public String getContext() { return context; }
  public void setContext(String v) { context = v; }
  public ValueFormat getFormat() { return format; }
  public void setFormat(ValueFormat v) { format = v; }
  protected Object[] fields() { return new Object[] {"expression", expression, "frameId", frameId, "context", context, "format", format}; }
  public void read(com.google.gson.JsonObject o) {
    expression = In.string(o.get("expression"));
    frameId = In.integer(o.get("frameId"), null);
    context = In.string(o.get("context"));
    format = In.data(o.get("format"), ValueFormat::new);
  }
}
