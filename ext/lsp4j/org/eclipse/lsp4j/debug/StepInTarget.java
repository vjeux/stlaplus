package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StepInTarget extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int id;
  private String label;
  private Integer line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  public int getId() { return id; }
  public void setId(int v) { id = v; }
  public String getLabel() { return label; }
  public void setLabel(String v) { if (v == null) throw missing("label"); label = v; }
  public Integer getLine() { return line; }
  public void setLine(Integer v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  protected Object[] fields() { return new Object[] {"id", id, "label", label, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), 0);
    label = In.string(o.get("label"));
    line = In.integer(o.get("line"), null);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
  }
}
