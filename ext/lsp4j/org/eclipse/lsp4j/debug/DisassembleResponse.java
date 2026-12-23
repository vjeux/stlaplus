package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class DisassembleResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private DisassembledInstruction[] instructions;
  public DisassembledInstruction[] getInstructions() { return instructions; }
  public void setInstructions(DisassembledInstruction[] v) { if (v == null) throw missing("instructions"); instructions = v; }
  protected Object[] fields() { return new Object[] {"instructions", instructions}; }
  public void read(com.google.gson.JsonObject o) {
    instructions = In.array(o.get("instructions"), e -> In.data(e, DisassembledInstruction::new), DisassembledInstruction[]::new);
  }
}
