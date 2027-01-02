package stla.spec;

import java.io.*;
import java.util.*;
import tla2sany.semantic.ExprNode;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.value.*;

/**
 * An error as TLC would report it. A state that comes out of a row has the same value as TLC's, but not the same objects: with `b = Dom`, TLC's state has the object of the constant Dom itself. That can be seen in an error only: in its text, and in the
 * positions that TLC writes into its objects when it evaluates once more for them. So when TLC's evaluator fails on such a state, all states on the way to it are made again by TLC's evaluator, from the initial one on, as they are for the trace that TLC
 * prints. A state that TLC would have written to its queue on the disk is written and read here, too. What has failed is evaluated once more on these states, and that error is the one that TLC reports.
 *
 * The first error has changed something, too: to write the text, TLC lists a function that it had kept as it was written, and if that is a constant, the next error about it has another text. So the state out of the row is also evaluated once more, itself and not one that is made again from the state before. If that
 * says the same as the state that TLC would have, the state makes no difference, and the first text is the right one ({@link #differs}).
 *
 * Without an error nothing of this happens. It is only done if nobody can notice that something is evaluated again, see {@link Pure}; and with several workers, where it depends on the time which states TLC would write to its disk, no state is.
 */
public final class Exact {
  /** The state whose next states failed, the next state itself if it was one, and the error. */
  public final TLCState state, next; public final Throwable error;
  /** For temporal properties: all next states that TLC keeps, by their fingerprints. */
  public final tlc2.util.SetOfStates all;
  private Exact(TLCState s, TLCState t, Throwable e, tlc2.util.SetOfStates l) { state = s; next = t; error = e; all = l; }

  /** The records of a worker's trace file: the place of the state before, its worker, and the fingerprint. */
  public interface Records { /** A negative place: only the place of the last record of this worker, -1 if it has none. */ long[] at(int worker, long place) throws IOException; }

  /** What has failed: the next states, a constraint or an implied action; an invariant; something in a temporal property. */
  public static final int STEP = 0, INVARIANT = 1, TEMPORAL = 2, /** Nothing has failed, but an ALIAS shows the last states. */ SHOWN = 3;
  private static final class Found extends RuntimeException { Found() { super("found", null, false, false); } }
  /** Null if the error has to stay as it is. `dump`: TLC writes each new state to a file, right after its fingerprint. That lists all sets and functions in it, and sorts them, so the states that are made again are written, too. */
  static Exact of(Tool tool, tlc2.tool.liveness.ILiveCheck live, Records file, NavigableMap<Long, Long> disk, boolean dump, TLCState state, TLCState next, Throwable e, int what, int places) {
    boolean invariants = what == INVARIANT || what == SHOWN; if (tool.getTemporals().length + tool.getImpliedTemporals().length == 0 || !temporal(tool)) live = null;
    if (what != SHOWN && !(e instanceof RuntimeException) || e instanceof INextStateFunctor.InvariantViolatedException || !pure(tool) || what == TEMPORAL && !temporal(tool)) return null; int hush = Hush.mute();
    try {
      List<long[]> way = new ArrayList<>(); long at = state.uid; int by = state.workerId; boolean view = tool.getViewSpec() != null; Set<Long> news = Set.of(); Thread h = Thread.currentThread(); if (view && h instanceof tlc2.util.IdThread) { int me = ((tlc2.util.IdThread) h).myGetId(); news = news(file, state, me, file.at(me, -1)[0]); }
      while (true) { long[] r = file.at(by, at); way.add(new long[] {r[2], at, by}); if (r[0] == 1) break; at = r[0]; by = (int) r[1]; }
      TLCState s = null; for (int i = way.size() - 1; i >= 0; i--) {
        long[] w = way.get(i); TLCState t; if (view) t = s == null ? begin(tool, w[0], live) : next(tool, s, w[0], news(file, s, (int) w[2], w[1]), live); else if (s == null) t = first(tool, w[0]); else { TLCStateInfo x = tool.getState(w[0], s); t = x == null ? null : x.state; } if (t == null) return null; // TLC looks for it in the same way for its trace, and then says itself that it isn't there: a constant that it has listed meanwhile can have other members, or equal ones that are written in another way.
        if (dump) t.toString(); t.uid = w[1]; t.workerId = (short) w[2]; if (disk != null) { Map.Entry<Long, Long> p = disk.floorEntry(w[1]); if (p != null && p.getValue() >= w[1]) t = read(t); } s = t;
      }
      // Up to symmetry or with a view, the trace that TLC prints can lead to another state with this fingerprint. Then TLC's own state is not known here.
      if (Keys.symmetric(tool) || tool.getViewSpec() != null) { TLCState x = copy(s), y = copy(state); if (x == null || y == null || !read(x).equals(read(y))) return null; }
      Run.count("an error on the states that TLC has"); if (what == TEMPORAL) return all(tool, s, places, news);
      if (what == SHOWN) return next == null ? new Exact(s, null, null, null) : again(tool, s, next.fingerPrint(tool), true, false, news);
      boolean show = dump && next != null && next.uid != TLCState.INIT_UID; long print = show || invariants && inside(tool, state, next) ? next.fingerPrint() : 0; Throwable here = next == null ? again(tool, state, print, false, false, news).error : once(tool, state, next, invariants, news); Exact there = again(tool, s, print, invariants, show, news);
      if (here != null && there.error == null) return none("TLC does not fail");
      return new Exact(s, there.next != null ? there.next : next, differs(here, there.error) ? there.error : e, null);
    } catch (IOException x) { return none("" + x); } catch (RuntimeException | StackOverflowError | OutOfMemoryError x) { if (x instanceof IllegalStateException && Run.STRICT) throw (IllegalStateException) x; return null; } finally { Hush.back(hush); }
  }
  /** Whether the state that TLC has gives another error than the one out of the row: both evaluated for the second time. */
  public static boolean differs(Throwable here, Throwable there) { return here != null && there != null && (here.getClass() != there.getClass() || !Objects.equals(here.getMessage(), there.getMessage())); }
  private static Exact none(String why) { if (Run.STRICT) throw new IllegalStateException("an error can't be made again: " + why); return null; }

  /** What a next state fails with that is there already; null if it does not. */
  private static Throwable once(Tool tool, TLCState s, TLCState t, boolean invariants, Set<Long> news) {
    tlc2.util.IdThread.setCurrentState(s);
    try { boolean in = tool.isInModel(t) && tool.isInActions(s, t); boolean fresh = in && news.contains(t.fingerPrint(tool)); if ((invariants || !in || fresh) && !holds(tool, t)) return null; for (Action i : tool.getImpliedActions()) if (!tool.isValid(i, s, t)) return null; return null; } catch (RuntimeException e) { return e; }
  }
  /** Whether a next state is inside of the constraints. Something in there can fail: then it isn't. */
  private static boolean inside(Tool tool, TLCState s, TLCState t) { tlc2.util.IdThread.setCurrentState(s); try { return tool.isInModel(t) && tool.isInActions(s, t); } catch (RuntimeException e) { return false; } }
  /**
   * The fingerprints of the next states of `s` that were new. With a VIEW, TLC's fingerprint only lists what is in the view, and then the constraints, the invariants of a new state or the implied actions can be the first ones to list a set in it. Each new state has a record, and those of one state stand behind each other in the file of the worker that
   * has done it, all of them equally long, because they name the same state. `place`: where one of them stands, or could.
   */
  private static Set<Long> news(Records file, TLCState s, int worker, long place) throws IOException {
    Set<Long> l = new HashSet<>(); long size = (s.uid <= 0x7fffffff ? 4 : 8) + (s.workerId <= 0x7f ? 1 : 2) + 8, last = file.at(worker, -1)[0];
    for (long p = place; p >= 0; p -= size) { long[] r = file.at(worker, p); if (r[0] != s.uid || r[1] != s.workerId) break; l.add(r[2]); } for (long p = place + size; p <= last; p += size) { long[] r = file.at(worker, p); if (r[0] != s.uid || r[1] != s.workerId) break; l.add(r[2]); } return l;
  }
  /**
   * With a VIEW: the next state of `s` with this fingerprint, after TLC has looked at all next states of `s`. It can have a set in common with the others, and whoever lists that in one of them does it for all. TLC's own way for a trace only asks for the fingerprint.
   */
  private static TLCState next(Tool tool, TLCState s, long print, Set<Long> news, tlc2.tool.liveness.ILiveCheck live) {
    tlc2.util.SetOfStates all = live == null ? null : new tlc2.util.SetOfStates(16); TLCState[] r = {null}; Set<Long> left = new HashSet<>(news); tlc2.util.IdThread.setCurrentState(s);
    tool.getNextStates(new INextStateFunctor() { @Override public Object addElement(TLCState x, Action a, TLCState t) {
      if (!tool.isGoodState(t)) return this; boolean in = tool.isInModel(t.setPredecessor(x).setAction(a)) && tool.isInActions(x, t); long f = in ? t.fingerPrint(tool) : 0; if (in && f == print && r[0] == null) r[0] = t; if (in && all != null) all.put(f, t, tool);
      if (!in || left.remove(f)) holds(tool, t); for (Action i : tool.getImpliedActions()) if (!tool.isValid(i, x, t)) break; return this;
    } }, s); if (all != null) { all.put(s.fingerPrint(tool), s, tool); Live.asks(live, tool.noDebug(), s, all); } return r[0]; // TLC asks the temporal formulas once all next states are there, also about the step from the state to itself
  }
  /** The same for an initial state. There TLC looks at all invariants with `-continue`, also behind one that doesn't hold. */
  private static TLCState begin(Tool tool, long print, tlc2.tool.liveness.ILiveCheck live) {
    TLCState[] r = {null}; tlc2.util.SetOfLong seen = new tlc2.util.SetOfLong(1024);
    tool.getInitStates(t -> { if (t == null) return null; boolean in = tool.isInModel(t); long f = in ? t.fingerPrint() : 0; if (in && f == print && r[0] == null) r[0] = t; if (in && seen.put(f)) return null; for (Action i : tool.getInvariants()) if (!tool.isValid(i, t) && !tlc2.TLCGlobals.continuation) return null; for (Action i : tool.getImpliedInits()) if (!tool.isValid(i, t)) break; if (in && live != null) Live.asks(live, tool.noDebug(), t, null); return null; }); return r[0];
  }
  /**
   * The invariants, one after the other, up to the first one that doesn't hold; with `-continue` TLC goes on behind it. TLC takes no fingerprint of a state outside of the constraints, but looks at its invariants each time, and these can list a set in it: the next states behind it can have the same object, and `q' \in s'` goes through
   * the list then, and else through what was written. So whoever makes the next states of a state again for an error has to do that, too, or something else comes first and fails.
   */
  private static boolean holds(Tool tool, TLCState t) { for (Action i : tool.getInvariants()) if (!tool.isValid(i, t)) return tlc2.TLCGlobals.continuation; return true; }
  /**
   * How many expressions TLC works out for the first `next` next states of a state, all of them if that is 0; with the invariants for `unseen` new ones. For {@link Turns}: code doesn't count that. At most about `most`; -1 if somebody could notice that it is done once more. It ends before an error can come up again: that could
   * change its text.
   */
  static long work(Tool tool, TLCState s, long next, long unseen, long most) {
    Thread h = Thread.currentThread(); if (!(h instanceof tlc2.util.IdThread) || !pure(tool)) return -1; tlc2.util.IdThread me = (tlc2.util.IdThread) h; long had = me.work; long[] n = {0, 0, 0}; Set<Long> seen = new HashSet<>(); int hush = Hush.mute(); TLCState now = tlc2.util.IdThread.getCurrentState();
    Few.end(tool); tool.tells(true); me.work = 0;
    try {
      tlc2.util.IdThread.setCurrentState(s);
      tool.getNextStates(new INextStateFunctor() { @Override public Object addElement(TLCState x, Action a, TLCState t) {
        n[0]++; if (tool.isGoodState(t)) {
          if (!(tool.isInModel(t.setPredecessor(x).setAction(a)) && tool.isInActions(x, t))) holds(tool, t); else { long from = me.work; if (seen.add(t.fingerPrint(tool))) { n[1]++; holds(tool, t); n[2] += me.work - from; } }
          for (Action i : tool.getImpliedActions()) if (!tool.isValid(i, x, t)) break;
        }
        if (n[0] == next || me.work > most) throw new Found(); return this;
      } }, s);
    } catch (RuntimeException | StackOverflowError e) { } finally { tool.tells(false); tlc2.util.IdThread.setCurrentState(now); Hush.back(hush); }
    long all = me.work; me.work = had; return n[1] == 0 ? all : all - n[2] + n[2] * Math.min(unseen, n[1]) / n[1];
  }

  /** What TLC does with the next states of a state, until it fails. Without an error if it does not. `print`: the fingerprint of the one for which the invariants are asked for, or of the one that was new and has been written to a file before it failed (`show`). */
  private static Exact again(Tool tool, TLCState s, long print, boolean invariants, boolean show, Set<Long> news) {
    TLCState[] at = {null}; Set<Long> left = new HashSet<>(news); tlc2.util.IdThread.setCurrentState(s);
    try {
      tool.getNextStates(new INextStateFunctor() { @Override public Object addElement(TLCState x, Action a, TLCState t) {
        at[0] = t; if (!tool.isGoodState(t)) throw new Found(); boolean in = tool.isInModel(t.setPredecessor(x).setAction(a)) && tool.isInActions(x, t); long f = in ? t.fingerPrint(tool) : 0; if (show && in && f == print) t.toString();
        if ((!in || left.remove(f) || invariants && f == print) && !holds(tool, t)) throw new Found();
        for (Action i : tool.getImpliedActions()) if (!tool.isValid(i, x, t)) { if (tlc2.TLCGlobals.continuation) break; throw new Found(); } at[0] = null; return this;
      } }, s);
    } catch (Found e) { return new Exact(s, at[0], null, null); } catch (RuntimeException e) { return new Exact(s, at[0], e, null); }
    return new Exact(s, null, null, null);
  }

  /** The next states that are inside of the constraints, as `Worker` puts them together for temporal properties: `places` says for how many the worker makes room at first. In which order they come depends on that, and with it which one fails first. */
  private static Exact all(Tool tool, TLCState s, int places, Set<Long> news) {
    Set<Long> left = new HashSet<>(news);
    tlc2.util.SetOfStates l = new tlc2.util.SetOfStates(16 * places); tlc2.util.IdThread.setCurrentState(s);
    tool.getNextStates(new INextStateFunctor() { @Override public Object addElement(TLCState x, Action a, TLCState t) { boolean in = tool.isInModel(t.setPredecessor(x).setAction(a)) && tool.isInActions(x, t); long f = in ? t.fingerPrint(tool) : 0; if (in) l.put(f, t, tool); if (!in || left.remove(f)) holds(tool, t); for (Action i : tool.getImpliedActions()) if (!tool.isValid(i, x, t)) break; return this; } }, s); return new Exact(s, null, null, l);
  }
  /** The initial state with a fingerprint. */
  private static TLCState first(Tool tool, long print) {
    TLCState[] r = {null}; try { tool.getInitStates(t -> { if (t != null && t.fingerPrint() == print) { r[0] = t; throw new Found(); } return null; }); } catch (Found e) { } return r[0];
  }
  /** The same state with objects of its own: to write one lists its functions and sets, and with a view TLC may not have done that. Null if that is not possible. */
  private static TLCState copy(TLCState s) { TLCState r = TLCState.Empty.createEmpty(); for (tla2sany.semantic.OpDeclNode v : s.getVars()) { tlc2.value.impl.Value x = tlc2.value.impl.Filled.copy((tlc2.value.impl.Value) s.lookup(v.getName())); if (x == null) return null; r.bind(v.getName(), x); } r.workerId = s.workerId; r.uid = s.uid; return r; }
  /** Whether something in a state isn't listed and sorted yet, so that somebody who asks it can change how it is printed. */
  static boolean loose(TLCState s) { for (tla2sany.semantic.OpDeclNode v : s.getVars()) if (!Compiler.plain((tlc2.value.impl.Value) s.lookup(v.getName()))) return true; return false; }
  /** A copy of such a state; the state itself if everything is sorted, or if there is something in it that can't be copied. */
  static TLCState apart(TLCState s) { TLCState c = loose(s) ? copy(s) : null; return c == null ? s : c; }
  /** What comes back when TLC writes a state to its disk and reads it again: all sets and functions in it have lists then. */
  private static TLCState read(TLCState s) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream(); ValueOutputStream o = new ValueOutputStream(b, false); s.write(o); o.close();
    ValueInputStream i = new ValueInputStream(new ByteArrayInputStream(b.toByteArray())); TLCState t = TLCState.Empty.createEmpty(); t.read(i); i.close(); return t;
  }
  /** Whether an error is always made again. If not, a state must not have anything in another way than TLC has it: `Compiler.lists`. */
  static boolean always(Tool tool) { return Run.EXACT && !tlc2.TLCGlobals.continuation && pure(tool) && temporal(tool); }
  /**
   * After an error TLC makes the whole trace once more, for a POSTCONDITION that asks for it (`CounterExample`), and each other worker that comes to an error does that, too. It makes all initial states again for that, and all next states of each state on the way. Without a POSTCONDITION and an ALIAS nobody gets this trace. The one that TLC brings along itself only looks at the first of them (`console`), see `ours`. So it isn't made if nobody can notice how often a predicate is
   * evaluated: `-coverage` counts that, and the debugger stops there. With `-continue` an error in there would be reported. TLC's table of names gets the names of that trace all the same, in the same order: a checkpoint that is written behind the error has this table. `-Dstla.trace.again=true`: it's always made, for tests.
   */
  public static boolean unnoticed(Tool tool, boolean console) {
    if (AGAIN || tlc2.TLCGlobals.continuation || tlc2.TLCGlobals.Coverage.isEnabled() || tool.getMode() != Tool.Mode.MC || tool.hasAlias() || tlc2.value.impl.Foreign.any) return false;
    if (tool.getModelConfig().getPostConditions().size() > 0) return false; // also because TLC refuses one that is a constant, and only when it has made the trace
    Action[] l = tool.getPostConditionSpecs(); if (l.length > 0 && (console || !ours(tool, l)) || !pure(tool)) return false; for (String n : new String[] {"state", "action", "console"}) util.UniqueString.of(n); tool.getCounterExampleDef(); return true;
  }
  /** Whether there is nothing but the POSTCONDITION that comes along with each specification without `-noTE`: it writes the trace into a file, and only that of the error that is printed (`CounterExample["console"]`). For all others it's TRUE. So nobody needs their traces. A module of the user's can have the same name. */
  private static boolean ours(Tool tool, Action[] l) {
    tla2sany.modanalyzer.SpecObj o = tool.getSpecProcessor().getSpecObj(); tla2sany.modanalyzer.ParseUnit u = o == null ? null : o.parseUnitContext.get(OURS); if (u == null || !u.isLibraryModule()) return false;
    for (Action a : l) if (a.pred == null || !OURS.equals(a.pred.getLocation().source())) return false; return true;
  }
  private static final String OURS = "_TLCTrace"; private static final boolean AGAIN = Boolean.getBoolean("stla.trace.again");
  private static boolean pure(Tool tool) {
    Pure p = new Pure(tool); p.again = p.level = true; for (int i = 0; i < tool.getInitStateSpec().size(); i++) if (!pure(p, tool.getInitStateSpec().elementAt(i))) return false;
    for (Action[] l : new Action[][] {tool.getActions(), tool.getInvariants(), tool.getImpliedActions()}) for (Action a : l) if (!pure(p, a)) return false;
    for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode x : l) if (!p.of(x)) return false; return tool.getViewSpec() == null || p.of(tool.getViewSpec());
  }
  /** The same for all temporal formulas: an error in one of them is evaluated with all others. */
  private static boolean temporal(Tool tool) { Pure p = new Pure(tool); p.again = true; for (Action[] l : new Action[][] {tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) if (!pure(p, a)) return false; return true; }
  private static boolean pure(Pure p, Action a) { return p.of(a.pred) && p.all(a.con); }
}
