package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

public class StackFrame extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int id;
  private String name;
  private Source source;
  private int line;
  private int column;
  private Integer endLine;
  private Integer endColumn;
  private Boolean canRestart;
  private String instructionPointerReference;
  private Either<Integer, String> moduleId;
  private StackFramePresentationHint presentationHint;
  public int getId() { return id; }
  public void setId(int v) { id = v; }
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public Source getSource() { return source; }
  public void setSource(Source v) { source = v; }
  public int getLine() { return line; }
  public void setLine(int v) { line = v; }
  public int getColumn() { return column; }
  public void setColumn(int v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  public Boolean getCanRestart() { return canRestart; }
  public void setCanRestart(Boolean v) { canRestart = v; }
  public String getInstructionPointerReference() { return instructionPointerReference; }
  public void setInstructionPointerReference(String v) { instructionPointerReference = v; }
  public Either<Integer, String> getModuleId() { return moduleId; }
  public void setModuleId(Either<Integer, String> v) { moduleId = v; }
  public void setModuleId(Integer v) { moduleId = v == null ? null : Either.forLeft(v); }
  public void setModuleId(String v) { moduleId = v == null ? null : Either.forRight(v); }
  public StackFramePresentationHint getPresentationHint() { return presentationHint; }
  public void setPresentationHint(StackFramePresentationHint v) { presentationHint = v; }
  protected Object[] fields() { return new Object[] {"id", id, "name", name, "source", source, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn, "canRestart", canRestart, "instructionPointerReference", instructionPointerReference, "moduleId", moduleId, "presentationHint", presentationHint}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), 0);
    name = In.string(o.get("name"));
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), 0);
    column = In.integer(o.get("column"), 0);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
    canRestart = In.bool(o.get("canRestart"), null);
    instructionPointerReference = In.string(o.get("instructionPointerReference"));
    moduleId = In.integerOrString(o.get("moduleId"));
    presentationHint = In.constant(o.get("presentationHint"), StackFramePresentationHint.values());
  }
}
