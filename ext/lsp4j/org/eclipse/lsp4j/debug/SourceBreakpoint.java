package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SourceBreakpoint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int line;
  private Integer column;
  private String condition;
  private String hitCondition;
  private String logMessage;
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public String getCondition() { return condition; }
  public void setCondition(String v) { condition = v; }
  public String getHitCondition() { return hitCondition; }
  public void setHitCondition(String v) { hitCondition = v; }
  public String getLogMessage() { return logMessage; }
  public void setLogMessage(String v) { logMessage = v; }
  protected Object[] fields() { return new Object[] {"line", line, "column", column, "condition", condition, "hitCondition", hitCondition, "logMessage", logMessage}; }
  public void read(com.google.gson.JsonObject o) {
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), null);
    condition = In.string(o.get("condition"));
    hitCondition = In.string(o.get("hitCondition"));
    logMessage = In.string(o.get("logMessage"));
  }
}
