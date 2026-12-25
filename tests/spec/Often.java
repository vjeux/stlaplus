import java.util.Random;
import tlc2.TLCGlobals;
import tlc2.output.EC;
import tlc2.tool.ModelChecker;
/**
 * Often LIBRARY ARGUMENTS OF TLC: like InJava, but another thread does TLC's periodic work every few milliseconds instead of every minute: it stops the worker, checks the temporal properties, and
 * now and then writes a checkpoint. `-Doften=N` says how long it waits at most. What is printed on the way depends on the time, what comes out in the end must not.
 */
public class Often {
  public static void main(String[] a) throws Throwable {
    System.load(a[0]); int most = Integer.getInteger("often", 5); boolean points = !Boolean.getBoolean("often.never.write");
    Thread t = new Thread(() -> {
      Random r = new Random(System.nanoTime()); int n = 0;
      try {
        while (true) {
          Thread.sleep(r.nextInt(most) + 1); if (!(TLCGlobals.mainChecker instanceof ModelChecker)) continue;
          ModelChecker m = (ModelChecker) TLCGlobals.mainChecker; if (r.nextBoolean()) m.forceLiveCheck(); TLCGlobals.chkptDuration = points && r.nextInt(12) == 0 ? 1 : 0;
          int e = m.doPeriodicWork(); if (e != EC.NO_ERROR) { System.out.flush(); System.exit(EC.ExitStatus.errorConstantToExitStatus(e)); }
          n++;
        }
      } catch (java.io.IOException e) { return; // TLC has come to its end meanwhile, and its main thread has deleted the files. Without this class, one thread does both.
      } catch (Throwable e) { e.printStackTrace(); System.exit(99); }
    });
    t.setDaemon(true); t.start(); tlc2.TLC.main(java.util.Arrays.copyOfRange(a, 1, a.length));
  }
}
