package org.eclipse.lsp4j.debug.services;

import java.util.concurrent.CompletableFuture;
import org.eclipse.lsp4j.debug.*;

public interface IDebugProtocolClient {
  String SCHEMA_VERSION = DebugProtocol.SCHEMA_VERSION;
  default void initialized() {}
  default void stopped(StoppedEventArguments a) {}
  default void continued(ContinuedEventArguments a) {}
  default void exited(ExitedEventArguments a) {}
  default void terminated(TerminatedEventArguments a) {}
  default void thread(ThreadEventArguments a) {}
  default void output(OutputEventArguments a) {}
  default void breakpoint(BreakpointEventArguments a) {}
  default void module(ModuleEventArguments a) {}
  default void loadedSource(LoadedSourceEventArguments a) {}
  default void process(ProcessEventArguments a) {}
  default void capabilities(CapabilitiesEventArguments a) {}
  default void progressStart(ProgressStartEventArguments a) {}
  default void progressUpdate(ProgressUpdateEventArguments a) {}
  default void progressEnd(ProgressEndEventArguments a) {}
  default void invalidated(InvalidatedEventArguments a) {}
  default void memory(MemoryEventArguments a) {}
  default CompletableFuture<RunInTerminalResponse> runInTerminal(RunInTerminalRequestArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> startDebugging(StartDebuggingRequestArguments a) { throw new UnsupportedOperationException(); }
}
