package org.junit.runner.notification;

/** Writes a line for each test. */
public class RunNotifier {
  private final java.io.PrintStream out;
  private int run, failed, ignored, assumed;
  public RunNotifier(java.io.PrintStream out) { this.out = out; }
  public void passed(String t) { run++; out.println("passed " + t); }
  public void ignored(String t, String why) { ignored++; out.println("ignored " + t + (why.isEmpty() ? "" : ": " + why)); }
  public void assumed(String t, Throwable e) { assumed++; out.println("not applicable " + t + ": " + e.getMessage()); }
  public void failed(String t, Throwable e) {
    run++;
    failed++;
    out.println("FAILED " + t + ": " + e);
    if (Boolean.getBoolean("junit.trace")) e.printStackTrace(out);
  }
  /** Answers whether all went well. */
  public boolean end() { out.println(run + " tests, " + failed + " failed, " + ignored + " ignored, " + assumed + " not applicable"); return failed == 0; }
}
