import java.util.concurrent.CyclicBarrier;
import tla2sany.semantic.*;
import util.UniqueString;

/**
 * Two threads for each pair: one makes nodes of the semantic graph and writes each one into a field, without a lock, as TLC's workers do with what they have worked out for others. The other one reads the field and looks into the node: what its constructor has written has to be there.
 * In the port, constructors of nodes write their arrays with plain stores, and a fence behind the constructor makes sure of this. Only a real ARM processor can show that one is missing: x86 keeps stores in their order, and so does QEMU on x86.
 *
 *   Nodes PAIRS SECONDS
 *
 * It ends with 1 if somebody has seen a node that wasn't finished. `tests/spec/Threads.java` makes it a part of the program, and a second program without any fence, to see whether a machine shows such a mistake at all.
 */
public class Nodes {
  static final class Box { OpApplNode node; long a, b, c, d, e, f; }
  static volatile boolean stop; static long seen, bad;
  static synchronized void add(long s, long b) { seen += s; bad += b; }
  public static void main(String[] a) throws Exception {
    final int n = Integer.parseInt(a[0]); final long end = System.nanoTime() + Long.parseLong(a[1]) * 1000000000L; final Box[] box = new Box[n]; for (int i = 0; i < n; i++) box[i] = new Box();
    final UniqueString and = UniqueString.uniqueStringOf("\\land"); Context.reInit(); final Thread[] t = new Thread[2 * n];
    for (int i = 0; i < n; i++) {
      final Box b = box[i];
      t[2 * i] = new Thread(() -> { while (!stop) { for (int k = 0; k < 1000; k++) b.node = new OpApplNode(and, new ExprOrOpArgNode[] {null, null, null}, null, null); if (System.nanoTime() > end) stop = true; } });
      t[2 * i + 1] = new Thread(() -> { long s = 0, w = 0; OpApplNode last = null; while (!stop) for (int k = 0; k < 1000; k++) { final OpApplNode o = b.node; if (o == null || o == last) continue; last = o; s++; final ExprOrOpArgNode[] l = o.getArgs(); if (l == null || l.length != 3 || o.getKind() != ASTConstants.OpApplKind || o.getOperator() == null || o.getBdedQuantBounds() == null) w++; } add(s, w); });
    }
    for (final Thread x : t) x.start(); for (final Thread x : t) x.join();
    System.out.println(seen + " nodes were seen by the other thread, " + bad + " of them not finished"); System.exit(bad == 0 && seen > 1000 ? 0 : 1);
  }
}
