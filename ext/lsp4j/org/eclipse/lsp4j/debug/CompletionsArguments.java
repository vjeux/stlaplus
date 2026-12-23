package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class CompletionsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer frameId;
  private String text;
  private int column;
  private Integer line;
  public Integer getFrameId() { return frameId; }
  public void setFrameId(Integer v) { frameId = v; }
  public String getText() { return text; }
  public void setText(String v) { if (v == null) throw missing("text"); text = v; }
  public int getColumn() { return column; }
  public void setColumn(int v) { column = v; }
  public Integer getLine() { return line; }
  public void setLine(Integer v) { line = v; }
  protected Object[] fields() { return new Object[] {"frameId", frameId, "text", text, "column", column, "line", line}; }
  public void read(com.google.gson.JsonObject o) {
    frameId = In.integer(o.get("frameId"), null);
    text = In.string(o.get("text"));
    column = In.integer(o.get("column"), 0);
    line = In.integer(o.get("line"), null);
  }
}
