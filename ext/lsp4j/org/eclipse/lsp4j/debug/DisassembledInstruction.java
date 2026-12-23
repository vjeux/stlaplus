package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DisassembledInstruction extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String address;
  private String instructionBytes;
  private String instruction;
  private String symbol;
  private Source location;
  private Integer line;
  private Integer column;
  private Integer endLine;
  private Integer endColumn;
  public String getAddress() { return address; }
  public void setAddress(String v) { if (v == null) throw missing("address"); address = v; }
  public String getInstructionBytes() { return instructionBytes; }
  public void setInstructionBytes(String v) { instructionBytes = v; }
  public String getInstruction() { return instruction; }
  public void setInstruction(String v) { if (v == null) throw missing("instruction"); instruction = v; }
  public String getSymbol() { return symbol; }
  public void setSymbol(String v) { symbol = v; }
  public Source getLocation() { return location; }
  public void setLocation(Source v) { location = v; }
  public Integer getLine() { return line; }
  public void setLine(Integer v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Integer getEndLine() { return endLine; }
  public void setEndLine(Integer v) { endLine = v; }
  public Integer getEndColumn() { return endColumn; }
  public void setEndColumn(Integer v) { endColumn = v; }
  protected Object[] fields() { return new Object[] {"address", address, "instructionBytes", instructionBytes, "instruction", instruction, "symbol", symbol, "location", location, "line", line, "column", column, "endLine", endLine, "endColumn", endColumn}; }
  public void read(com.google.gson.JsonObject o) {
    address = In.string(o.get("address"));
    instructionBytes = In.string(o.get("instructionBytes"));
    instruction = In.string(o.get("instruction"));
    symbol = In.string(o.get("symbol"));
    location = In.data(o.get("location"), Source::new);
    line = In.integer(o.get("line"), null);
    column = In.integer(o.get("column"), null);
    endLine = In.integer(o.get("endLine"), null);
    endColumn = In.integer(o.get("endColumn"), null);
  }
}
