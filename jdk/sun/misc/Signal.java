package sun.misc;

/** A signal of the system. A thread waits for all of them that somebody wants to hear of, and starts another one for each. */
public final class Signal {
  // By number, from 1 on.
  private static final String[] NAMES = {"HUP", "INT", "QUIT", "ILL", "TRAP", "ABRT", "BUS", "FPE", "KILL", "USR1", "SEGV", "USR2", "PIPE", "ALRM", "TERM", "STKFLT", "CHLD", "CONT", "STOP", "TSTP",
      "TTIN", "TTOU", "URG", "XCPU", "XFSZ", "VTALRM", "PROF", "WINCH", "IO", "PWR", "SYS"};
  /** Those that Windows has, and their numbers there. */
  private static final String OF_WINDOWS = " INT=2 ILL=4 FPE=8 SEGV=11 TERM=15 BREAK=21 ABRT=22 ";
  private static final int DEFAULT = 0, IGNORE = 1, HEAR = 2, ASK = -1;
  private static final SignalHandler[] handlers = new SignalHandler[32];
  private static final Signal[] signals = new Signal[32];
  private static boolean hearing;

  static final class Fixed implements SignalHandler {
    private final int kind;
    Fixed(int kind) { this.kind = kind; }
    @Override public void handle(Signal s) { throw new UnsupportedOperationException("invoking " + this + " handler not supported"); }
    @Override public String toString() { return kind == 0 ? "SIG_DFL" : "SIG_IGN"; }
  }
  /** What was there before the program came. */
  private static final class SunMiscHandler implements SignalHandler {
    private final java.util.function.IntConsumer end;
    SunMiscHandler(java.util.function.IntConsumer end) { this.end = end; }
    @Override public void handle(Signal s) { if (end != null) end.accept(s.number); }
  }
  /** Those that Java's machine keeps for itself, but lets a program take. */
  private static final SignalHandler NATIVE = new SunMiscHandler(null);

  private final String name;
  private final int number;
  public Signal(String name) {
    if (name == null) throw new NullPointerException("name");
    this.name = name;
    int n = name.equals("CLD") ? 17 : name.equals("POLL") ? 29 : 0;
    for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) n = i + 1;
    if (Sys.windows()) { int i = OF_WINDOWS.indexOf(" " + name + "="); n = i < 0 ? 0 : Integer.parseInt(OF_WINDOWS.substring(i + name.length() + 2, OF_WINDOWS.indexOf(' ', i + 1))); }
    if (n == 0) throw new IllegalArgumentException("Unknown signal: " + name);
    number = n;
  }
  public int getNumber() { return number; }
  public String getName() { return name; }
  @Override public boolean equals(Object o) { return o instanceof Signal && ((Signal) o).name.equals(name) && ((Signal) o).number == number; }
  @Override public int hashCode() { return number; }
  @Override public String toString() { return "SIG" + name; }

  /** At the start: these three run what is to be done at the end of the program, unless the one that started us ignores them. `-Xrs` says that Java leaves them alone. */
  public static synchronized void begin(java.util.function.IntConsumer end) {
    if (Sys.all('g').contains("-Xrs")) { hearing = true; return; }
    for (String s : Sys.windows() ? new String[] {"INT", "TERM"} : new String[] {"HUP", "INT", "TERM"}) { Signal x = new Signal(s); if (Sys.signal(x.number, ASK) == DEFAULT) hear(x, new SunMiscHandler(end)); }
    // Java writes down what all threads do. Here nobody knows that, but the program goes on, too.
    hear(new Signal(Sys.windows() ? "BREAK" : "QUIT"), y -> System.out.println(String.format("%1$tF %1$tT", new java.util.Date()) + "\nFull thread dump sTLA+: there are no stack traces\n"));
    // Java uses this one for itself.
    if (!Sys.windows() && Sys.signal(12, ASK) == DEFAULT) Sys.signal(12, 3);
  }
  private static void hear(Signal s, SignalHandler h) {
    if (!hearing) { hearing = true; Thread t = new Thread(null, Signal::listen, "Signal Dispatcher"); t.setDaemon(true); t.start(); }
    handlers[s.number] = h;
    signals[s.number] = s;
    Sys.signal(s.number, HEAR);
  }
  private static void listen() {
    for (int n; (n = Sys.nextSignal()) > 0; ) {
      SignalHandler h;
      Signal s;
      synchronized (Signal.class) { h = handlers[n]; s = signals[n]; }
      if (h == null) continue;
      try {
        Thread t = new Thread(null, () -> h.handle(s), s + " handler");
        t.setDaemon(true);
        t.start();
      } catch (OutOfMemoryError e) {
        // Java says here that the program may have to be killed. If the signal ends it, that needs no thread of its own.
        if (h instanceof SunMiscHandler) h.handle(s);
      }
    }
  }
  public static synchronized SignalHandler handle(Signal s, SignalHandler h) {
    int n = s.number;
    boolean quiet = Sys.all('g').contains("-Xrs");
    if (Sys.windows() ? n == 8 || n == 21 || quiet && (n == 2 || n == 15) : n == 3 || n == 4 || n == 8 || n == 9 || n == 11 || n == 19 || quiet && (n == 1 || n == 2 || n == 15)) throw new IllegalArgumentException("Signal already used by VM or OS: " + s);
    java.util.Objects.requireNonNull(h);
    SignalHandler old = handlers[n];
    // Java leaves these three alone if they are ignored, also when the program itself has said so.
    if ((n == 1 || n == 2 || n == 15) && Sys.signal(n, ASK) == IGNORE) { handlers[n] = h instanceof Fixed ? null : h; signals[n] = s; return SignalHandler.SIG_IGN; }
    if (old == null) old = (n == 7 || n == 12 || n == 13 || n == 25) && signals[n] == null ? NATIVE : Sys.signal(n, ASK) == IGNORE ? SignalHandler.SIG_IGN : SignalHandler.SIG_DFL;
    if (h == NATIVE) { handlers[n] = null; signals[n] = null; Sys.signal(n, 3); }
    else if (h instanceof Fixed) { handlers[n] = null; signals[n] = s; Sys.signal(n, ((Fixed) h).kind); }
    else hear(s, h);
    return old;
  }
  public static void raise(Signal s) {
    synchronized (Signal.class) { if (handlers[s.number] == null) throw new IllegalArgumentException("Unhandled signal: " + s); }
    Sys.kill(Sys.getpid(), s.number);
  }
}
