/** Who logs, and what of it is shown. */
import java.util.logging.*;
import java.util.*;
public class Logs {
  static final Logger L = Logger.getLogger("a.b.C"), M = Logger.getLogger(Logs.class.getName());
  static class In { void f() { M.info("in"); } }
  interface D { default void d() { L.warning("default"); } }
  Logs() { L.severe("constructor"); }
  static { L.info("static"); }
  static void g(String s) { L.log(Level.WARNING, "one {0} two {1}", new Object[] {s, 1}); L.log(Level.INFO, "x {0}", s); L.log(Level.SEVERE, "t", new RuntimeException("why")); L.log(Level.INFO, null, s); L.log(Level.INFO, "it's {0}", s); L.log(Level.INFO, "no {1}", s); L.log(Level.INFO, "bad {0", s); L.log(Level.INFO, (String) null); L.log(Level.INFO, "", 5); }
  public static void main(String[] a) {
    g("q"); g(null); new Logs(); new In().f(); new D() {}.d();
    Runnable r = () -> L.info("lambda"); r.run();
    new Thread(() -> M.warning("thread")).start();
    try { Thread.sleep(100); } catch (InterruptedException e) { }
    L.fine("not shown"); L.setLevel(Level.ALL); L.fine("not shown either"); L.setLevel(Level.OFF); L.severe("off"); L.setLevel(Level.SEVERE); L.warning("less"); L.setLevel(null); L.info("again");
    L.logp(Level.INFO, "K", "m", "logp"); L.logp(Level.INFO, null, null, "logp null"); L.logp(Level.INFO, "K", null, "logp half");
    L.info(() -> "supplied"); L.log(Level.CONFIG, "config"); L.log(new Level("MINE", 950) {}, "own level");
    Logger.getGlobal().info("global"); Logger.getAnonymousLogger().info("anonymous"); Logger.getLogger("").info("root");
    Logger p = Logger.getLogger("p"), q = Logger.getLogger("p.q"); p.setLevel(Level.WARNING); q.info("child of WARNING"); q.warning("child"); System.out.println(q.getLevel() + " " + p.getLevel() + " " + q.isLoggable(Level.INFO) + " " + q.isLoggable(Level.SEVERE) + " " + q.getName() + " " + L.getLevel() + " " + Level.parse("INFO") + " " + Level.parse("850").intValue() + " " + Level.INFO.getName() + " " + Level.INFO.equals(Level.parse("800")) + " " + L.getParent().getName() + "|");
    p.setLevel(Level.OFF); q.severe("parent off"); q.setLevel(Level.INFO); q.info("own level again");
    try { Level.parse("NOPE"); } catch (Exception e) { System.out.println(e); } try { L.log(null, "x"); } catch (Exception e) { System.out.println(e); } try { Logger.getLogger(null); } catch (Exception e) { System.out.println(e); }
  }
}
