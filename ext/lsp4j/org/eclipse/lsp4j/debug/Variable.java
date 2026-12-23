package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Variable extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String name;
  private String value;
  private String type;
  private VariablePresentationHint presentationHint;
  private String evaluateName;
  private int variablesReference;
  private Integer namedVariables;
  private Integer indexedVariables;
  private String memoryReference;
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public String getValue() { return value; }
  public void setValue(String v) { if (v == null) throw missing("value"); value = v; }
  public String getType() { return type; }
  public void setType(String v) { type = v; }
  public VariablePresentationHint getPresentationHint() { return presentationHint; }
  public void setPresentationHint(VariablePresentationHint v) { presentationHint = v; }
  public String getEvaluateName() { return evaluateName; }
  public void setEvaluateName(String v) { evaluateName = v; }
  public int getVariablesReference() { return variablesReference; }
  public void setVariablesReference(int v) { variablesReference = v; }
  public Integer getNamedVariables() { return namedVariables; }
  public void setNamedVariables(Integer v) { namedVariables = v; }
  public Integer getIndexedVariables() { return indexedVariables; }
  public void setIndexedVariables(Integer v) { indexedVariables = v; }
  public String getMemoryReference() { return memoryReference; }
  public void setMemoryReference(String v) { memoryReference = v; }
  protected Object[] fields() { return new Object[] {"name", name, "value", value, "type", type, "presentationHint", presentationHint, "evaluateName", evaluateName, "variablesReference", variablesReference, "namedVariables", namedVariables, "indexedVariables", indexedVariables, "memoryReference", memoryReference}; }
  public void read(com.google.gson.JsonObject o) {
    name = In.string(o.get("name"));
    value = In.string(o.get("value"));
    type = In.string(o.get("type"));
    presentationHint = In.data(o.get("presentationHint"), VariablePresentationHint::new);
    evaluateName = In.string(o.get("evaluateName"));
    variablesReference = In.integer(o.get("variablesReference"), 0);
    namedVariables = In.integer(o.get("namedVariables"), null);
    indexedVariables = In.integer(o.get("indexedVariables"), null);
    memoryReference = In.string(o.get("memoryReference"));
  }
}
