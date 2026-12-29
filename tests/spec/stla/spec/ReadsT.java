package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.tool.impl.*;
import tlc2.util.Context;
import tlc2.value.IValue;
import tlc2.value.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;
import util.UniqueString;

/**
 * ReadsT SPEC CONFIG [STATES [PAIRS [SEED]]]: whether each condition of the invariants depends on nothing but the words that `Compiler.reads` names for it. The search leaves out a condition if a step has changed none of them, so a word that is
 * forgotten there would be a violated invariant that nobody reports. To wait for such a violation finds next to nothing. So this asks directly: a state gets other values in all words that a condition is said not to read, taken from other states, and
 * the condition has to say the same as before. That is asked twice, of the code for this condition alone, and of TLC for its text: where the code leaves something to TLC, TLC can read more than the code has.
 * And each condition alone has to be false in the code exactly where TLC says so, or it would never be looked at.
 */
public final class ReadsT {
  /** A name that stands for something which depends on the state: then there is no such context for TLC. */
  private static final class Unknown extends RuntimeException { }
  private static Context context(Compiler.Scope s) {
    List<Compiler.Scope> l = new ArrayList<>(); for (; s != Compiler.Scope.Empty; s = s.next) l.add(s);
    Context c = Context.Empty; for (int i = l.size() - 1; i >= 0; i--) c = c.cons(l.get(i).name, value(l.get(i).value)); return c;
  }
  private static Object value(Object v) {
    if (v instanceof V.Known) return ((V.Known) v).v; if (v instanceof V.Other) return ((V.Other) v).v; if (v instanceof V) throw new Unknown();
    return v instanceof Compiler.Lazy ? new LazyValue(((Compiler.Lazy) v).expr, context(((Compiler.Lazy) v).scope), CostModel.DO_NOT_RECORD) : v;
  }
  /** A state that remembers which variables somebody has asked it for. */
  private static final class Watched extends TLCState {
    private final TLCState s; final BitSet seen; Watched(TLCState s, BitSet seen) { this.s = s; this.seen = seen; }
    /** Before TLC takes a value that it remembers for this state, it compares the states (`TLCState.isSubset`). Nothing of that gets into the value, so it does not count. */
    private static final StackWalker WALK = StackWalker.getInstance();
    private static boolean compares() { return WALK.walk(f -> f.skip(2).findFirst().map(x -> x.getMethodName().equals("isSubset")).orElse(false)); }
    @Override public IValue lookup(UniqueString v) { if (!compares()) seen.set(v.getVarLoc()); return s.lookup(v); }
    @Override public boolean containsKey(UniqueString v) { return s.containsKey(v); } @Override public TLCState bind(UniqueString n, IValue v) { return s.bind(n, v); } @Override public TLCState bind(SymbolNode n, IValue v) { return s.bind(n, v); } @Override public TLCState unbind(UniqueString n) { return s.unbind(n); }
    @Override public TLCState copy() { return new Watched(s.copy(), seen); } @Override public TLCState deepCopy() { return new Watched(s.deepCopy(), seen); } @Override public StateVec addToVec(StateVec v) { return v.addElement(this); } @Override public void deepNormalize() { s.deepNormalize(); } @Override public long fingerPrint() { return s.fingerPrint(); }
    @Override public boolean allAssigned() { return s.allAssigned(); } @Override public Set<OpDeclNode> getUnassigned() { return s.getUnassigned(); } @Override public TLCState createEmpty() { return s.createEmpty(); }
    @Override public String toString() { return s.toString(); } @Override public String toString(TLCState l) { return s.toString(l); } @Override public String toString(UniqueString[] v, TLCState l) { return s.toString(v, l); }
  }
  private static int count(Code.Text l, int op) { int n = 0; if (l != null) for (Code.Ins i = l.first; i != null; i = i == l.last ? null : i.next) n += (i.op == op && (op != Code.IF || i.no != null && !i.no.isEmpty() && !Code.ends(i.no)) ? 1 : 0) + count(i.yes, op) + count(i.no, op); return n; }
  /** What TLC says to an expression: 1, 0, 2 if it fails, 3 for anything else. */
  private static int says(Tool t, SemanticNode e, Compiler.Scope c, TLCState s) {
    Context x = context(c); try { IValue v = t.eval(e, x, s); return v instanceof BoolValue ? ((BoolValue) v).val ? 1 : 0 : 3; } catch (RuntimeException | StackOverflowError q) { return 2; }
  }
  /** What the code says if only the conditions with this bit are looked at; 2 if it asks. */
  private static int says(Code c, long[] w, int words, long mask, Terms t) { long[] r = new long[c.regs]; System.arraycopy(w, 1, r, 1, words); r[words + 1] = mask; return Code.run(c, r, null, null, t) ? (int) r[0] : 2; }
  /** Runs the code, as `Code.run` does, and notes each word of the state that an instruction takes on the way, also where it makes no difference. False if it asks. */
  private static boolean go(Code.Text l, long[] r, int words, BitSet seen, Terms t, int deep) {
    if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) {
      int[] in; switch (i.op) { case Code.CONST: case Code.ASK: in = new int[0]; break; case Code.CALL: case Code.RETURN: in = i.in; break; case Code.PICK: in = new int[] {i.a, i.b, i.c}; break; case Code.MOVE: case Code.IF: case Code.LOOP: case Code.RESULT: case Code.COUNT: case Code.AT: in = new int[] {i.a}; break; default: in = new int[] {i.a, i.b}; }
      for (int x : in) if (x > 0 && x <= words) seen.set(x);
      switch (i.op) {
        case Code.CONST: r[i.to] = i.k; break; case Code.ASK: return false; case Code.AT: r[i.to] = Code.table(i.k)[(int) r[i.a]]; break; case Code.READ: r[i.to] = t.cell(Terms.form(r[i.a]), (int) (r[i.b] + i.k)); break; case Code.FIELD: r[i.to] = t.field(Terms.form(r[i.a]), (int) i.k); break; case Code.PICK: r[i.to] = r[i.a] != 0 ? r[i.b] : r[i.c]; break; case Code.MOVE: r[(int) i.k] = r[i.a]; break;
        case Code.LOOK: r[i.to] = t.ask(i.k, r[i.a], r[i.b]); break; case Code.RESULT: r[0] = r[i.a]; break; case Code.RETURN: for (int k = 0; k < i.in.length; k++) r[i.a + k] = r[i.in[k]]; break;
        case Code.IF: if (!go(r[i.a] != 0 ? i.yes : i.no, r, words, seen, t, deep)) return false; break;
        case Code.LOOP: for (long k = 0, n = r[i.a]; k < n; k++) { r[i.to] = k; if (!go(i.yes, r, words, seen, t, deep)) return false; if (i.b > 0 && r[i.b] != 0) break; } break;
        case Code.CALL: { Function f = i.f; r[i.to] = 0; if (deep >= Function.DEEP) break; long[] q = new long[f.code.regs]; for (int k = 0; k < f.args; k++) q[Function.HEAD + k] = r[i.in[k]]; if (!go(f.code.all, q, 0, seen, t, deep + 1)) break; r[i.to] = 1; System.arraycopy(q, Function.HEAD + f.args, r, i.a, f.results); break; }
        case Code.EMIT: case Code.TRY: throw new IllegalStateException("next states in a condition"); default: r[i.to] = Code.work(i.op, r[i.a], r[i.b]);
      }
    }
    return true;
  }
  /** The words of `a` where `u` has them, else those of `b`. What stands behind the end of a sequence is zero, so two of different lengths are not mixed, and neither are the ends of an interval. */
  private static void mix(Shape s, long[] a, long[] b, BitSet u, long[] m, int[] at) {
    if (s.kind == Shape.FCN) { for (Shape p : s.parts) mix(p, a, b, u, m, at); return; }
    int from = at[0], n = s.words(); if (s.kind == Shape.SEQ && a[from] == b[from]) { m[from] = a[from]; at[0]++; for (Shape p : s.parts) mix(p, a, b, u, m, at); return; }
    at[0] += n; if (s.kind == Shape.SEQ || s.kind == Shape.RANGE) { int k = u.nextSetBit(from); System.arraycopy(k >= 0 && k < from + n ? a : b, from, m, from, n); return; }
    for (int i = from; i < from + n; i++) m[i] = u.get(i) ? a[i] : b[i];
  }
  private static long[] mix(Shape[] l, long[] a, long[] b, BitSet u) { long[] m = new long[a.length]; int[] at = {1}; for (Shape s : l) mix(s, a, b, u, m, at); return m; }
  /** Conditions with the same text: those for the parts of one value stand for one expression together. */
  private static final class Text { final SemanticNode e; final Compiler.Scope c; final BitSet reads = new BitSet(); /** Those of its conditions. */ long bits; /** Whether the code leaves it to TLC for some states. */ boolean left; Text(SemanticNode e, Compiler.Scope c) { this.e = e; this.c = c; } }

  public static void main(String[] a) throws Exception {
    tlc2.util.FP64.Init(1); int most = a.length > 2 ? Integer.parseInt(a[2]) : 300, pairs = a.length > 3 ? Integer.parseInt(a[3]) : 300; Random rnd = new Random(a.length > 4 ? Long.parseLong(a[4]) : 1);
    ToolIO.out = new java.io.PrintStream(java.io.OutputStream.nullOutputStream()); ToolIO.err = ToolIO.out; java.io.PrintStream o = System.out; FastTool tool;
    try { tool = new FastTool(a[0], a[1], new SimpleFilenameToStream()); } catch (Throwable e) { o.println("NOT READ " + e); return; }
    Set<Long> seen = new HashSet<>(); ArrayDeque<TLCState> q = new ArrayDeque<>(); List<TLCState> all = new ArrayList<>();
    try {
      StateVec v = tool.getInitStates(); for (int i = 0; i < v.size() && all.size() < most; i++) if (tool.isInModel(v.elementAt(i)) && seen.add(v.elementAt(i).fingerPrint())) { q.add(v.elementAt(i)); all.add(v.elementAt(i)); }
      while (!q.isEmpty() && all.size() < most) { TLCState s = q.poll(); for (Action x : tool.getActions()) { StateVec n = tool.getNextStates(x, s); for (int i = 0; i < n.size(); i++) { TLCState t = n.elementAt(i); if (tool.isInModel(t) && tool.isInActions(s, t) && seen.add(t.fingerPrint())) { q.add(t); all.add(t); } } } }
    } catch (Throwable e) { }
    if (all.isEmpty()) { o.println("NO STATES"); return; }
    Engine n = new Engine(tool); for (TLCState s : all) n.learn(s); for (Shape s : n.shapes) if (s.holds()) { o.println("HELD"); return; }
    n.compile(); Code c = n.tests()[3]; if (c == null) { o.println("NO INVARIANT"); return; } BitSet[] about = n.comp.reads(c, n.old); if (about == null) { o.println("NOT IN PARTS"); return; }
    List<long[]> rows = new ArrayList<>(), good = new ArrayList<>();
    for (TLCState s : all) { long[] w = n.read(s); if (w == null) continue; w = Arrays.copyOf(w, n.words + 2); rows.add(w); boolean holds = true; try { for (Action x : tool.getInvariants()) holds &= tool.isValid(x, s); } catch (Throwable e) { holds = false; } if (holds) good.add(w); }
    if (good.isEmpty()) { o.println("NO ROWS"); return; }
    List<Text> texts = new ArrayList<>(); int always = 0, unknown = 0; for (Compiler.Piece p : c.pieces) { Text t = null; for (Text x : texts) if (x.e == p.text && x.c == p.scope) t = x; if (t == null) texts.add(t = new Text(p.text, p.scope)); t.reads.or(about[p.bit]); t.bits |= 1L << p.bit; t.left |= p.code == null || Compiler.leaves(p.code); if (about[p.bit].get(0)) always++; }
    int loops = 0, elses = 0, left = 0; for (Compiler.Piece p : c.pieces) if (p.code != null) { loops += count(p.code, Code.LOOP); elses += count(p.code, Code.IF); }
    long byCode = 0, byTlc = 0, false_ = 0, watched = 0; String bad = null;
    // Each text alone: the code with the bits of its conditions has to say what TLC says, or ask. Where a bit stands for several texts, one of them has to be false if the code says so.
    long alone = 0; int calls = 0, moves = 0; for (Compiler.Piece p : c.pieces) if (p.code != null) { calls += count(p.code, Code.CALL); moves += count(p.code, Code.MOVE); }
    for (int k = 0; k < rows.size() && bad == null; k++) {
      TLCState x = n.state(rows.get(k), 0, 1); int[] tlc = new int[texts.size()]; boolean known = true; for (int i = 0; i < tlc.length; i++) try { tlc[i] = says(tool, texts.get(i).e, texts.get(i).c, x); } catch (Unknown e) { tlc[i] = -1; known = false; }
      for (int i = 0; i < tlc.length && bad == null; i++) {
        if (tlc[i] < 0) continue; long m = texts.get(i).bits; int u = says(c, rows.get(k), n.words, m, n.terms), lowest = 1; for (int j = 0; j < tlc.length; j++) if ((texts.get(j).bits & m) != 0) lowest = tlc[j] == 1 ? lowest : 0; alone++;
        if (u == 1 && tlc[i] != 1 || u == 0 && lowest == 1) bad = "the code says " + u + " and TLC " + tlc[i] + " to " + texts.get(i).e.getLocation() + " alone, bits " + Long.toBinaryString(m) + ", for\n" + x;
      }
      if (known && bad == null) { int u = says(c, rows.get(k), n.words, -1L, n.terms); boolean each = true; for (int t : tlc) each &= t == 1; if (u != 2 && (u == 1) != each) bad = "the code says " + u + " to all conditions for\n" + x; }
    }
    long ran = 0; for (int b = 0; b < about.length && bad == null; b++) if (about[b] != null && !about[b].get(0)) for (int k = 0; k < Math.min(pairs, rows.size()) && bad == null; k++) {
      long[] r = new long[c.regs]; System.arraycopy(rows.get(k), 1, r, 1, n.words); r[n.words + 1] = 1L << b; BitSet took = new BitSet(); go(c.all, r, n.words, took, n.terms, 1); ran++; took.andNot(about[b]); if (!took.isEmpty()) bad = "the code for bit " + b + " takes the words " + took + ", but nobody says so, in\n" + n.state(rows.get(k), 0, 1);
    }
    for (Text t : texts) {
      if (!t.left || t.reads.get(0)) continue; left++;
      for (int k = 0; k < Math.min(pairs, rows.size()) && bad == null; k++) {
        TLCState x = n.state(rows.get(k), 0, 1); BitSet looked = new BitSet(); try { says(tool, t.e, t.c, new Watched(x, looked)); } catch (Unknown e) { break; } watched++;
        for (int v = looked.nextSetBit(0); v >= 0 && bad == null; v = looked.nextSetBit(v + 1)) for (int w : V2.registers(n.old[v], new ArrayList<>())) if (!t.reads.get(w)) bad = "TLC looks at " + TLCState.Empty.getVars()[v].getName() + " for " + t.e.getLocation() + ", but nobody says so, in\n" + x;
      }
    }
    for (int k = 0; k < pairs && bad == null; k++) {
      long[] x = rows.get(rnd.nextInt(rows.size())), y = new long[n.words + 2]; int at = 1; for (Shape s : n.shapes) { System.arraycopy(good.get(rnd.nextInt(good.size())), at, y, at, s.words()); at += s.words(); }
      for (int b = 0; b < about.length && bad == null; b++) {
        if (about[b] == null || about[b].get(0)) continue; long[] m = mix(n.shapes, x, y, about[b]); if (Arrays.equals(m, x)) continue;
        int u = says(c, x, n.words, 1L << b, n.terms), v = says(c, m, n.words, 1L << b, n.terms); byCode++; if (u == 0) false_++; if (u != v) bad = "the code for bit " + b + " says " + u + " and " + v + " for\n" + n.state(x, 0, 1) + "and\n" + n.state(m, 0, 1);
      }
      for (Iterator<Text> i = texts.iterator(); i.hasNext() && bad == null; ) {
        Text t = i.next(); if (t.reads.get(0)) continue; long[] m = mix(n.shapes, x, y, t.reads); if (Arrays.equals(m, x)) continue; int u, v;
        try { u = says(tool, t.e, t.c, n.state(x, 0, 1)); v = says(tool, t.e, t.c, n.state(m, 0, 1)); } catch (Unknown e) { unknown++; i.remove(); continue; }
        byTlc++; if (u != v) bad = "TLC says " + u + " and " + v + " to " + t.e.getLocation() + " for\n" + n.state(x, 0, 1) + "and\n" + n.state(m, 0, 1);
      }
    }
    o.println((bad == null ? "ok " : "DIFFERENT ") + rows.size() + " states, " + c.pieces.size() + " conditions, " + always + " looked at each time, " + unknown + " without a context, " + byCode + " by code, " + byTlc + " by TLC, " + false_ + " false, " + loops + " loops, " + elses + " with two sides, " + left + " texts left to TLC for some states, " + watched + " watched, " + ran + " runs, " + alone + " alone, " + calls + " calls, " + moves + " moves, reads " + Integer.toHexString(Arrays.hashCode(about)) + (bad == null ? "" : "\n" + bad));
  }
}
