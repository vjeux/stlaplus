package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.QuietTool;
import tlc2.util.Context;
import tlc2.value.impl.*;

/** For tests: what TLC's evaluator says to the next states that the code has made, see `-Dstla.compile.machine=2`. */
final class Judge {
  private final Engine engine; private final QuietTool quiet; private Action[] actions; /** Whether TLC takes the fingerprint of something else than the whole state, so that a part of it can stay as it was written. */ private final boolean hidden;
  Judge(Engine e) { engine = e; quiet = e.comp.quiet; hidden = e.tool.getViewSpec() != null || Keys.symmetric(e.tool); }
  /** Steps that TLC's evaluator may take for the next states of one action. */
  private static final int MOST = 3000000;

  /**
   * Compares the next states that the code of an action has made with those of TLC's evaluator, their number, their order, and each value with the way it is written. If TLC keeps one of them
   * without a list, the code has to ask.
   */
  void compare(int i, TLCState s, List<TLCState> l) {
    if (actions == null) actions = copies(); if (actions[i] == null) return; List<TLCState> r = new ArrayList<>(); java.util.function.Supplier<String> at = () -> " in action " + actions[i].getLocation() + " from\n" + s; // only for an error: the text of a set counts what it is made of, and that lists TLC's own object
    // Up to symmetry TLC can fail when it makes the fingerprint, because it compares values for it. It says so itself when it gets the state.
    boolean[] made = {false}; INextStateFunctor f = new INextStateFunctor() { @Override public Object addElement(TLCState x, Action y, TLCState t) { made[0] = true; t.fingerPrint(); made[0] = false; r.add(t.copy()); return this; } };
    try { quiet.allow(MOST); quiet.follow(); follow(actions[i].con, engine.actions[i].con); quiet.walk(actions[i], s, f); } catch (QuietTool.Stop e) { return; } catch (RuntimeException | StackOverflowError e) { if (made[0] && (engine.keys != null ? !engine.keys.asks() : engine.tool.getViewSpec() != null)) return; /* the VIEW fails, and the code leaves that to TLC */ throw new IllegalStateException("TLC fails" + at.get() + "\n" + e); }
    if (r.size() != l.size()) throw new IllegalStateException(l.size() + " next states, and " + r.size() + " by TLC" + at.get());
    for (int k = 0; k < r.size(); k++) for (int j = 0; j < engine.shapes.length; j++) {
      Value v = engine.given(l.get(k), j), w = engine.given(r.get(k), j);
      if (!alike(v, w)) throw new IllegalStateException(v.getClass().getSimpleName() + " " + v + ", and " + w.getClass().getSimpleName() + " " + w + " by TLC" + at.get());
    }
  }
  /**
   * Whether two values are written in the same way. What TLC keeps without a list has to be the very same object: the code can copy it, but knows nothing of it.
   * That is so for a function, too, after its fingerprint has filled in the list of its values: IsFiniteSet and the texts of some errors still tell the difference.
   * With a VIEW that leaves a function out, nobody has sorted what stands in its domain yet, {2, 0} in {2, 0} :> 7 or [b |-> 1, a |-> 2] in [b |-> 1, a |-> 2] :> 7, and the code has. So TLC's value is compared as it is when somebody has sorted it: that nobody sees the difference is the question of `Unsorted`, and not of this check.
   * A set there is sorted by TLC itself before it says how many there are, goes through them or writes them. Only `\in`, `\cup`, `\cap` and `\` look at them as they stand, and get the same members, or an error: for that one TLC's evaluator makes all states on the way again (`Exact`).
   */
  private boolean alike(Value a, Value b) {
    if (a == b) return true; Value c = settled(b); if (c != null) b = c; if (!Engine.listed(b) && Terms.keeps(b)) return Terms.keeps(a) && same(a, b); if (Engine.listed(b)) return Engine.listed(a) && Questions.written(a, b) && a.toString().equals(b.toString()); if (hidden) { Value s = Questions.sorted(b); if (s != null) return alike(a, s); } if (a.getClass() != b.getClass()) return false;
    if (a instanceof TupleValue) return alike(((TupleValue) a).elems, ((TupleValue) b).elems); if (a instanceof RecordValue) { RecordValue x = ((RecordValue) a).snapshot(), y = ((RecordValue) b).snapshot(); return Arrays.equals(x.names, y.names) && alike(x.values, y.values); }
    if (a instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; return (f.intv == null) == (g.intv == null) && (f.intv != null ? f.intv.equals(g.intv) : alike(f.domain, g.domain)) && alike(f.values, g.values); } return false;
  }
  /**
   * A set that TLC keeps as it was written, with the lists that it was written from sorted: {{k}} in S \ {{k}}. The code has sorted them already. TLC only asks them what is in them, and not even that any more as soon as it has listed the whole, so nobody can tell. Null if there is nothing to sort, or if a list has something in it that
   * TLC has not listed.
   */
  private static Value settled(Value v) {
    if (Engine.listed(v)) return null; boolean two = v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue; if (!(two || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue || v.getClass() == SubsetValue.class || v instanceof UnionValue)) return null;
    Value[] p = tlc2.value.impl.Filled.parts(v).clone(); boolean other = false; for (int i = 0; i < p.length; i++) if (!Engine.listed(p[i])) { Value w = p[i] instanceof SetEnumValue ? Questions.sorted(p[i]) : settled(p[i]); if (w != null) { p[i] = w; other = true; } else if (p[i] instanceof SetEnumValue) return null; } if (!other) return null;
    // With a list of the whole, that is what counts from now on: the other one gets it, too.
    Value w = made(v, p); if (tlc2.value.impl.Filled.itself(v)) try { w.fingerPrint(tlc2.util.FP64.New()); } catch (RuntimeException e) { return null; } return w;
  }
  private static Value made(Value v, Value[] p) {
    if (v instanceof SetCupValue) return new SetCupValue(p[0], p[1]); if (v instanceof SetCapValue) return new SetCapValue(p[0], p[1]); if (v instanceof SetDiffValue) return new SetDiffValue(p[0], p[1]); if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(p[0], p[1]);
    if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), p, true); if (v instanceof SetOfTuplesValue) return new SetOfTuplesValue(p); return v instanceof UnionValue ? new UnionValue(p[0]) : new SubsetValue(p[0]);
  }
  /** Two sets that TLC keeps as they were written. With a VIEW, one that nobody has listed yet can have no number, though the same one in a state has: then it goes by what they are and how they are written. */
  private boolean same(Value a, Value b) { try { return engine.terms.kept(a) == engine.terms.kept(b); } catch (Code.Ask e) { return a.getClass() == b.getClass() && a.toString().equals(b.toString()); } }
  private boolean alike(Value[] a, Value[] b) { if (a.length != b.length) return false; for (int i = 0; i < a.length; i++) if (!alike(a[i], b[i])) return false; return true; }

  /** The arguments of an action are copies as well. They get the lists that TLC's own objects have by now, see `QuietTool.follow`. */
  private static void follow(Context mine, Context own) {
    for (; !own.isEmpty() && !mine.isEmpty(); own = own.next(), mine = mine.next()) {
      Object v = own.getValue(), w = mine.getValue(); if (v == w) continue;
      if (v instanceof LazyValue && w instanceof LazyValue) follow(((LazyValue) w).con, ((LazyValue) v).con); else if (v instanceof Value && w instanceof Value) Filled.follow((Value) w, (Value) v);
    }
  }
  // TLC keeps the values of arguments, so it has to have its own.
  private Action[] copies() {
    Action[] l = engine.actions, r = new Action[l.length];
    for (int i = 0; i < l.length; i++) try { r[i] = new Action(l[i].pred, copy(l[i].con), l[i].getOpDef()); } catch (Code.Ask e) { }
    return r;
  }
  private static Context copy(Context c) {
    List<Context> l = new ArrayList<>(); for (; !c.isEmpty(); c = c.next()) l.add(c); Context r = Context.Empty;
    for (int i = l.size() - 1; i >= 0; i--) { Object v = l.get(i).getValue(); if (l.get(i).getName() == null) throw new Code.Ask("a branch of a context"); r = r.cons(l.get(i).getName(), v instanceof LazyValue ? new LazyValue(((LazyValue) v).expr, copy(((LazyValue) v).con), tlc2.tool.coverage.CostModel.DO_NOT_RECORD) : v instanceof Value && !(v instanceof OpValue) && !Engine.listed((Value) v) ? Compiler.late((Value) v) ? Questions.sorted((Value) v) : Compiler.fresh((Value) v) : v); }
    return r;
  }
}
