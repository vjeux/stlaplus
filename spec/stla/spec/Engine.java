package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.value.impl.*;
import util.UniqueString;

/** For now the check of the compiler: runs the code of each action for each state, and compares the next states with TLC's own, in order. */
public final class Engine {
  final Tool tool; final Compiler comp; final Action[] actions; Shape[] shapes; Code[] codes, tests; int words; Mach[] machs; long[] at; long[] regs, out = new long[4096]; final Action[] invariants;
  public long states, same, asked, other, late; public final Map<String, Integer> why = new TreeMap<>(); public final Map<String, Long> hit = new TreeMap<>(); public String first;
  public Engine(Tool tool) { this.tool = tool; comp = new Compiler(tool); actions = tool.getActions(); invariants = tool.getInvariants(); }
  /** The fingerprint, or what TLC says when there is none. */
  static String print(Value v) { try { return String.valueOf(v.fingerPrint(1)); } catch (RuntimeException e) { return String.valueOf(e.getMessage()); } }
  static Value value(TLCState s, int i) { return (Value) s.lookup(s.getVars()[i].getName()); }

  /** The registers for a state; null if it has another form. */
  long[] read(TLCState s, List<Value> held) {
    long[] in = new long[words + 1]; int[] at = {1};
    try { for (int i = 0; i < shapes.length; i++) if (!shapes[i].write(value(s, i), in, at, held)) return null; } catch (Code.Ask e) { return null; }
    return in;
  }
  /** Turns the code of all actions into machine code. Answers false where that is not possible. */
  boolean machine() { try { return load(); } catch (LinkageError e) { free(); return false; } }
  private boolean load() {
    free(); machs = new Mach[codes.length]; at = new long[codes.length]; int most = 0;
    for (int i = 0; i < codes.length; i++) { machs[i] = new Mach(codes[i]); at[i] = Machine.code(machs[i].code()); if (at[i] == 0) { free(); return false; } most = Math.max(most, codes[i].regs); }
    regs = new long[most]; return true;
  }
  void free() { if (at != null) for (int i = 0; i < at.length; i++) if (at[i] != 0) Machine.free(at[i], machs[i].n); at = null; }
  /** Runs the machine code of an action. False if it asks; else the next states lie in `out`, from word 2 up to the one that out[0] says. */
  boolean go(int action, long[] in) {
    Mach m = machs[action]; int k;
    while (true) {
      System.arraycopy(in, 0, regs, 0, in.length);
      if (out.length < m.most + 2) { out = new long[m.most * 2 + 2]; }
      out[0] = 2; out[1] = out.length - m.most;
      k = Machine.run(at[action], regs, out);
      if (k != 2) { done = k != 0; break; }
      out = new long[out.length * 2];
    }
    return k != 0;
  }
  /** The next state whose words begin at `p`. */
  TLCState state(int action, TLCState s, int p, List<Value> held) {
    V[] v = machs[action].shown.get((int) out[p]); int[] q = {p + 1}; UniqueString[] n = names(s);
    TLCState t = TLCState.Empty.createEmpty(); t.setPredecessor(s).setAction(actions[action]);
    for (int j = 0; j < v.length; j++) t.bind(n[j], V2.read(v[j], out, q, held));
    return t;
  }
  /** Where the words of the next one begin. */
  int after(int action, int p) { return p + 1 + machs[action].states.get((int) out[p]).length; }
  /** Makes the fingerprint of a state from its words; null if that is not possible. */
  Print print(int action, int p) { return machs[action].prints[(int) out[p]]; }
  /** Whether the last run of machine code came to its end. */
  boolean done;
  private UniqueString[] names;
  private UniqueString[] names(TLCState s) { if (names == null) { UniqueString[] l = new UniqueString[s.getVars().length]; for (int i = 0; i < l.length; i++) l[i] = s.getVars()[i].getName(); names = l; } return names; }
  /** The next states by the code of an action, in TLC's order; null if it asks. */
  List<TLCState> run(int action, TLCState s, long[] in, List<Value> held) {
    List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>();
    if (!Code.run(codes[action].all, Arrays.copyOf(in, codes[action].regs), out, regs)) return null;
    List<TLCState> l = new ArrayList<>(out.size());
    for (int k = 0; k < out.size(); k++) { TLCState t = TLCState.Empty.createEmpty(); t.setPredecessor(s).setAction(actions[action]); for (int j = 0; j < shapes.length; j++) t.bind(s.getVars()[j].getName(), V2.build(out.get(k)[j], regs.get(k), held)); l.add(t); }
    return l;
  }

  /** Widens the forms with a state, and answers whether they have changed. */
  public boolean learn(TLCState s) {
    int n = s.getVars().length; boolean changed = shapes == null;
    if (shapes == null) shapes = new Shape[n];
    for (int i = 0; i < n; i++) try { Value v = value(s, i); if (shapes[i] == null) { shapes[i] = Shape.of(v); continue; } long[] r = new long[shapes[i].words()]; if (!shapes[i].write(v, r, new int[1], new ArrayList<>())) { shapes[i] = Shape.join(shapes[i], Shape.of(v)); changed = true; } } catch (Code.Ask x) { shapes[i] = new Shape(Shape.HELD); changed = true; }
    if (changed) codes = null;
    return changed;
  }
  void compile() {
    words = 0; for (Shape s : shapes) words += s.words();
    V[] old = new V[shapes.length]; int[] at = {1};
    for (int i = 0; i < old.length; i++) old[i] = shapes[i].value(at);
    codes = new Code[actions.length];
    for (int i = 0; i < actions.length; i++) {
      int j = i;
      codes[i] = code(old, () -> comp.next(actions[j].pred, null, comp.scope(actions[j].con), new V[old.length]));
    }
    tests = new Code[invariants.length];
    for (int i = 0; i < tests.length; i++) { int j = i; tests[i] = code(old, () -> comp.test(invariants[j])); }
  }
  interface Part { void write(); }
  /** The code of one action or test. */
  Code code(V[] old, Part p) {
    Code c = comp.code = new Code(words + 1, 60000); comp.old = old; comp.deep = 0;
    try { p.write(); } catch (Code.Ask e) { c.ask(e); } catch (Code.TooLong | StackOverflowError e) { c.all.clear(); c.cur = c.all; c.size = 0; c.ask(new Code.Ask("too long")); }
    c.verify(words + 1);
    return c;
  }
  public long right, open, wrong;
  /** Compares the invariants with TLC's. */
  void test(TLCState s, long[] in) {
    for (int i = 0; i < tests.length; i++) {
      long[] r = Arrays.copyOf(in, tests[i].regs);
      if (!Code.run(tests[i].all, r, null, null)) { open++; hit.merge("invariant: " + tests[i].reasons.get(Code.asked), 1L, Long::sum); continue; }
      String t, h = r[0] != 0 ? "true" : "false";
      try { t = String.valueOf(tool.isValid(invariants[i], s)); } catch (RuntimeException e) { t = "an error: " + e.getMessage(); }
      if (t.equals(h)) right++; else { wrong++; if (first == null) first = "invariant " + tool.getInvNames()[i] + " in\n" + s + "\nTLC " + t + ", here " + h; }
    }
  }
  public long printed, unprinted; private final Map<V[], Print> prints = new IdentityHashMap<>();
  /** Compares the fingerprint made from the words of a next state with TLC's. */
  private String prints(TLCState n, V[] state, long[] r, List<Value> held, int k) {
    if (!prints.containsKey(state)) { Print p; try { p = new Print(state); } catch (Code.Ask x) { p = null; } prints.put(state, p); }
    Print p = prints.get(state);
    if (p == null) { unprinted++; return null; }
    List<Integer> l = new ArrayList<>(); for (V v : state) V2.registers(v, l);
    long[] w = new long[l.size() + 1]; for (int i = 0; i < l.size(); i++) w[i + 1] = r[l.get(i)];
    String a, b; try { long f = tlc2.util.FP64.New(); for (int j = 0; j < shapes.length; j++) f = value(n, j).fingerPrint(f); a = String.valueOf(f); } catch (RuntimeException x) { a = "an error"; }
    try { b = String.valueOf(p.of(w, 1, held)); } catch (RuntimeException x) { b = "an error"; }
    printed++;
    return a.equals(b) ? null : "fingerprint of next state " + (k + 1) + ": TLC " + a + ", here " + b;
  }
  /** Compares the next states of all actions for one state. */
  public void check(TLCState s) {
    if (codes == null) compile();
    states++;
    long[] in = new long[words + 1]; int[] at = {1}; List<Value> held = new ArrayList<>();
    for (int i = 0; i < shapes.length; i++) if (!shapes[i].write(value(s, i), in, at, held)) { late++; return; }
    test(s, in);
    for (int i = 0; i < actions.length; i++) {
      List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>();
      long[] r = Arrays.copyOf(in, codes[i].regs);
      if (!Code.run(codes[i].all, r, out, regs)) { asked++; hit.merge(codes[i].reasons.get(Code.asked), 1L, Long::sum); continue; }
      StateVec t; String bad = null;
      try { t = tool.getNextStates(actions[i], s); } catch (RuntimeException e) { t = null; bad = "TLC fails: " + e.getMessage(); }
      if (t != null) {
        if (t.size() != out.size()) bad = t.size() + " next states in TLC, " + out.size() + " here";
        else for (int k = 0; k < out.size() && bad == null; k++) { TLCState n = t.elementAt(k); for (int j = 0; j < shapes.length; j++) { Value x = value(n, j), y = V2.build(out.get(k)[j], regs.get(k), held); boolean f = print(x).equals(print(y)); String p = f && states > 60 ? "" : x.toString(), q = f && states > 60 ? "" : y.toString(); if (!f || !p.equals(q)) { bad = "next state " + (k + 1) + ", " + s.getVars()[j].getName() + ": " + p + " in TLC, " + q + " here"; break; } } }
      }
      if (bad == null && t != null) for (int k = 0; k < out.size() && bad == null; k++) bad = prints(t.elementAt(k), out.get(k), regs.get(k), held, k);
      if (bad == null) same++; else { other++; if (first == null) first = "action " + (i + 1) + " " + actions[i].getLocation() + " from\n" + s + "\n" + bad; }
    }
  }
}
