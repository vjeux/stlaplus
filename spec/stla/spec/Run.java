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
  public static Run of(Tool tool, tlc2.util.IStateWriter all) { return !ON || all.isConstrained() || TLCGlobals.Coverage.isEnabled() || tool.getMode() != Tool.Mode.MC ? null : new Run(tool); }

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
    for (int i = 0; i < actions.length; i++) {
      List<TLCState> out = machine ? engine.fast(i, s, in, held) : engine.run(i, s, in, held);
      if (machine && MACHINE == 2 && !same(out, engine.run(i, s, in, held))) throw new IllegalStateException("machine code and interpreter differ in action " + actions[i].getLocation() + " from\n" + s);
      if (out == null) { evaluated++; tool.getNextStates(to, s, actions[i]); continue; }
      compiled++;
      for (TLCState t : out) to.addElement(s, actions[i], t);
    }
  }
}
