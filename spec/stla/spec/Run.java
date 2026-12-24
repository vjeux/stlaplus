package stla.spec;

import java.util.*;
import tlc2.TLCGlobals;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.value.impl.Value;

/**
 * The next states of a worker. Each action is done completely by its code, or by TLC's evaluator as if there were no code: the code hands
 * its states over only after it has come to its end. All that happens to a state afterwards is up to TLC's `Worker`.
 * Each worker has its own, so nothing here is shared. `-Dstla.compile=true` turns it on.
 */
public final class Run {
  private static final boolean ON = Boolean.getBoolean("stla.compile");
  /** 1: machine code; 2: machine code and the interpreter beside it, which must agree; 0: the interpreter alone. */
  private static final int MACHINE = Integer.getInteger("stla.compile.machine", 1);
  private boolean machine;
  private static final int FIRST = Integer.getInteger("stla.compile.after", 200);
  private final Engine engine; private final Action[] actions;
  private long seen, next = FIRST;
  public long compiled, evaluated;
  private Run(Tool tool) { engine = new Engine(tool); actions = tool.getActions(); }
  /** Null if TLC shall do everything: also where it counts what it evaluates, or looks at each step. */
  public static Run of(Tool tool, tlc2.util.IStateWriter all, Worker w, boolean plain) {
    Run r = of(tool, all);
    // No symmetry and no view: then the fingerprint is that of the values of the variables, one after the other.
    if (r != null && plain && tool.getViewSpec() == null && !tool.hasSymmetry() && TLCState.Empty instanceof TLCStateMut) r.plain = w;
    return r;
  }
  private static Run of(Tool tool, tlc2.util.IStateWriter all) { return !ON || all.isConstrained() || TLCGlobals.Coverage.isEnabled() || tool.getMode() != Tool.Mode.MC ? null : new Run(tool); }

  /** The search, if it takes fingerprints instead of states. */
  private Worker plain;
  private List<Value> held; private TLCState from; private int action, place;
  /** Hands the next states of an action over, one by one. */
  private void add(int i, INextStateFunctor to, TLCState s) {
    from = s; action = i;
    for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
      place = p;
      Print f = plain == null ? null : engine.print(i, p); long fp = 0;
      // What goes wrong here goes wrong in TLC's own way with the state itself.
      if (f != null) try { fp = f.of(engine.out, p + 1, held); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { f = null; }
      if (f != null) plain.addFingerprint(s, fp); else to.addElement(s, actions[i], state());
    }
  }
  /** For `Worker`: the state whose fingerprint it has got. */
  public TLCState state() { return engine.state(action, from, place, held); }
  /** Compares the machine code with the interpreter, and the fingerprints with TLC's. */
  private void verify(int i, TLCState s, long[] in) {
    List<TLCState> a = engine.run(i, s, in, held), b = null;
    if (engine.done) {
      b = new ArrayList<>();
      for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
        TLCState t = engine.state(i, s, p, held); b.add(t); Print f = engine.print(i, p);
        if (f != null && plain != null) { String x, y; try { x = "" + f.of(engine.out, p + 1, held); } catch (RuntimeException e) { x = "an error"; } try { y = "" + t.fingerPrint(); } catch (RuntimeException e) { y = "an error"; } if (!x.equals(y)) throw new IllegalStateException("fingerprint " + x + " and not " + y + " for\n" + t); }
      }
    }
    if (!same(a, b)) throw new IllegalStateException("machine code and interpreter differ in action " + actions[i].getLocation() + " from\n" + s);
  }
  private static boolean same(List<TLCState> a, List<TLCState> b) { if (a == null || b == null) return a == b; if (a.size() != b.size()) return false; for (int i = 0; i < a.size(); i++) if (!a.get(i).toString().equals(b.get(i).toString())) return false; return true; }
  public void next(Tool tool, INextStateFunctor to, TLCState s) {
    if (++seen <= next) {
      engine.learn(s);
      if (seen == next) { engine.compile(); machine = MACHINE > 0 && engine.machine(); }
      tool.getNextStates(to, s); evaluated += actions.length;
      return;
    }
    List<Value> held = new ArrayList<>();
    long[] in = engine.read(s, held);
    if (in == null) { // a value of another form: learn from some more states, then compile again
      engine.learn(s); next = seen + Math.min(seen, 100000);
      tool.getNextStates(to, s); evaluated += actions.length;
      return;
    }
    if (machine) { this.held = held; for (int i = 0; i < actions.length; i++) if (engine.go(i, in)) { compiled++; if (MACHINE == 2) verify(i, s, in); add(i, to, s); } else { evaluated++; if (MACHINE == 2) verify(i, s, in); tool.getNextStates(to, s, actions[i]); } return; }
    for (int i = 0; i < actions.length; i++) {
      List<TLCState> out = engine.run(i, s, in, held);
      if (out == null) { evaluated++; tool.getNextStates(to, s, actions[i]); continue; }
      compiled++;
      for (TLCState t : out) to.addElement(s, actions[i], t);
    }
  }
}
