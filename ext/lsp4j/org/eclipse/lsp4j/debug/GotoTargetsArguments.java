package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class GotoTargetsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Source source;
  private int line;
  private Integer column;
  public Source getSource() { return source; }
  public void setSource(Source v) { if (v == null) throw missing("source"); source = v; }
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  protected Object[] fields() { return new Object[] {"source", source, "line", line, "column", column}; }
  public void read(com.google.gson.JsonObject o) {
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), null);
  }
}
