import java.lang.reflect.Field;
import java.lang.reflect.Method;
import tlc2.TLCGlobals;
import tlc2.tool.ModelChecker;
/**
 * States ARGUMENTS OF TLC: Java's TLC, and at the end the file with the states that it has found is complete. For each state it has a record, in the order in which they were found: where the state before it stands, the worker, and the fingerprint. TLC never writes the last part of it, because nobody
 * reads the file after a run. sTLA+ does the same with `-Dstla.compile.sum=true` in a run that ends without an error. So a wrong value in a state is noticed, also if there are as many states as there should be: nothing that TLC prints shows that. `Found` compares the two files.
 */
public class States {
  public static void main(String[] a) throws Throwable {
    System.setProperty("tlc2.tool.ModelChecker.vetoCleanup", "true");
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      try {
        if (!(TLCGlobals.mainChecker instanceof ModelChecker)) return; Object t = ((ModelChecker) TLCGlobals.mainChecker).trace; Field w = t.getClass().getDeclaredField("workers"); w.setAccessible(true);
        for (Object x : (Object[]) w.get(t)) { if (x == null) continue; Field r = x.getClass().getDeclaredField("raf"); r.setAccessible(true); Object f = r.get(x); Method m = f.getClass().getMethod("flush"); m.invoke(f); }
      } catch (Throwable e) { System.out.println("The file with the states can't be completed: " + e); System.out.flush(); }
    }));
    tlc2.TLC.main(a);
  }
}
