package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Capabilities extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean supportsConfigurationDoneRequest;
  private Boolean supportsFunctionBreakpoints;
  private Boolean supportsConditionalBreakpoints;
  private Boolean supportsHitConditionalBreakpoints;
  private Boolean supportsEvaluateForHovers;
  private ExceptionBreakpointsFilter[] exceptionBreakpointFilters;
  private Boolean supportsStepBack;
  private Boolean supportsSetVariable;
  private Boolean supportsRestartFrame;
  private Boolean supportsGotoTargetsRequest;
  private Boolean supportsStepInTargetsRequest;
  private Boolean supportsCompletionsRequest;
  private String[] completionTriggerCharacters;
  private Boolean supportsModulesRequest;
  private ColumnDescriptor[] additionalModuleColumns;
  private ChecksumAlgorithm[] supportedChecksumAlgorithms;
  private Boolean supportsRestartRequest;
  private Boolean supportsExceptionOptions;
  private Boolean supportsValueFormattingOptions;
  private Boolean supportsExceptionInfoRequest;
  private Boolean supportTerminateDebuggee;
  private Boolean supportSuspendDebuggee;
  private Boolean supportsDelayedStackTraceLoading;
  private Boolean supportsLoadedSourcesRequest;
  private Boolean supportsLogPoints;
  private Boolean supportsTerminateThreadsRequest;
  private Boolean supportsSetExpression;
  private Boolean supportsTerminateRequest;
  private Boolean supportsDataBreakpoints;
  private Boolean supportsReadMemoryRequest;
  private Boolean supportsWriteMemoryRequest;
  private Boolean supportsDisassembleRequest;
  private Boolean supportsCancelRequest;
  private Boolean supportsBreakpointLocationsRequest;
  private Boolean supportsClipboardContext;
  private Boolean supportsSteppingGranularity;
  private Boolean supportsInstructionBreakpoints;
  private Boolean supportsExceptionFilterOptions;
  private Boolean supportsSingleThreadExecutionRequests;
  public Boolean getSupportsConfigurationDoneRequest() { return supportsConfigurationDoneRequest; }
  public void setSupportsConfigurationDoneRequest(Boolean v) { supportsConfigurationDoneRequest = v; }
  public Boolean getSupportsFunctionBreakpoints() { return supportsFunctionBreakpoints; }
  public void setSupportsFunctionBreakpoints(Boolean v) { supportsFunctionBreakpoints = v; }
  public Boolean getSupportsConditionalBreakpoints() { return supportsConditionalBreakpoints; }
  public void setSupportsConditionalBreakpoints(Boolean v) { supportsConditionalBreakpoints = v; }
  public Boolean getSupportsHitConditionalBreakpoints() { return supportsHitConditionalBreakpoints; }
  public void setSupportsHitConditionalBreakpoints(Boolean v) { supportsHitConditionalBreakpoints = v; }
  public Boolean getSupportsEvaluateForHovers() { return supportsEvaluateForHovers; }
  public void setSupportsEvaluateForHovers(Boolean v) { supportsEvaluateForHovers = v; }
  public ExceptionBreakpointsFilter[] getExceptionBreakpointFilters() { return exceptionBreakpointFilters; }
  public void setExceptionBreakpointFilters(ExceptionBreakpointsFilter[] v) { exceptionBreakpointFilters = v; }
  public Boolean getSupportsStepBack() { return supportsStepBack; }
  public void setSupportsStepBack(Boolean v) { supportsStepBack = v; }
  public Boolean getSupportsSetVariable() { return supportsSetVariable; }
  public void setSupportsSetVariable(Boolean v) { supportsSetVariable = v; }
  public Boolean getSupportsRestartFrame() { return supportsRestartFrame; }
  public void setSupportsRestartFrame(Boolean v) { supportsRestartFrame = v; }
  public Boolean getSupportsGotoTargetsRequest() { return supportsGotoTargetsRequest; }
  public void setSupportsGotoTargetsRequest(Boolean v) { supportsGotoTargetsRequest = v; }
  public Boolean getSupportsStepInTargetsRequest() { return supportsStepInTargetsRequest; }
  public void setSupportsStepInTargetsRequest(Boolean v) { supportsStepInTargetsRequest = v; }
  public Boolean getSupportsCompletionsRequest() { return supportsCompletionsRequest; }
  public void setSupportsCompletionsRequest(Boolean v) { supportsCompletionsRequest = v; }
  public String[] getCompletionTriggerCharacters() { return completionTriggerCharacters; }
  public void setCompletionTriggerCharacters(String[] v) { completionTriggerCharacters = v; }
  public Boolean getSupportsModulesRequest() { return supportsModulesRequest; }
  public void setSupportsModulesRequest(Boolean v) { supportsModulesRequest = v; }
  public ColumnDescriptor[] getAdditionalModuleColumns() { return additionalModuleColumns; }
  public void setAdditionalModuleColumns(ColumnDescriptor[] v) { additionalModuleColumns = v; }
  public ChecksumAlgorithm[] getSupportedChecksumAlgorithms() { return supportedChecksumAlgorithms; }
  public void setSupportedChecksumAlgorithms(ChecksumAlgorithm[] v) { supportedChecksumAlgorithms = v; }
  public Boolean getSupportsRestartRequest() { return supportsRestartRequest; }
  public void setSupportsRestartRequest(Boolean v) { supportsRestartRequest = v; }
  public Boolean getSupportsExceptionOptions() { return supportsExceptionOptions; }
  public void setSupportsExceptionOptions(Boolean v) { supportsExceptionOptions = v; }
  public Boolean getSupportsValueFormattingOptions() { return supportsValueFormattingOptions; }
  public void setSupportsValueFormattingOptions(Boolean v) { supportsValueFormattingOptions = v; }
  public Boolean getSupportsExceptionInfoRequest() { return supportsExceptionInfoRequest; }
  public void setSupportsExceptionInfoRequest(Boolean v) { supportsExceptionInfoRequest = v; }
  public Boolean getSupportTerminateDebuggee() { return supportTerminateDebuggee; }
  public void setSupportTerminateDebuggee(Boolean v) { supportTerminateDebuggee = v; }
  public Boolean getSupportSuspendDebuggee() { return supportSuspendDebuggee; }
  public void setSupportSuspendDebuggee(Boolean v) { supportSuspendDebuggee = v; }
  public Boolean getSupportsDelayedStackTraceLoading() { return supportsDelayedStackTraceLoading; }
  public void setSupportsDelayedStackTraceLoading(Boolean v) { supportsDelayedStackTraceLoading = v; }
  public Boolean getSupportsLoadedSourcesRequest() { return supportsLoadedSourcesRequest; }
  public void setSupportsLoadedSourcesRequest(Boolean v) { supportsLoadedSourcesRequest = v; }
  public Boolean getSupportsLogPoints() { return supportsLogPoints; }
  public void setSupportsLogPoints(Boolean v) { supportsLogPoints = v; }
  public Boolean getSupportsTerminateThreadsRequest() { return supportsTerminateThreadsRequest; }
  public void setSupportsTerminateThreadsRequest(Boolean v) { supportsTerminateThreadsRequest = v; }
  public Boolean getSupportsSetExpression() { return supportsSetExpression; }
  public void setSupportsSetExpression(Boolean v) { supportsSetExpression = v; }
  public Boolean getSupportsTerminateRequest() { return supportsTerminateRequest; }
  public void setSupportsTerminateRequest(Boolean v) { supportsTerminateRequest = v; }
  public Boolean getSupportsDataBreakpoints() { return supportsDataBreakpoints; }
  public void setSupportsDataBreakpoints(Boolean v) { supportsDataBreakpoints = v; }
  public Boolean getSupportsReadMemoryRequest() { return supportsReadMemoryRequest; }
  public void setSupportsReadMemoryRequest(Boolean v) { supportsReadMemoryRequest = v; }
  public Boolean getSupportsWriteMemoryRequest() { return supportsWriteMemoryRequest; }
  public void setSupportsWriteMemoryRequest(Boolean v) { supportsWriteMemoryRequest = v; }
  public Boolean getSupportsDisassembleRequest() { return supportsDisassembleRequest; }
  public void setSupportsDisassembleRequest(Boolean v) { supportsDisassembleRequest = v; }
  public Boolean getSupportsCancelRequest() { return supportsCancelRequest; }
  public void setSupportsCancelRequest(Boolean v) { supportsCancelRequest = v; }
  public Boolean getSupportsBreakpointLocationsRequest() { return supportsBreakpointLocationsRequest; }
  public void setSupportsBreakpointLocationsRequest(Boolean v) { supportsBreakpointLocationsRequest = v; }
  public Boolean getSupportsClipboardContext() { return supportsClipboardContext; }
  public void setSupportsClipboardContext(Boolean v) { supportsClipboardContext = v; }
  public Boolean getSupportsSteppingGranularity() { return supportsSteppingGranularity; }
  public void setSupportsSteppingGranularity(Boolean v) { supportsSteppingGranularity = v; }
  public Boolean getSupportsInstructionBreakpoints() { return supportsInstructionBreakpoints; }
  public void setSupportsInstructionBreakpoints(Boolean v) { supportsInstructionBreakpoints = v; }
  public Boolean getSupportsExceptionFilterOptions() { return supportsExceptionFilterOptions; }
  public void setSupportsExceptionFilterOptions(Boolean v) { supportsExceptionFilterOptions = v; }
  public Boolean getSupportsSingleThreadExecutionRequests() { return supportsSingleThreadExecutionRequests; }
  public void setSupportsSingleThreadExecutionRequests(Boolean v) { supportsSingleThreadExecutionRequests = v; }
  protected Object[] fields() { return new Object[] {"supportsConfigurationDoneRequest", supportsConfigurationDoneRequest, "supportsFunctionBreakpoints", supportsFunctionBreakpoints, "supportsConditionalBreakpoints", supportsConditionalBreakpoints, "supportsHitConditionalBreakpoints", supportsHitConditionalBreakpoints, "supportsEvaluateForHovers", supportsEvaluateForHovers, "exceptionBreakpointFilters", exceptionBreakpointFilters, "supportsStepBack", supportsStepBack, "supportsSetVariable", supportsSetVariable, "supportsRestartFrame", supportsRestartFrame, "supportsGotoTargetsRequest", supportsGotoTargetsRequest, "supportsStepInTargetsRequest", supportsStepInTargetsRequest, "supportsCompletionsRequest", supportsCompletionsRequest, "completionTriggerCharacters", completionTriggerCharacters, "supportsModulesRequest", supportsModulesRequest, "additionalModuleColumns", additionalModuleColumns, "supportedChecksumAlgorithms", supportedChecksumAlgorithms, "supportsRestartRequest", supportsRestartRequest, "supportsExceptionOptions", supportsExceptionOptions, "supportsValueFormattingOptions", supportsValueFormattingOptions, "supportsExceptionInfoRequest", supportsExceptionInfoRequest, "supportTerminateDebuggee", supportTerminateDebuggee, "supportSuspendDebuggee", supportSuspendDebuggee, "supportsDelayedStackTraceLoading", supportsDelayedStackTraceLoading, "supportsLoadedSourcesRequest", supportsLoadedSourcesRequest, "supportsLogPoints", supportsLogPoints, "supportsTerminateThreadsRequest", supportsTerminateThreadsRequest, "supportsSetExpression", supportsSetExpression, "supportsTerminateRequest", supportsTerminateRequest, "supportsDataBreakpoints", supportsDataBreakpoints, "supportsReadMemoryRequest", supportsReadMemoryRequest, "supportsWriteMemoryRequest", supportsWriteMemoryRequest, "supportsDisassembleRequest", supportsDisassembleRequest, "supportsCancelRequest", supportsCancelRequest, "supportsBreakpointLocationsRequest", supportsBreakpointLocationsRequest, "supportsClipboardContext", supportsClipboardContext, "supportsSteppingGranularity", supportsSteppingGranularity, "supportsInstructionBreakpoints", supportsInstructionBreakpoints, "supportsExceptionFilterOptions", supportsExceptionFilterOptions, "supportsSingleThreadExecutionRequests", supportsSingleThreadExecutionRequests}; }
  public void read(com.google.gson.JsonObject o) {
    supportsConfigurationDoneRequest = In.bool(o.get("supportsConfigurationDoneRequest"), null);
    supportsFunctionBreakpoints = In.bool(o.get("supportsFunctionBreakpoints"), null);
    supportsConditionalBreakpoints = In.bool(o.get("supportsConditionalBreakpoints"), null);
    supportsHitConditionalBreakpoints = In.bool(o.get("supportsHitConditionalBreakpoints"), null);
    supportsEvaluateForHovers = In.bool(o.get("supportsEvaluateForHovers"), null);
    exceptionBreakpointFilters = In.array(o.get("exceptionBreakpointFilters"), e -> In.data(e, ExceptionBreakpointsFilter::new), ExceptionBreakpointsFilter[]::new);
    supportsStepBack = In.bool(o.get("supportsStepBack"), null);
    supportsSetVariable = In.bool(o.get("supportsSetVariable"), null);
    supportsRestartFrame = In.bool(o.get("supportsRestartFrame"), null);
    supportsGotoTargetsRequest = In.bool(o.get("supportsGotoTargetsRequest"), null);
    supportsStepInTargetsRequest = In.bool(o.get("supportsStepInTargetsRequest"), null);
    supportsCompletionsRequest = In.bool(o.get("supportsCompletionsRequest"), null);
    completionTriggerCharacters = In.array(o.get("completionTriggerCharacters"), e -> In.string(e), String[]::new);
    supportsModulesRequest = In.bool(o.get("supportsModulesRequest"), null);
    additionalModuleColumns = In.array(o.get("additionalModuleColumns"), e -> In.data(e, ColumnDescriptor::new), ColumnDescriptor[]::new);
    supportedChecksumAlgorithms = In.array(o.get("supportedChecksumAlgorithms"), e -> In.constant(e, ChecksumAlgorithm.values()), ChecksumAlgorithm[]::new);
    supportsRestartRequest = In.bool(o.get("supportsRestartRequest"), null);
    supportsExceptionOptions = In.bool(o.get("supportsExceptionOptions"), null);
    supportsValueFormattingOptions = In.bool(o.get("supportsValueFormattingOptions"), null);
    supportsExceptionInfoRequest = In.bool(o.get("supportsExceptionInfoRequest"), null);
    supportTerminateDebuggee = In.bool(o.get("supportTerminateDebuggee"), null);
    supportSuspendDebuggee = In.bool(o.get("supportSuspendDebuggee"), null);
    supportsDelayedStackTraceLoading = In.bool(o.get("supportsDelayedStackTraceLoading"), null);
    supportsLoadedSourcesRequest = In.bool(o.get("supportsLoadedSourcesRequest"), null);
    supportsLogPoints = In.bool(o.get("supportsLogPoints"), null);
    supportsTerminateThreadsRequest = In.bool(o.get("supportsTerminateThreadsRequest"), null);
    supportsSetExpression = In.bool(o.get("supportsSetExpression"), null);
    supportsTerminateRequest = In.bool(o.get("supportsTerminateRequest"), null);
    supportsDataBreakpoints = In.bool(o.get("supportsDataBreakpoints"), null);
    supportsReadMemoryRequest = In.bool(o.get("supportsReadMemoryRequest"), null);
    supportsWriteMemoryRequest = In.bool(o.get("supportsWriteMemoryRequest"), null);
    supportsDisassembleRequest = In.bool(o.get("supportsDisassembleRequest"), null);
    supportsCancelRequest = In.bool(o.get("supportsCancelRequest"), null);
    supportsBreakpointLocationsRequest = In.bool(o.get("supportsBreakpointLocationsRequest"), null);
    supportsClipboardContext = In.bool(o.get("supportsClipboardContext"), null);
    supportsSteppingGranularity = In.bool(o.get("supportsSteppingGranularity"), null);
    supportsInstructionBreakpoints = In.bool(o.get("supportsInstructionBreakpoints"), null);
    supportsExceptionFilterOptions = In.bool(o.get("supportsExceptionFilterOptions"), null);
    supportsSingleThreadExecutionRequests = In.bool(o.get("supportsSingleThreadExecutionRequests"), null);
  }
}
