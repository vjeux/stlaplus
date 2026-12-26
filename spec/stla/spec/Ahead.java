package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.QuietTool;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Where a search will come to: some random walks from a state, which a quiet evaluator of TLC works out. Only the forms of the values are taken from there. So a set gets a place for each member that
 * it will have, and rows and code need not be made again each time that a new one appears. Nothing that TLC finds or prints depends on it.
 */
final class Ahead {
  private final Engine engine; private final QuietTool quiet; private Action[] actions; private final Random random = new Random(1);
  Ahead(Engine e) { engine = e; quiet = e.comp.quiet; }
  /** Steps that TLC's evaluator may take for the next states of one action, and for all together. */
  private static final int EACH = 300000, ALL = 3000000;
  /** So many next states of one action are enough. */
  private static final int SOME = 100;
  private static final class Enough extends RuntimeException { Enough() { super("enough", null, false, false); } }

  /** The next states by one action, as far as they are inside of the constraints and TLC lists their values. */
  List<TLCState> next(int action, TLCState s) { if (actions == null) actions = copies(); List<TLCState> l = new ArrayList<>(); if (actions[action] != null && listed(s)) next(actions[action], s, l); return l; }
  /** Hands on up to `n` states that lie behind `s`. */
  void walk(TLCState s, int n, java.util.function.Consumer<TLCState> to) { int o = Run.doing(Run.AHEAD); try { walk1(s, n, to); } finally { Run.doing(o); } }
  private void walk1(TLCState s, int n, java.util.function.Consumer<TLCState> to) {
    if (actions == null) actions = copies();
    s = s.copy(); if (!listed(s)) return;
    TLCState at = s; int all = ALL;
    for (int seen = 0, far = 0; seen < n && all > 0; ) {
      List<TLCState> l = new ArrayList<>(); List<Action> order = new ArrayList<>(Arrays.asList(actions)); Collections.shuffle(order, random);
      for (Action a : order) if (a != null && l.isEmpty() && all > 0) { TLCState from = at; all -= next(a, from, l); }
      for (TLCState t : l) { to.accept(t); seen++; }
      if (l.isEmpty() || ++far > 200) { if (at == s) return; at = s; far = 0; } else at = l.get(random.nextInt(l.size()));
    }
  }
  /**
   * For tests: compares the next states that the code of an action has made with those of TLC's evaluator, their number, their order, and each value with the way it is written. If TLC keeps one of them
   * without a list, the code has to ask.
   */
  void compare(int i, TLCState s, List<TLCState> l) {
    if (actions == null) actions = copies(); if (actions[i] == null) return; List<TLCState> r = new ArrayList<>(); String at = " in action " + actions[i].getLocation() + " from\n" + s;
    // Up to symmetry TLC can fail when it makes the fingerprint, because it compares values for it. It says so itself when it gets the state.
    boolean[] made = {false}; INextStateFunctor f = new INextStateFunctor() { @Override public Object addElement(TLCState x, Action y, TLCState t) { made[0] = true; t.fingerPrint(); made[0] = false; r.add(t.copy()); return this; } };
    try { quiet.allow(ALL); quiet.walk(actions[i], s, f); } catch (QuietTool.Stop e) { return; } catch (RuntimeException | StackOverflowError e) { if (made[0] && engine.keys != null && !engine.keys.asks()) return; throw new IllegalStateException("TLC fails" + at + "\n" + e); }
    if (r.size() != l.size()) throw new IllegalStateException(l.size() + " next states, and " + r.size() + " by TLC" + at);
    for (int k = 0; k < r.size(); k++) for (int j = 0; j < engine.shapes.length; j++) {
      Value v = Engine.value(l.get(k), j), w = Engine.value(r.get(k), j);
      if (!alike(v, w)) throw new IllegalStateException(v.getClass().getSimpleName() + " " + v + ", and " + w.getClass().getSimpleName() + " " + w + " by TLC" + at);
    }
  }
  /**
   * Whether two values are written in the same way. What TLC keeps without a list has to be the very same object: the code can copy it, but knows nothing of it. The only exception is a function that TLC has
   * kept as it was written: its fingerprint has filled in the list of its values, and from then on all that anybody can ask it is answered from there.
   */
  private static boolean alike(Value a, Value b) {
    if (a == b) return true; if (b instanceof FcnLambdaValue && ((FcnLambdaValue) b).fcnRcd != null) return alike(a, ((FcnLambdaValue) b).fcnRcd); if (Engine.listed(b)) return Engine.listed(a) && Questions.written(a, b) && a.toString().equals(b.toString()); if (a.getClass() != b.getClass()) return false;
    if (a instanceof TupleValue) return alike(((TupleValue) a).elems, ((TupleValue) b).elems); if (a instanceof RecordValue) return Arrays.equals(((RecordValue) a).names, ((RecordValue) b).names) && alike(((RecordValue) a).values, ((RecordValue) b).values);
    if (a instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; return (f.intv == null) == (g.intv == null) && (f.intv != null ? f.intv.equals(g.intv) : alike(f.domain, g.domain)) && alike(f.values, g.values); } return false;
  }
  private static boolean alike(Value[] a, Value[] b) { if (a.length != b.length) return false; for (int i = 0; i < a.length; i++) if (!alike(a[i], b[i])) return false; return true; }
  /** The next states by one action that are inside of the constraints. Answers how many steps that has taken. */
  private int next(Action a, TLCState s, List<TLCState> l) {
    int left = EACH; INextStateFunctor f = new INextStateFunctor() { @Override public Object addElement(TLCState x, Action y, TLCState t) { l.add(t.copy()); if (l.size() >= SOME) throw new Enough(); return this; } };
    try { quiet.allow(EACH); quiet.walk(a, s, f); left = quiet.left(); } catch (Enough e) { left = quiet.left(); } catch (RuntimeException | StackOverflowError e) { left = Math.max(0, quiet.left()); }
    for (Iterator<TLCState> i = l.iterator(); i.hasNext(); ) { TLCState t = i.next(); boolean in = false; try { quiet.allow(EACH); in = listed(t) && !same(s, t) && quiet.isInModel(t) && quiet.isInActions(s, t); } catch (RuntimeException | StackOverflowError e) { } left -= EACH - Math.max(0, quiet.left()); if (!in) i.remove(); }
    return EACH - left;
  }
  private boolean same(TLCState s, TLCState t) { for (int i = 0; i < engine.shapes.length; i++) if (Engine.value(s, i) != Engine.value(t, i) && !Engine.value(s, i).equals(Engine.value(t, i))) return false; return true; }
  /** Lists all values, as TLC does for the fingerprint. The values can be those of a state or constant that TLC has, so new ones are made for that. */
  private static boolean listed(TLCState t) {
    UniqueString[] n = new UniqueString[t.getVars().length];
    for (int i = 0; i < n.length; i++) {
      Value v = Engine.value(t, i); if (v == null) return false; if (Engine.listed(v)) continue;
      Value x; try { x = Questions.sorted(v); if (x == null) x = Questions.list(Compiler.fresh(v)); } catch (Code.Ask e) { return false; } if (x == null) return false; t.bind(t.getVars()[i].getName(), x);
    }
    return true;
  }

  // TLC keeps the values of arguments, so it has to have its own.
  private Action[] copies() {
    Action[] l = engine.actions, r = new Action[l.length];
    for (int i = 0; i < l.length; i++) try { r[i] = new Action(l[i].pred, copy(l[i].con), l[i].getOpDef()); } catch (Code.Ask e) { }
    return r;
  }
  private static Context copy(Context c) {
    List<Context> l = new ArrayList<>(); for (; !c.isEmpty(); c = c.next()) l.add(c); Context r = Context.Empty;
    for (int i = l.size() - 1; i >= 0; i--) { Object v = l.get(i).getValue(); if (l.get(i).getName() == null) throw new Code.Ask("a branch of a context"); r = r.cons(l.get(i).getName(), v instanceof LazyValue ? new LazyValue(((LazyValue) v).expr, copy(((LazyValue) v).con), tlc2.tool.coverage.CostModel.DO_NOT_RECORD) : v instanceof Value && !(v instanceof OpValue) && !Engine.listed((Value) v) ? Compiler.fresh((Value) v) : v); }
    return r;
  }
}
