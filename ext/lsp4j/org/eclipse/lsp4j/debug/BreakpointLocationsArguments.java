package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class BreakpointLocationsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Source source;
  private int line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  public Source getSource() { return source; }
  public void setSource(Source v) { if (v == null) throw missing("source"); source = v; }
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  protected Object[] fields() { return new Object[] {"source", source, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn}; }
  public void read(com.google.gson.JsonObject o) {
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
  }
}
