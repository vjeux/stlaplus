package org.eclipse.lsp4j.debug.services;

import java.util.function.BiConsumer;
import org.eclipse.lsp4j.debug.*;

/** Sends each event as a message. */
public final class Events implements IDebugProtocolClient {
  private final BiConsumer<String, Object> send;
  public Events(BiConsumer<String, Object> send) { this.send = send; }
  public void initialized() { send.accept("initialized", null); }
  public void stopped(StoppedEventArguments a) { send.accept("stopped", a); }
  public void continued(ContinuedEventArguments a) { send.accept("continued", a); }
  public void exited(ExitedEventArguments a) { send.accept("exited", a); }
  public void terminated(TerminatedEventArguments a) { send.accept("terminated", a); }
  public void thread(ThreadEventArguments a) { send.accept("thread", a); }
  public void output(OutputEventArguments a) { send.accept("output", a); }
  public void breakpoint(BreakpointEventArguments a) { send.accept("breakpoint", a); }
  public void module(ModuleEventArguments a) { send.accept("module", a); }
  public void loadedSource(LoadedSourceEventArguments a) { send.accept("loadedSource", a); }
  public void process(ProcessEventArguments a) { send.accept("process", a); }
  public void capabilities(CapabilitiesEventArguments a) { send.accept("capabilities", a); }
  public void progressStart(ProgressStartEventArguments a) { send.accept("progressStart", a); }
  public void progressUpdate(ProgressUpdateEventArguments a) { send.accept("progressUpdate", a); }
  public void progressEnd(ProgressEndEventArguments a) { send.accept("progressEnd", a); }
  public void invalidated(InvalidatedEventArguments a) { send.accept("invalidated", a); }
  public void memory(MemoryEventArguments a) { send.accept("memory", a); }
}
