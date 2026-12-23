package org.eclipse.lsp4j.debug.services;

import com.google.gson.JsonObject;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.eclipse.lsp4j.debug.*;
import org.eclipse.lsp4j.jsonrpc.json.In;

public interface IDebugProtocolServer {
  String SCHEMA_VERSION = DebugProtocol.SCHEMA_VERSION;
  default CompletableFuture<Void> cancel(CancelArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Capabilities> initialize(InitializeRequestArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> configurationDone(ConfigurationDoneArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> launch(Map<String, Object> a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> attach(Map<String, Object> a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> restart(RestartArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> disconnect(DisconnectArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> terminate(TerminateArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<BreakpointLocationsResponse> breakpointLocations(BreakpointLocationsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetBreakpointsResponse> setBreakpoints(SetBreakpointsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetFunctionBreakpointsResponse> setFunctionBreakpoints(SetFunctionBreakpointsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetExceptionBreakpointsResponse> setExceptionBreakpoints(SetExceptionBreakpointsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<DataBreakpointInfoResponse> dataBreakpointInfo(DataBreakpointInfoArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetDataBreakpointsResponse> setDataBreakpoints(SetDataBreakpointsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetInstructionBreakpointsResponse> setInstructionBreakpoints(SetInstructionBreakpointsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ContinueResponse> continue_(ContinueArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> next(NextArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> stepIn(StepInArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> stepOut(StepOutArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> stepBack(StepBackArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> reverseContinue(ReverseContinueArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> restartFrame(RestartFrameArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> goto_(GotoArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> pause(PauseArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<StackTraceResponse> stackTrace(StackTraceArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ScopesResponse> scopes(ScopesArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<VariablesResponse> variables(VariablesArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetVariableResponse> setVariable(SetVariableArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SourceResponse> source(SourceArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ThreadsResponse> threads() { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> terminateThreads(TerminateThreadsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ModulesResponse> modules(ModulesArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<LoadedSourcesResponse> loadedSources(LoadedSourcesArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<EvaluateResponse> evaluate(EvaluateArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<SetExpressionResponse> setExpression(SetExpressionArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<StepInTargetsResponse> stepInTargets(StepInTargetsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<GotoTargetsResponse> gotoTargets(GotoTargetsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<CompletionsResponse> completions(CompletionsArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ExceptionInfoResponse> exceptionInfo(ExceptionInfoArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<ReadMemoryResponse> readMemory(ReadMemoryArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<WriteMemoryResponse> writeMemory(WriteMemoryArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<DisassembleResponse> disassemble(DisassembleArguments a) { throw new UnsupportedOperationException(); }

  /** Runs a request by its name in the protocol. `In.UNKNOWN` if there is none. */
  static CompletableFuture<?> request(IDebugProtocolServer s, String name, JsonObject a) {
    switch (name) {
      case "cancel": return s.cancel(In.data(a, CancelArguments::new));
      case "initialize": return s.initialize(In.data(a, InitializeRequestArguments::new));
      case "configurationDone": return s.configurationDone(In.data(a, ConfigurationDoneArguments::new));
      case "launch": return s.launch(In.map(a));
      case "attach": return s.attach(In.map(a));
      case "restart": return s.restart(In.data(a, RestartArguments::new));
      case "disconnect": return s.disconnect(In.data(a, DisconnectArguments::new));
      case "terminate": return s.terminate(In.data(a, TerminateArguments::new));
      case "breakpointLocations": return s.breakpointLocations(In.data(a, BreakpointLocationsArguments::new));
      case "setBreakpoints": return s.setBreakpoints(In.data(a, SetBreakpointsArguments::new));
      case "setFunctionBreakpoints": return s.setFunctionBreakpoints(In.data(a, SetFunctionBreakpointsArguments::new));
      case "setExceptionBreakpoints": return s.setExceptionBreakpoints(In.data(a, SetExceptionBreakpointsArguments::new));
      case "dataBreakpointInfo": return s.dataBreakpointInfo(In.data(a, DataBreakpointInfoArguments::new));
      case "setDataBreakpoints": return s.setDataBreakpoints(In.data(a, SetDataBreakpointsArguments::new));
      case "setInstructionBreakpoints": return s.setInstructionBreakpoints(In.data(a, SetInstructionBreakpointsArguments::new));
      case "continue": return s.continue_(In.data(a, ContinueArguments::new));
      case "next": return s.next(In.data(a, NextArguments::new));
      case "stepIn": return s.stepIn(In.data(a, StepInArguments::new));
      case "stepOut": return s.stepOut(In.data(a, StepOutArguments::new));
      case "stepBack": return s.stepBack(In.data(a, StepBackArguments::new));
      case "reverseContinue": return s.reverseContinue(In.data(a, ReverseContinueArguments::new));
      case "restartFrame": return s.restartFrame(In.data(a, RestartFrameArguments::new));
      case "goto": return s.goto_(In.data(a, GotoArguments::new));
      case "pause": return s.pause(In.data(a, PauseArguments::new));
      case "stackTrace": return s.stackTrace(In.data(a, StackTraceArguments::new));
      case "scopes": return s.scopes(In.data(a, ScopesArguments::new));
      case "variables": return s.variables(In.data(a, VariablesArguments::new));
      case "setVariable": return s.setVariable(In.data(a, SetVariableArguments::new));
      case "source": return s.source(In.data(a, SourceArguments::new));
      case "threads": return s.threads();
      case "terminateThreads": return s.terminateThreads(In.data(a, TerminateThreadsArguments::new));
      case "modules": return s.modules(In.data(a, ModulesArguments::new));
      case "loadedSources": return s.loadedSources(In.data(a, LoadedSourcesArguments::new));
      case "evaluate": return s.evaluate(In.data(a, EvaluateArguments::new));
      case "setExpression": return s.setExpression(In.data(a, SetExpressionArguments::new));
      case "stepInTargets": return s.stepInTargets(In.data(a, StepInTargetsArguments::new));
      case "gotoTargets": return s.gotoTargets(In.data(a, GotoTargetsArguments::new));
      case "completions": return s.completions(In.data(a, CompletionsArguments::new));
      case "exceptionInfo": return s.exceptionInfo(In.data(a, ExceptionInfoArguments::new));
      case "readMemory": return s.readMemory(In.data(a, ReadMemoryArguments::new));
      case "writeMemory": return s.writeMemory(In.data(a, WriteMemoryArguments::new));
      case "disassemble": return s.disassemble(In.data(a, DisassembleArguments::new));
      default: return In.UNKNOWN;
    }
  }
}
