package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class VariablesArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int variablesReference;
  private VariablesArgumentsFilter filter;
  private Integer start;
  private Integer count;
  private ValueFormat format;
  public int getVariablesReference() { return variablesReference; }
  public void setVariablesReference(int v) { variablesReference = v; }
  public VariablesArgumentsFilter getFilter() { return filter; }
  public void setFilter(VariablesArgumentsFilter v) { filter = v; }
  public Integer getStart() { return start; }
  public void setStart(Integer v) { start = v; }
  public Integer getCount() { return count; }
  public void setCount(Integer v) { count = v; }
  public ValueFormat getFormat() { return format; }
  public void setFormat(ValueFormat v) { format = v; }
  protected Object[] fields() { return new Object[] {"variablesReference", variablesReference, "filter", filter, "start", start, "count", count, "format", format}; }
  public void read(com.google.gson.JsonObject o) {
    variablesReference = In.integer(o.get("variablesReference"), 0);
    filter = In.constant(o.get("filter"), VariablesArgumentsFilter.values());
    start = In.integer(o.get("start"), null);
    count = In.integer(o.get("count"), null);
    format = In.data(o.get("format"), ValueFormat::new);
  }
}
