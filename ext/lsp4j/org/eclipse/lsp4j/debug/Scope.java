package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Scope extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String name;
  private String presentationHint;
  private int variablesReference;
  private Integer namedVariables;
  private Integer indexedVariables;
  private boolean expensive;
  private Source source;
  private Integer line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public String getPresentationHint() { return presentationHint; }
  public void setPresentationHint(String v) { presentationHint = v; }
  public int getVariablesReference() { return variablesReference; }
  public void setVariablesReference(int v) { variablesReference = v; }
  public Integer getNamedVariables() { return namedVariables; }
  public void setNamedVariables(Integer v) { namedVariables = v; }
  public Integer getIndexedVariables() { return indexedVariables; }
  public void setIndexedVariables(Integer v) { indexedVariables = v; }
  public boolean isExpensive() { return expensive; }
  public void setExpensive(boolean v) { expensive = v; }
  public Source getSource() { return source; }
  public void setSource(Source v) { source = v; }
  public Integer getLine() { return line; }
  public void setLine(Integer v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  protected Object[] fields() { return new Object[] {"name", name, "presentationHint", presentationHint, "variablesReference", variablesReference, "namedVariables", namedVariables, "indexedVariables", indexedVariables, "expensive", expensive, "source", source, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn}; }
  public void read(com.google.gson.JsonObject o) {
    name = In.string(o.get("name"));
    presentationHint = In.string(o.get("presentationHint"));
    variablesReference = In.integer(o.get("variablesReference"), 0);
    namedVariables = In.integer(o.get("namedVariables"), null);
    indexedVariables = In.integer(o.get("indexedVariables"), null);
    expensive = In.bool(o.get("expensive"), false);
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), null);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
  }
}
