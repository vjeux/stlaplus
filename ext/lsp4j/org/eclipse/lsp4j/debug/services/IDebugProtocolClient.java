package org.eclipse.lsp4j.debug.services;

import java.util.concurrent.CompletableFuture;
import org.eclipse.lsp4j.debug.*;

public interface IDebugProtocolClient {
  String SCHEMA_VERSION = DebugProtocol.SCHEMA_VERSION;
  default void initialized() { throw new UnsupportedOperationException(); }
  default void stopped(StoppedEventArguments a) { throw new UnsupportedOperationException(); }
  default void continued(ContinuedEventArguments a) { throw new UnsupportedOperationException(); }
  default void exited(ExitedEventArguments a) { throw new UnsupportedOperationException(); }
  default void terminated(TerminatedEventArguments a) { throw new UnsupportedOperationException(); }
  default void thread(ThreadEventArguments a) { throw new UnsupportedOperationException(); }
  default void output(OutputEventArguments a) { throw new UnsupportedOperationException(); }
  default void breakpoint(BreakpointEventArguments a) { throw new UnsupportedOperationException(); }
  default void module(ModuleEventArguments a) { throw new UnsupportedOperationException(); }
  default void loadedSource(LoadedSourceEventArguments a) { throw new UnsupportedOperationException(); }
  default void process(ProcessEventArguments a) { throw new UnsupportedOperationException(); }
  default void capabilities(CapabilitiesEventArguments a) { throw new UnsupportedOperationException(); }
  default void progressStart(ProgressStartEventArguments a) { throw new UnsupportedOperationException(); }
  default void progressUpdate(ProgressUpdateEventArguments a) { throw new UnsupportedOperationException(); }
  default void progressEnd(ProgressEndEventArguments a) { throw new UnsupportedOperationException(); }
  default void invalidated(InvalidatedEventArguments a) { throw new UnsupportedOperationException(); }
  default void memory(MemoryEventArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<RunInTerminalResponse> runInTerminal(RunInTerminalRequestArguments a) { throw new UnsupportedOperationException(); }
  default CompletableFuture<Void> startDebugging(StartDebuggingRequestArguments a) { throw new UnsupportedOperationException(); }
}
