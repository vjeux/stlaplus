package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetBreakpointsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Source source;
  private SourceBreakpoint[] breakpoints;
  private int[] lines;
  private Boolean sourceModified;
  public Source getSource() { return source; }
  public void setSource(Source v) { if (v == null) throw missing("source"); source = v; }
  public SourceBreakpoint[] getBreakpoints() { return breakpoints; }
  public void setBreakpoints(SourceBreakpoint[] v) { breakpoints = v; }
  public int[] getLines() { return lines; }
  public void setLines(int[] v) { lines = v; }
  public Boolean getSourceModified() { return sourceModified; }
  public void setSourceModified(Boolean v) { sourceModified = v; }
  protected Object[] fields() { return new Object[] {"source", source, "breakpoints", breakpoints, "lines", lines, "sourceModified", sourceModified}; }
  public void read(com.google.gson.JsonObject o) {
    source = In.data(o.get("source"), Source::new);
    breakpoints = In.array(o.get("breakpoints"), e -> In.data(e, SourceBreakpoint::new), SourceBreakpoint[]::new);
    lines = In.integers(o.get("lines"));
    sourceModified = In.bool(o.get("sourceModified"), null);
  }
}
