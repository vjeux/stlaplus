import java.util.*;
import tlc2.TLCGlobals;
import tlc2.output.EC;
import tlc2.tool.ModelChecker;

/**
 * Stopped LIBRARY ARGUMENTS OF TLC: as `InJava`, but somebody stops all workers again and again, at any time, as TLC's main thread does for a checkpoint or for temporal properties. While they are stopped, nothing may change. Afterwards
 * everything has to end as if nobody had stopped them. `-Dstopped.seed=N`, `-Dstopped.nanos=N`: the longest time between two stops. `-Dstopped.end=N`: after so many of them with a store the search ends, as with a time limit.
 */
public class Stopped {
  public static void main(String[] a) throws Throwable {
    System.load(a[0]); Thread t = new Thread(() -> { try { stop(); } catch (Throwable e) { e.printStackTrace(); Runtime.getRuntime().halt(99); } }, "stops"); t.setDaemon(true); t.start();
    tlc2.TLC.main(Arrays.copyOfRange(a, 1, a.length));
  }
  private static int stops, stores, checkpoints, checks, taken;
  private static void stop() throws Throwable {
    Runtime.getRuntime().addShutdownHook(new Thread(() -> { String f = System.getProperty("stla.compile.count"); if (f != null) try (java.io.FileWriter w = new java.io.FileWriter(f, true)) { w.write("stopped " + stops + " times, " + stores + " with a store; " + checkpoints + " checkpoints, " + checks + " checks, everything taken " + taken + " times\n"); } catch (java.io.IOException e) { } }));
    Random r = new Random(Integer.getInteger("stopped.seed", 1)); int most = Integer.getInteger("stopped.nanos", 1000000); long from = 0; String only = System.getProperty("stopped.only", ""); int end = Integer.getInteger("stopped.end", 0);
    while (true) {
      java.util.concurrent.locks.LockSupport.parkNanos(r.nextInt(most) + 1);
      if (!(TLCGlobals.mainChecker instanceof ModelChecker)) continue; ModelChecker c = (ModelChecker) TLCGlobals.mainChecker;
      Object[] w = (Object[]) field(tlc2.tool.AbstractChecker.class, "workers", c); if (c.theStateQueue == null || w == null || w[0] == null || !((Thread) w[0]).isAlive()) continue; if (from == 0) from = System.nanoTime();
      // TLC's main thread begins with the same after 3 seconds, and there must not be two at once. If one stop has taken that long, the run says nothing.
      if (System.nanoTime() - from > 2800000000L) Runtime.getRuntime().halt(98); if (System.nanoTime() - from > 1000000000L) return;
      int k = r.nextInt(8); if (only.equals("stop")) k = 7;
      if (end > 0 && stores >= end) { c.stop(); return; }
      // At the end TLC removes its files. Its own main thread would not write a checkpoint then.
      if (k == 0) { checkpoints++; TLCGlobals.forceChkpt(); try { c.doPeriodicWork(); } catch (java.io.IOException e) { ((Thread) w[0]).join(5000); if (((Thread) w[0]).isAlive()) throw e; return; } continue; }
      if (k == 1 && (Boolean) field(tlc2.tool.AbstractChecker.class, "checkLiveness", c)) { checks++; c.forceLiveCheck(); int e = c.doPeriodicWork(); if (e != EC.NO_ERROR) System.exit(EC.ExitStatus.errorConstantToExitStatus(e)); continue; }
      if (!c.theStateQueue.suspendAll()) continue;
      stops++; boolean store = c.theFPSet.getClass().getName().startsWith("stla.") && stored(c.theFPSet); if (store) stores++;
      String x = now(c); if (r.nextInt(4) == 0) Thread.sleep(1); else Thread.onSpinWait(); String y = now(c); if (!x.equals(y)) throw new IllegalStateException("somebody works while all are stopped: " + x + " and then " + y);
      if (k == 2 && store) { taken++; c.theFPSet.contains(1L); }
      c.theStateQueue.resumeAll();
    }
  }
  private static String now(ModelChecker c) { return c.getStatesGenerated() + " generated, " + c.getDistinctStatesGenerated() + " distinct, " + c.getStateQueueSize() + " in the queue"; }
  private static boolean stored(Object set) throws Exception { return field(set.getClass(), "store", set) != null; }
  private static Object field(Class<?> c, String name, Object of) throws Exception { java.lang.reflect.Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(of); }
}
