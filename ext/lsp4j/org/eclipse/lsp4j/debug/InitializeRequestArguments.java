package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class InitializeRequestArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String clientID;
  private String clientName;
  private String adapterID;
  private String locale;
  private Boolean linesStartAt1;
  private Boolean columnsStartAt1;
  private String pathFormat;
  private Boolean supportsVariableType;
  private Boolean supportsVariablePaging;
  private Boolean supportsRunInTerminalRequest;
  private Boolean supportsMemoryReferences;
  private Boolean supportsProgressReporting;
  private Boolean supportsInvalidatedEvent;
  private Boolean supportsMemoryEvent;
  private Boolean supportsArgsCanBeInterpretedByShell;
  private Boolean supportsStartDebuggingRequest;
  public String getClientID() { return clientID; }
  public void setClientID(String v) { clientID = v; }
  public String getClientName() { return clientName; }
  public void setClientName(String v) { clientName = v; }
  public String getAdapterID() { return adapterID; }
  public void setAdapterID(String v) { if (v == null) throw missing("adapterID"); adapterID = v; }
  public String getLocale() { return locale; }
  public void setLocale(String v) { locale = v; }
  public Boolean getLinesStartAt1() { return linesStartAt1; }
  public void setLinesStartAt1(Boolean v) { linesStartAt1 = v; }
  public Boolean getColumnsStartAt1() { return columnsStartAt1; }
  public void setColumnsStartAt1(Boolean v) { columnsStartAt1 = v; }
  public String getPathFormat() { return pathFormat; }
  public void setPathFormat(String v) { pathFormat = v; }
  public Boolean getSupportsVariableType() { return supportsVariableType; }
  public void setSupportsVariableType(Boolean v) { supportsVariableType = v; }
  public Boolean getSupportsVariablePaging() { return supportsVariablePaging; }
  public void setSupportsVariablePaging(Boolean v) { supportsVariablePaging = v; }
  public Boolean getSupportsRunInTerminalRequest() { return supportsRunInTerminalRequest; }
  public void setSupportsRunInTerminalRequest(Boolean v) { supportsRunInTerminalRequest = v; }
  public Boolean getSupportsMemoryReferences() { return supportsMemoryReferences; }
  public void setSupportsMemoryReferences(Boolean v) { supportsMemoryReferences = v; }
  public Boolean getSupportsProgressReporting() { return supportsProgressReporting; }
  public void setSupportsProgressReporting(Boolean v) { supportsProgressReporting = v; }
  public Boolean getSupportsInvalidatedEvent() { return supportsInvalidatedEvent; }
  public void setSupportsInvalidatedEvent(Boolean v) { supportsInvalidatedEvent = v; }
  public Boolean getSupportsMemoryEvent() { return supportsMemoryEvent; }
  public void setSupportsMemoryEvent(Boolean v) { supportsMemoryEvent = v; }
  public Boolean getSupportsArgsCanBeInterpretedByShell() { return supportsArgsCanBeInterpretedByShell; }
  public void setSupportsArgsCanBeInterpretedByShell(Boolean v) { supportsArgsCanBeInterpretedByShell = v; }
  public Boolean getSupportsStartDebuggingRequest() { return supportsStartDebuggingRequest; }
  public void setSupportsStartDebuggingRequest(Boolean v) { supportsStartDebuggingRequest = v; }
  protected Object[] fields() { return new Object[] {"clientID", clientID, "clientName", clientName, "adapterID", adapterID, "locale", locale, "linesStartAt1", linesStartAt1, "columnsStartAt1", columnsStartAt1, "pathFormat", pathFormat, "supportsVariableType", supportsVariableType, "supportsVariablePaging", supportsVariablePaging, "supportsRunInTerminalRequest", supportsRunInTerminalRequest, "supportsMemoryReferences", supportsMemoryReferences, "supportsProgressReporting", supportsProgressReporting, "supportsInvalidatedEvent", supportsInvalidatedEvent, "supportsMemoryEvent", supportsMemoryEvent, "supportsArgsCanBeInterpretedByShell", supportsArgsCanBeInterpretedByShell, "supportsStartDebuggingRequest", supportsStartDebuggingRequest}; }
  public void read(com.google.gson.JsonObject o) {
    clientID = In.string(o.get("clientID"));
    clientName = In.string(o.get("clientName"));
    adapterID = In.string(o.get("adapterID"));
    locale = In.string(o.get("locale"));
    linesStartAt1 = In.bool(o.get("linesStartAt1"), null);
    columnsStartAt1 = In.bool(o.get("columnsStartAt1"), null);
    pathFormat = In.string(o.get("pathFormat"));
    supportsVariableType = In.bool(o.get("supportsVariableType"), null);
    supportsVariablePaging = In.bool(o.get("supportsVariablePaging"), null);
    supportsRunInTerminalRequest = In.bool(o.get("supportsRunInTerminalRequest"), null);
    supportsMemoryReferences = In.bool(o.get("supportsMemoryReferences"), null);
    supportsProgressReporting = In.bool(o.get("supportsProgressReporting"), null);
    supportsInvalidatedEvent = In.bool(o.get("supportsInvalidatedEvent"), null);
    supportsMemoryEvent = In.bool(o.get("supportsMemoryEvent"), null);
    supportsArgsCanBeInterpretedByShell = In.bool(o.get("supportsArgsCanBeInterpretedByShell"), null);
    supportsStartDebuggingRequest = In.bool(o.get("supportsStartDebuggingRequest"), null);
  }
}
