package java.lang;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Runtime {
  private static final Runtime ONE = new Runtime();
  private final List<Thread> hooks = new ArrayList<>();
  private boolean down;

  public static Runtime getRuntime() { return ONE; }
  /** As many as the process may use, and not more than its control groups give time for. */
  public int availableProcessors() { return Sys.processors(); }
  public long maxMemory() { return Sys.memory(0); }
  public long totalMemory() { return Sys.memory(1); }
  public long freeMemory() { return Sys.memory(1) - Sys.memory(2); }
  @Fx("gc") public native void gc();
  private void check() { if (down) throw new IllegalStateException("Shutdown in progress"); }
  public void addShutdownHook(Thread hook) { synchronized (hooks) { check(); if (hooks.contains(hook)) throw new IllegalArgumentException("Hook previously registered"); hooks.add(hook); } }
  public boolean removeShutdownHook(Thread hook) { synchronized (hooks) { check(); return hooks.remove(hook); } }
  private static void allowed(int code) { SecurityManager s = System.getSecurityManager(); if (s != null) s.checkExit(code); }
  public void exit(int code) { allowed(code); end(code); }
  /** Where whoever comes second waits. */
  private final Object never = new Object();
  /** Whatever goes wrong here, the program ends, as in Java. Often it ends because the memory is full, so nothing that has to work needs any. */
  void end(int code) {
    boolean first;
    synchronized (hooks) { first = !down; down = true; }
    // As in Java, who comes second waits for ever.
    if (!first) synchronized (never) { while (true) try { never.wait(); } catch (InterruptedException | OutOfMemoryError e) { } }
    // What was kept back for the text of an error is for the hooks now. From here on nobody changes the list.
    Native.reserve = null;
    int n = hooks.size();
    for (int i = 0; i < n; i++) try { hooks.get(i).start(); } catch (Throwable e) { }
    for (int i = 0; i < n; i++) try { while (true) try { hooks.get(i).join(); break; } catch (InterruptedException | OutOfMemoryError e) { } } catch (Throwable e) { }
    try { File.deleteAtExit(); } catch (Throwable e) { }
    Sys.exit(code);
  }
  public void halt(int code) { allowed(code); Sys.exit(code); }
  public Process exec(String command) throws IOException { return exec(command, null, null); }
  public Process exec(String command, String[] envp, File dir) throws IOException {
    if (command.isEmpty()) throw new IllegalArgumentException("Empty command");
    List<String> l = new ArrayList<>();
    for (StringTokenizer t = new StringTokenizer(command); t.hasMoreTokens(); ) l.add(t.nextToken());
    return exec(l.toArray(new String[0]), envp, dir);
  }
  public Process exec(String[] cmdarray) throws IOException { return exec(cmdarray, null, null); }
  public Process exec(String[] cmdarray, String[] envp, File dir) throws IOException {
    ProcessBuilder b = new ProcessBuilder(cmdarray).directory(dir);
    if (envp != null) { b.environment().clear(); for (String e : envp) { int i = e.indexOf('='); if (i > 0) b.environment().put(e.substring(0, i), e.substring(i + 1)); } }
    return b.start();
  }
}
