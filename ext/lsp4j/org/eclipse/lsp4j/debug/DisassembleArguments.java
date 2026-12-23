package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DisassembleArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String memoryReference;
  private Integer offset;
  private Integer instructionOffset;
  private int instructionCount;
  private Boolean resolveSymbols;
  public String getMemoryReference() { return memoryReference; }
  public void setMemoryReference(String v) { if (v == null) throw missing("memoryReference"); memoryReference = v; }
  public Integer getOffset() { return offset; }
  public void setOffset(Integer v) { offset = v; }
  public Integer getInstructionOffset() { return instructionOffset; }
  public void setInstructionOffset(Integer v) { instructionOffset = v; }
  public int getInstructionCount() { return instructionCount; }
  public void setInstructionCount(int v) { instructionCount = v; }
  public Boolean getResolveSymbols() { return resolveSymbols; }
  public void setResolveSymbols(Boolean v) { resolveSymbols = v; }
  protected Object[] fields() { return new Object[] {"memoryReference", memoryReference, "offset", offset, "instructionOffset", instructionOffset, "instructionCount", instructionCount, "resolveSymbols", resolveSymbols}; }
  public void read(com.google.gson.JsonObject o) {
    memoryReference = In.string(o.get("memoryReference"));
    offset = In.integer(o.get("offset"), null);
    instructionOffset = In.integer(o.get("instructionOffset"), null);
    instructionCount = In.integer(o.get("instructionCount"), 0);
    resolveSymbols = In.bool(o.get("resolveSymbols"), null);
  }
}
