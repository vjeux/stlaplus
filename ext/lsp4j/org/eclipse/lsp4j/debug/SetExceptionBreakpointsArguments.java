package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SetExceptionBreakpointsArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String[] filters;
  private ExceptionFilterOptions[] filterOptions;
  private ExceptionOptions[] exceptionOptions;
  public String[] getFilters() { return filters; }
  public void setFilters(String[] v) { if (v == null) throw missing("filters"); filters = v; }
  public ExceptionFilterOptions[] getFilterOptions() { return filterOptions; }
  public void setFilterOptions(ExceptionFilterOptions[] v) { filterOptions = v; }
  public ExceptionOptions[] getExceptionOptions() { return exceptionOptions; }
  public void setExceptionOptions(ExceptionOptions[] v) { exceptionOptions = v; }
  protected Object[] fields() { return new Object[] {"filters", filters, "filterOptions", filterOptions, "exceptionOptions", exceptionOptions}; }
  public void read(com.google.gson.JsonObject o) {
    filters = In.array(o.get("filters"), e -> In.string(e), String[]::new);
    filterOptions = In.array(o.get("filterOptions"), e -> In.data(e, ExceptionFilterOptions::new), ExceptionFilterOptions[]::new);
    exceptionOptions = In.array(o.get("exceptionOptions"), e -> In.data(e, ExceptionOptions::new), ExceptionOptions[]::new);
  }
}
