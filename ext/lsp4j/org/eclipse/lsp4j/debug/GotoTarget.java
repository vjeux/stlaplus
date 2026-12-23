package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class GotoTarget extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int id;
  private String label;
  private int line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  private String instructionPointerReference;
  public int getId() { return id; }
  public void setId(int v) { id = v; }
  public String getLabel() { return label; }
  public void setLabel(String v) { if (v == null) throw missing("label"); label = v; }
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  public String getInstructionPointerReference() { return instructionPointerReference; }
  public void setInstructionPointerReference(String v) { instructionPointerReference = v; }
  protected Object[] fields() { return new Object[] {"id", id, "label", label, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn, "instructionPointerReference", instructionPointerReference}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), 0);
    label = In.string(o.get("label"));
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
    instructionPointerReference = In.string(o.get("instructionPointerReference"));
  }
}
