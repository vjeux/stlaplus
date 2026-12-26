package stla.spec;

import java.util.*;

/**
 * What becomes of the values of a piece of code. Whatever reads a value stands behind all that writes it, but for cells: these are written before a loop, and read and written again in it
 * (`Code.cell`). What is read in a loop and written before it is needed until the end of the loop, because there may be another round.
 */
final class Clean {
  /** How often each register is read; the places in the text where it is touched first and last, -1 for never. */
  final int[] uses, from, to; private int at; private final BitSet used = new BitSet();
  private Clean(int regs) { uses = new int[regs]; from = new int[regs]; to = new int[regs]; Arrays.fill(from, -1); Arrays.fill(to, -1); }

  /** Drops all that nobody needs, from the end to the start. When an instruction is reached, it is known whether anybody reads its value. */
  static void drop(Code c) { new Clean(c.regs).drop(c.all); }
  private void drop(List<Code.Ins> l) {
    int n = l.size(), k = n;
    for (int j = n - 1; j >= 0; j--) {
      Code.Ins i = l.get(j);
      switch (i.op) {
        case Code.ASK: break;
        case Code.TRY: drop(i.yes); if (i.yes.isEmpty()) continue; break;
        // The next round may read a cell further up than it is written.
        case Code.LOOP: cells(i.yes); drop(i.yes); if (i.yes.isEmpty()) continue; uses[i.a]++; break;
        case Code.EMIT: for (int r : words(i)) uses[r]++; break;
        case Code.RESULT: uses[i.a]++; break;
        case Code.CALL: case Code.RETURN: for (int r : i.in) uses[r]++; break;
        case Code.IF: {
          if (i.no != null) { drop(i.no); if (i.no.isEmpty()) i.no = null; }
          if (i.yes != null) drop(i.yes);
          if ((i.yes == null || i.yes.isEmpty()) && i.no == null) continue;
          uses[i.a]++; break;
        }
        default: {
          if (uses[i.op == Code.MOVE ? (int) i.k : i.to] == 0) continue;
          if (i.op == Code.CONST) break;
          uses[i.a]++; if (i.op != Code.MOVE) uses[i.b]++; if (i.op == Code.PICK) uses[i.c]++;
        }
      }
      l.set(--k, i);
    }
    l.subList(0, k).clear();
  }
  private void cells(List<Code.Ins> l) { if (l != null) for (Code.Ins i : l) { if (i.op == Code.MOVE) uses[i.a]++; cells(i.yes); cells(i.no); } }
  private static List<Integer> words(Code.Ins i) { List<Integer> l = new ArrayList<>(); for (V v : i.state) V2.registers(v, l); if (i.key >= 0) l.add(i.key); return l; }

  /**
   * From where to where each value is needed. Reads and writes of one instruction count as the same place, so its result never overlaps with what it
   * reads. A value is never written again after somebody has read it, unless it was a MOVE, as for cells: `Whole` relies on that when it uses results again.
   */
  static Clean life(Code c) { Clean l = new Clean(c.regs); l.look(c.all); return l; }
  private void read(int r) { copy(r); used.set(r); }
  private void copy(int r) { uses[r]++; if (from[r] < 0) from[r] = at; to[r] = at; if (loop != null) loop.set(r); }
  private void write(int r) { if (used.get(r)) throw new IllegalStateException("a register is written after it was read"); if (from[r] < 0) from[r] = at; to[r] = at; }
  /** What the loops around the present place have read. */
  private BitSet loop;
  private void look(List<Code.Ins> l) {
    for (Code.Ins i : l) {
      at++;
      switch (i.op) {
        case Code.ASK: break;
        case Code.CONST: write(i.to); break;
        case Code.EMIT: for (int r : words(i)) read(r); break;
        case Code.RESULT: read(i.a); break;
        case Code.RETURN: for (int r : i.in) read(r); break;
        case Code.CALL: for (int r : i.in) read(r); write(i.to); for (int k = 0; k < i.f.results; k++) write(i.a + k); break;
        case Code.TRY: from[i.to] = at; look(i.yes); at++; to[i.to] = at; break;
        case Code.IF: read(i.a); if (i.yes != null) look(i.yes); if (i.no != null) look(i.no); break;
        case Code.MOVE: copy(i.a); write((int) i.k); break;
        case Code.LOOP: {
          read(i.a); write(i.to); int start = at; BitSet outer = loop; loop = new BitSet(); loop.set(i.a); loop.set(i.to); look(i.yes); at++;
          for (int r = loop.nextSetBit(0); r >= 0; r = loop.nextSetBit(r + 1)) if (from[r] <= start) { to[r] = at; if (outer != null) outer.set(r); }
          loop = outer; break;
        }
        default: read(i.a); if (i.op != Code.COUNT) read(i.b); if (i.op == Code.PICK) read(i.c); write(i.to);
      }
    }
  }
}
