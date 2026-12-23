package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class EvaluateResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String result;
  private String type;
  private VariablePresentationHint presentationHint;
  private int variablesReference;
  private Integer namedVariables;
  private Integer indexedVariables;
  private String memoryReference;
  public String getResult() { return result; }
  public void setResult(String v) { if (v == null) throw missing("result"); result = v; }
  public String getType() { return type; }
  public void setType(String v) { type = v; }
  public VariablePresentationHint getPresentationHint() { return presentationHint; }
  public void setPresentationHint(VariablePresentationHint v) { presentationHint = v; }
  public int getVariablesReference() { return variablesReference; }
  public void setVariablesReference(int v) { variablesReference = v; }
  public Integer getNamedVariables() { return namedVariables; }
  public void setNamedVariables(Integer v) { namedVariables = v; }
  public Integer getIndexedVariables() { return indexedVariables; }
  public void setIndexedVariables(Integer v) { indexedVariables = v; }
  public String getMemoryReference() { return memoryReference; }
  public void setMemoryReference(String v) { memoryReference = v; }
  protected Object[] fields() { return new Object[] {"result", result, "type", type, "presentationHint", presentationHint, "variablesReference", variablesReference, "namedVariables", namedVariables, "indexedVariables", indexedVariables, "memoryReference", memoryReference}; }
  public void read(com.google.gson.JsonObject o) {
    result = In.string(o.get("result"));
    type = In.string(o.get("type"));
    presentationHint = In.data(o.get("presentationHint"), VariablePresentationHint::new);
    variablesReference = In.integer(o.get("variablesReference"), 0);
    namedVariables = In.integer(o.get("namedVariables"), null);
    indexedVariables = In.integer(o.get("indexedVariables"), null);
    memoryReference = In.string(o.get("memoryReference"));
  }
}
