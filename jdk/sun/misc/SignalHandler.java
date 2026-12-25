package sun.misc;

/** What to do when a signal comes. */
public interface SignalHandler {
  SignalHandler SIG_DFL = new Signal.Fixed(0), SIG_IGN = new Signal.Fixed(1);
  void handle(Signal s);
}
