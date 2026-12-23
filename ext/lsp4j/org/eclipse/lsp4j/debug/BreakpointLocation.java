package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class BreakpointLocation extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  protected Object[] fields() { return new Object[] {"line", line, "column", column, "endLine", endLine, "endColumn", endColumn}; }
  public void read(com.google.gson.JsonObject o) {
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
  }
}
