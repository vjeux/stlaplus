package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetVariableResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String value;
  private String type;
  private Integer variablesReference;
  private Integer namedVariables;
  private Integer indexedVariables;
  public String getValue() { return value; }
  public void setValue(String v) { if (v == null) throw missing("value"); value = v; }
  public String getType() { return type; }
  public void setType(String v) { type = v; }
  public Integer getVariablesReference() { return variablesReference; }
  public void setVariablesReference(Integer v) { variablesReference = v; }
  public Integer getNamedVariables() { return namedVariables; }
  public void setNamedVariables(Integer v) { namedVariables = v; }
  public Integer getIndexedVariables() { return indexedVariables; }
  public void setIndexedVariables(Integer v) { indexedVariables = v; }
  protected Object[] fields() { return new Object[] {"value", value, "type", type, "variablesReference", variablesReference, "namedVariables", namedVariables, "indexedVariables", indexedVariables}; }
  public void read(com.google.gson.JsonObject o) {
    value = In.string(o.get("value"));
    type = In.string(o.get("type"));
    variablesReference = In.integer(o.get("variablesReference"), null);
    namedVariables = In.integer(o.get("namedVariables"), null);
    indexedVariables = In.integer(o.get("indexedVariables"), null);
  }
}
