package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetExpressionArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String expression;
  private String value;
  private Integer frameId;
  private ValueFormat format;
  public String getExpression() { return expression; }
  public void setExpression(String v) { if (v == null) throw missing("expression"); expression = v; }
  public String getValue() { return value; }
  public void setValue(String v) { if (v == null) throw missing("value"); value = v; }
  public Integer getFrameId() { return frameId; }
  public void setFrameId(Integer v) { frameId = v; }
  public ValueFormat getFormat() { return format; }
  public void setFormat(ValueFormat v) { format = v; }
  protected Object[] fields() { return new Object[] {"expression", expression, "value", value, "frameId", frameId, "format", format}; }
  public void read(com.google.gson.JsonObject o) {
    expression = In.string(o.get("expression"));
    value = In.string(o.get("value"));
    frameId = In.integer(o.get("frameId"), null);
    format = In.data(o.get("format"), ValueFormat::new);
  }
}
