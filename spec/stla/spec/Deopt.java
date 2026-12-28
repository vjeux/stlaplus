package stla.spec;

import java.io.*;
import java.util.*;
import tla2sany.semantic.SemanticNode;
import tlc2.tool.Action;
import tlc2.value.impl.*;

/**
 * `-Dstla.compile.deopt=true` says on the error output where TLC's evaluator has to do something that the code can't, when it happens for the first time, and at the end how often each of them happened. `-Dstla.compile.deopt=FILE` writes the same into a
 * file. Without the option nothing of this is done. The results are the same in any case: what the code does not do is done by TLC's evaluator, only slower.
 *
 * At the end there is one line for each kind of place, with tabs between: what TLC did (`no code`, `initial states`, `store`, `state`, `action`, `check`, `expression`), how often, the action or variable, where it stands, and why.
 */
final class Deopt {
  private static final String TO = System.getProperty("stla.compile.deopt"); static final boolean ON = TO != null && !TO.equalsIgnoreCase("false");
  /** The expression that the compiler works out at the moment. */
  static SemanticNode now;
  /** States that code has done completely; those in which TLC has done a part; and all others that came to the compiler. The ones of the store that are done by code are counted in `Run`. */
  static long code, partly, tlc;
  private static final Map<String, long[]> all = new LinkedHashMap<>(); private static final List<Engine> engines = new ArrayList<>(); private static PrintWriter out;
  private static final int SHOWN = 400;
  static { if (ON) Runtime.getRuntime().addShutdownHook(new Thread(Deopt::end)); }

  private static PrintWriter out() { if (out == null) try { out = TO.equalsIgnoreCase("true") ? new PrintWriter(System.err, true) : new PrintWriter(new FileWriter(TO), true); } catch (IOException e) { out = new PrintWriter(System.err, true); } return out; }
  private static String line(Object s) { String t = String.valueOf(s).replaceAll("\\s+", " ").trim(); return t.length() > SHOWN ? t.substring(0, SHOWN) + "..." : t; }
  static synchronized void add(String kind, String what, String where, String why) {
    String k = kind + "\t" + line(what) + "\t" + line(where) + "\t" + line(why); long[] n = all.get(k); if (n != null) { n[0]++; return; } all.put(k, new long[] {1});
    out().println("deopt: " + kind + (what.isEmpty() ? "" : " " + line(what)) + (where.isEmpty() ? "" : ", " + line(where)) + ": " + line(why));
  }
  /** The same for something that is true for the whole run, however often it is asked. */
  static synchronized void once(String kind, String what, String where, String why) { if (!all.containsKey(kind + "\t" + line(what) + "\t" + line(where) + "\t" + line(why))) add(kind, what, where, why); }
  static synchronized void engine(Engine e) { if (ON) engines.add(e); }
  /** What the evaluator of an engine worked out once for the same input, in the middle of code. If nobody needs the engine any more, that is written down now. */
  private static final Map<String, long[]> worked = new LinkedHashMap<>();
  private static void worked(Engine e) { try { for (String s : e.comp.q.report()) { String[] x = s.split("\t"); worked.computeIfAbsent(line(x[3]) + "\t" + line(x[2]), k -> new long[1])[0] += Long.parseLong(x[1]); } } catch (RuntimeException x) { } }
  static synchronized void gone(Engine e) { if (ON && engines.remove(e)) worked(e); }

  // A reason of the code has the place and, if an answer was missing, the number of the question behind it.
  private static final char AT = 1, ASKED = 2;
  static String reason(String why) { return why + AT + (now == null ? "" : now.getLocation()); }
  static String todo(String why, long question) { return why + ASKED + question; }
  private static String[] split(Engine e, String r) {
    int i = r.indexOf(AT); String at = i < 0 ? "" : r.substring(i + 1), why = i < 0 ? r : r.substring(0, i); int j = why.indexOf(ASKED);
    if (j >= 0) { String t = e.comp.q.reason(Long.parseLong(why.substring(j + 1))); why = t == null ? why.substring(0, j) : t; } return new String[] {at, why};
  }
  static String name(Action a) { return a.isNamed() ? a.getName().toString() : a.pred.getLocation().toString(); }
  /** TLC does one action of a state. `r`: the number of the reason in the code `c`. */
  static void action(Engine e, int i, Code c, long r) { action(e, i, r >= 0 && r < c.reasons.size() ? c.reasons.get((int) r) : "no room for its next states"); }
  static void action(Engine e, int i, String r) { String[] s = split(e, r); add("action", name(e.actions[i]), s[0], s[1]); }
  static void check(Engine e, String what, Code c, long r) { String[] s = split(e, r >= 0 && r < c.reasons.size() ? c.reasons.get((int) r) : "?"); add("check", what, s[0], s[1]); }
  /** Code that asks whatever comes. */
  static void none(Engine e, String what, Code c) { for (String r : new LinkedHashSet<>(c.reasons)) { String[] s = split(e, r); once("no code", what, s[0], s[1]); } }
  /** The part of a value that TLC has not listed. */
  static String held(Value v) {
    Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : new Value[0];
    for (Value x : l) if (!Compiler.plain(x)) return held(x); return l.length > 0 ? "a value that is not sorted" : v.getClass().getSimpleName();
  }

  private static synchronized void end() {
    PrintWriter w = out(); List<String> l = new ArrayList<>(); for (Map.Entry<String, long[]> e : all.entrySet()) { String[] s = e.getKey().split("\t", 2); l.add(s[0] + "\t" + e.getValue()[0] + "\t" + s[1]); }
    for (Engine e : engines) worked(e);
    for (Map.Entry<String, long[]> e : worked.entrySet()) l.add("expression\t" + e.getValue()[0] + "\t\t" + e.getKey());
    l.sort((a, b) -> Long.compare(Long.parseLong(b.split("\t")[1]), Long.parseLong(a.split("\t")[1])));
    w.println("deopts: " + (Run.byCode + code) + " states by code, " + partly + " partly with TLC's evaluator, " + tlc + " by TLC's evaluator, " + Run.begun + " initial states by code"); for (String s : l) w.println(s); w.flush();
  }
}
