package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Breakpoint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer id;
  private boolean verified;
  private String message;
  private Source source;
  private Integer line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  private String instructionReference;
  private Integer offset;
  public Integer getId() { return id; }
  public void setId(Integer v) { id = v; }
  public boolean isVerified() { return verified; }
  public void setVerified(boolean v) { verified = v; }
  public String getMessage() { return message; }
  public void setMessage(String v) { message = v; }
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
  public String getInstructionReference() { return instructionReference; }
  public void setInstructionReference(String v) { instructionReference = v; }
  public Integer getOffset() { return offset; }
  public void setOffset(Integer v) { offset = v; }
  protected Object[] fields() { return new Object[] {"id", id, "verified", verified, "message", message, "source", source, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn, "instructionReference", instructionReference, "offset", offset}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), null);
    verified = In.bool(o.get("verified"), false);
    message = In.string(o.get("message"));
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), null);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
    instructionReference = In.string(o.get("instructionReference"));
    offset = In.integer(o.get("offset"), null);
  }
}
