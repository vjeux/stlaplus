import java.nio.file.*;
import java.util.*;

/**
 * Writes models with two errors, some states apart: `java Apart.java DIR`. One state fails, and another one violates the invariant. While one worker of TLC fails, the others go on, so the distance decides which of the two TLC reports: see `Turns`.
 *
 * `H<level>_<distance>_<slow>`: so many states at once, all of one level. `W<ways>_<steps>`: so many ways side by side, and the violation comes so many steps after the error, on another way. All models end with exit code 75 for the error or 12 for the invariant. Run each of them some ten times with 2, 4 and 8
 * workers, and compare how often each comes with Java's TLC.
 */
public class Apart {
  static void put(Path d, String n, String body) throws Exception { Files.writeString(d.resolve(n + ".tla"), "---- MODULE " + n + " ----\nEXTENDS Integers, FiniteSets\nVARIABLES n, k\n" + body + "====\n"); Files.writeString(d.resolve(n + ".cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\nCHECK_DEADLOCK FALSE\n"); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int m = 0;
    for (int w : new int[] {450, 4000}) for (int s : new int[] {3, 10, 20, 40, 80, 150, 300}) for (int slow = 0; slow < 2; slow++, m++)
      put(d, "H" + w + "_" + s + "_" + slow, "Init == n = 0 /\\ k = 0\nUp == n < 24 /\\ n' = n + 1 /\\ k' = 0\nSpread == n = 24 /\\ n' = 25 /\\ k' \\in 1.." + w + "\nGo == n = 25 /\\ n' = 26 /\\ k' = k\nUse == n = 26 /\\ n' = 27 /\\ k' = k "
        + (slow == 0 ? "" : "/\\ Cardinality({x \\in SUBSET (1..6) : x # {k}}) > 0 ") + "/\\ (k = 100 => 1 + \"x\" = 2)\nNext == Up \\/ Spread \\/ Go \\/ Use\nInv == n # 27 \\/ k # " + (100 + s) + "\n");
    for (int w : new int[] {4, 8, 32}) for (int s : new int[] {1, 2, 3, 5, 10, 20, 40}) { m++; put(d, "W" + w + "_" + s, "Init == n = 0 /\\ k \\in 0.." + (w - 1) + "\nNext == n < 60 /\\ n' = n + 1 /\\ k' = k /\\ (IF n = 10 /\\ k = 0 THEN 1 + \"x\" = 2 ELSE TRUE)\nInv == ~(k = 1 /\\ n >= " + (10 + s) + ")\n"); }
    System.out.println(m + " models");
  }
}
