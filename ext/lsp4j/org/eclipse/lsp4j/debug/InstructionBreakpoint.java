package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class InstructionBreakpoint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String instructionReference;
  private Integer offset;
  private String condition;
  private String hitCondition;
  public String getInstructionReference() { return instructionReference; }
  public void setInstructionReference(String v) { if (v == null) throw missing("instructionReference"); instructionReference = v; }
  public Integer getOffset() { return offset; }
  public void setOffset(Integer v) { offset = v; }
  public String getCondition() { return condition; }
  public void setCondition(String v) { condition = v; }
  public String getHitCondition() { return hitCondition; }
  public void setHitCondition(String v) { hitCondition = v; }
  protected Object[] fields() { return new Object[] {"instructionReference", instructionReference, "offset", offset, "condition", condition, "hitCondition", hitCondition}; }
  public void read(com.google.gson.JsonObject o) {
    instructionReference = In.string(o.get("instructionReference"));
    offset = In.integer(o.get("offset"), null);
    condition = In.string(o.get("condition"));
    hitCondition = In.string(o.get("hitCondition"));
  }
}
