package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetVariableArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int variablesReference;
  private String name;
  private String value;
  private ValueFormat format;
  public int getVariablesReference() { return variablesReference; }
  public void setVariablesReference(int v) { variablesReference = v; }
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public String getValue() { return value; }
  public void setValue(String v) { if (v == null) throw missing("value"); value = v; }
  public ValueFormat getFormat() { return format; }
  public void setFormat(ValueFormat v) { format = v; }
  protected Object[] fields() { return new Object[] {"variablesReference", variablesReference, "name", name, "value", value, "format", format}; }
  public void read(com.google.gson.JsonObject o) {
    variablesReference = In.integer(o.get("variablesReference"), 0);
    name = In.string(o.get("name"));
    value = In.string(o.get("value"));
    format = In.data(o.get("format"), ValueFormat::new);
  }
}
