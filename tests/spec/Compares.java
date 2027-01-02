import java.nio.file.*;
import java.util.*;
import tla2sany.semantic.*;
import tla2sany.semantic.Errors;
import tlc2.tool.FingerprintException;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Values that are compared, sorted and looked for in sets and functions (`tlc2.value.impl.Among`) beside TLC's own classes. The same program runs twice, with the classes of the port in front of the jar and with the jar alone, and writes down each answer, each error with the places in the specification that TLC adds to it, and how
 * every value stands afterwards: in which order its parts are, and what counts as sorted. Some values have parts that nobody has sorted yet, some say that they are sorted and are not, or have something twice, some can't be compared with each other, and the same object stands in several places, also as what is looked for. One value of
 * each case is asked most of the questions. All that is done three times: without values that TLC can't compare though it can compare each of them with a third one, then with functions of the same size over numbers and over model values, and with model values that have a type (`Filled.apart`). The jar has to be the last part of the class path: `java -cp CLASSES:tla2tools.jar tests/spec/Compares.java COUNT [SEED]`.
 */
public class Compares {
  static StringBuilder out; static Random r; static int n(int k) { return r.nextInt(k); } static boolean apart, typed, args; static long sure, not, all; static ExprNode[] places; static java.lang.reflect.Method has; static ModelValue[] names;
  static <T extends Value> T at(T v) { if (n(5) == 0) v.setSource(places[n(places.length)]); return v; }
  static Value number() { return IntValue.gen(n(3) == 0 ? n(60) - 5 : n(12)); }
  static Value string() { return at(new StringValue("q" + (char) ('a' + n(26)))); }
  static Value simple() { int k = n(8); return k < 4 ? number() : k < 6 ? string() : k == 6 ? args ? number() : names[n(typed ? names.length : 3)] : n(2) == 0 ? BoolValue.ValTrue : BoolValue.ValFalse; }
  static void sort(Value v) { try { v.normalize(); } catch (RuntimeException e) { } }
  /** The same again, as another object. */
  static Value twin(Value v) {
    Value w = v;
    if (v instanceof IntValue) w = new IntValueOf(((IntValue) v).val).v; else if (v instanceof StringValue) w = new StringValue(((StringValue) v).val); else if (v instanceof TupleValue) w = new TupleValue(twins(((TupleValue) v).elems)); else if (v instanceof RecordValue) { RecordValue q = (RecordValue) v; w = new RecordValue(n(3) == 0 ? q.names : q.names.clone(), twins(q.values), q.isNormalized()); if (!q.isNormalized()) w = new RecordValue(q.names.clone(), twins(q.values), false); }
    else if (v instanceof SetEnumValue) w = new SetEnumValue(twins(((SetEnumValue) v).elems.toArray()), v.isNormalized()); else if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; w = f.intv != null ? new FcnRcdValue(f.intv, twins(f.values)) : new FcnRcdValue(f.isNormalized() && n(3) == 0 ? f.domain : twins(f.domain), twins(f.values), f.isNormalized()); }
    return w;
  }
  /** Small numbers are always the same object in TLC, larger ones are not. */
  static final class IntValueOf { final Value v; IntValueOf(int i) { v = IntValue.gen(i); } }
  static Value[] twins(Value[] l) { Value[] m = l.clone(); for (int i = 0; i < m.length; i++) if (n(3) > 0) m[i] = twin(m[i]); return m; }
  /** Values of one kind, so that most of them can be compared; in some lists there is another one. */
  static Value[] list(int n, int d, boolean each) {
    int k = n(9); List<Value> l = new ArrayList<>(); UniqueString[] f = fields(); int width = 1 + n(3), base = n(20) - 4; boolean names3 = n(3) == 0;
    for (int i = 0; i < n; i++) {
      Value v; int j = each ? i : n(n + 2);
      if (k < 2 || d <= 0) v = IntValue.gen(base + j); else if (k == 2) v = new StringValue("q" + (char) ('a' + j % 26) + (j < 26 ? "" : "x")); else if (k == 3) v = args ? IntValue.gen(3 * j) : names[(j + Math.max(0, base)) % (typed ? names.length : 3)];
      else if (k < 6) { Value[] w = new Value[f.length]; for (int c = 0; c < w.length; c++) w[c] = c == 0 ? typed && names3 ? names[j % names.length] : IntValue.gen(j / 3) : c == 1 ? IntValue.gen(j % 3) : part(d - 1); if (w.length == 1) w[0] = IntValue.gen(j); v = at(new RecordValue(n(2) == 0 ? f : f.clone(), w, false)); if (n(4) > 0) sort(v); }
      else if (k == 6) { Value[] w = new Value[width + 1]; for (int c = 0; c < w.length; c++) w[c] = c == 0 ? IntValue.gen(j / 4) : c == 1 ? IntValue.gen(j % 4) : part(d - 1); v = at(new TupleValue(w)); }
      else if (k == 7) { v = at(new SetEnumValue(new Value[] {IntValue.gen(j + 7), IntValue.gen(j), IntValue.gen(j + 3)}, false)); if (n(3) > 0) sort(v); }
      else { Value[] w = {part(0), IntValue.gen(j), part(0)}, g = {IntValue.gen(3), IntValue.gen(1), IntValue.gen(2)}; v = at(apart && n(5) == 0 ? new FcnRcdValue(new Value[] {names[0], IntValue.gen(1), IntValue.gen(2)}, w, false) : n(3) == 0 ? new FcnRcdValue(new IntervalValue(1, 3), w) : new FcnRcdValue(g, w, false)); if (n(3) > 0) sort(v); }
      l.add(v); had.add(v);
    }
    if (n > 0 && n(14) == 0) l.set(n(n), simple()); if (n > 1 && n(10) == 0) { Value v = l.get(n(n)); l.set(n(n), n(3) == 0 ? v : twin(v)); } Collections.shuffle(l, r); return l.toArray(new Value[0]);
  }
  static UniqueString[] fields() { List<String> l = new ArrayList<>(List.of("qe", "qa", "qd", "qb")); Collections.shuffle(l, r); UniqueString[] s = new UniqueString[1 + n(3)]; for (int i = 0; i < s.length; i++) s[i] = UniqueString.uniqueStringOf(l.get(i)); if (s.length > 1 && n(25) == 0) s[1] = s[0]; return s; }
  /** A list that says it is sorted: mostly it is, but it can have something twice. */
  static Value[] claimed(Value[] l) {
    if (n(5) > 0) { Value[] m = l.clone(); try { Arrays.sort(m, (a, b) -> a instanceof ModelValue && b instanceof ModelValue ? ((ModelValue) a).val.compareTo(((ModelValue) b).val) : a.compareTo(b)); l = m; } catch (RuntimeException e) { } } if (l.length > 1 && n(3) == 0) { int i = n(l.length - 1); l[i + 1] = n(4) == 0 ? l[i] : twin(l[i]); } return l;
  }
  static Value part(int d) { return !had.isEmpty() && n(4) == 0 ? had.get(n(had.size())) : d <= 0 || n(3) == 0 ? simple() : n(2) == 0 ? new SetEnumValue(list(n(4), d - 1, false), false) : new TupleValue(list(n(3), d - 1, false)); }
  static List<Value> had;
  static Value whole() {
    int k = n(10), n = n(6) == 0 ? 30 + n(12) : n(9); args = k >= 4 && k < 8 && !apart; Value[] l = list(n, 2, true); Value v; args = false; // see `Filled.apart`: after the first function over model values nothing is left out any more
    if (k < 4) { boolean c = n(7) == 0; v = new SetEnumValue(c ? claimed(l) : l, c); } else if (k < 8) { Value[] w = new Value[n]; for (int i = 0; i < n; i++) w[i] = n(3) == 0 ? part(1) : IntValue.gen(i); boolean c = n(7) == 0; v = new FcnRcdValue(c ? claimed(l) : l, w, c); } else if (k == 8) { Value[] w = new Value[n + 1]; for (int i = 0; i <= n; i++) w[i] = i < n ? l[i] : simple(); v = new FcnRcdValue(new IntervalValue(1, n + 1), w); } else v = new TupleValue(l);
    v = at(v); if (n(4) > 0) try { v.normalize(); } catch (RuntimeException e) { } if (n(3) == 0) try { v.deepNormalize(); } catch (RuntimeException e) { } return v;
  }
  /** A value as it stands, with its marks; an object that was there before only has its number. */
  static void say(Value v, StringBuilder s, Map<Value, Integer> seen) {
    if (!(v instanceof TupleValue || v instanceof RecordValue || v instanceof SetEnumValue || v instanceof FcnRcdValue)) { s.append(v); return; } Integer k = seen.get(v); if (k != null) { s.append('#').append(k); return; } seen.put(v, seen.size()); s.append(v.isNormalized() ? "!" : "?");
    if (v instanceof TupleValue) { s.append("<<"); for (Value x : ((TupleValue) v).elems) { say(x, s, seen); s.append(", "); } s.append(">>"); } else if (v instanceof SetEnumValue) { s.append("{"); for (Value x : ((SetEnumValue) v).elems.toArray()) { say(x, s, seen); s.append(", "); } s.append("}"); }
    else if (v instanceof RecordValue) { RecordValue q = (RecordValue) v; s.append("["); for (int i = 0; i < q.names.length; i++) { s.append(q.names[i]).append(" |-> "); say(q.values[i], s, seen); s.append(", "); } s.append("]"); }
    else { FcnRcdValue f = (FcnRcdValue) v; s.append("("); if (f.intv != null) s.append(f.intv).append(": "); for (int i = 0; i < f.values.length; i++) { if (f.domain != null) { say(f.domain[i], s, seen); s.append(" :> "); } say(f.values[i], s, seen); s.append(" @@ "); } s.append(")"); }
  }
  static String say(List<Value> l) { StringBuilder s = new StringBuilder(); Map<Value, Integer> seen = new IdentityHashMap<>(); for (Value v : l) { say(v, s, seen); s.append("; "); } return s.toString(); }
  interface What { Object get() throws Exception; }
  static void see(String name, List<Value> all, What w) {
    out.append('\n').append(name).append(' '); try { Object v = w.get(); if (v instanceof Value) { all.add((Value) v); out.append("a value"); } else out.append(v == null ? "nothing" : v); } catch (FingerprintException e) { out.append("FAILS ").append(e.getRootCause()).append(" AT ").append(e.getTrace().replace('\n', '|')); } catch (java.lang.reflect.InvocationTargetException e) { fails(e.getCause()); } catch (Exception | AssertionError e) { fails(e); }
    out.append(' ').append(Integer.toHexString(say(all).hashCode()));
  }
  private static void fails(Throwable e) { if (e instanceof FingerprintException) out.append("FAILS ").append(((FingerprintException) e).getRootCause()).append(" AT ").append(((FingerprintException) e).getTrace().replace('\n', '|')); else out.append("FAILS ").append(e); }
  /** What somebody could look for: mostly the very object that is in there. */
  static Value from(Value c) {
    Value[] l = c instanceof SetEnumValue ? ((SetEnumValue) c).elems.toArray() : c instanceof FcnRcdValue && ((FcnRcdValue) c).domain != null ? ((FcnRcdValue) c).domain : c instanceof TupleValue ? ((TupleValue) c).elems : null; int k = n(10); if (l == null || l.length == 0 || k == 9) return simple(); Value v = l[n(l.length)]; return k < 6 ? v : k < 8 || had.isEmpty() ? twin(v) : had.get(n(had.size()));
  }
  static String of(long seed) {
    r = new Random(seed); out = new StringBuilder(); had = new ArrayList<>(); List<Value> all = new ArrayList<>(); for (int i = 0; i < 4; i++) all.add(whole()); int first = all.size(), most = n(first); out.append(say(all));
    for (int i = 0; i < 24; i++) {
      Value c = all.get(n(2) == 0 ? most : n(3) > 0 ? n(first) : n(all.size())), b = all.get(n(first)), x = from(c), y = simple(); int k = n(14);
      if (k < 3 && c instanceof SetEnumValue) see("member", all, () -> c.member(x)); else if (k < 3 && c instanceof FcnRcdValue) see("apply", all, () -> ((FcnRcdValue) c).select(x)); else if (k == 3 && c instanceof FcnRcdValue) see("in domain", all, () -> has != null ? has.invoke(c, x) : ((FcnRcdValue) c).getDomain().member(x)); else if (k == 4 && c instanceof FcnRcdValue) see("domain", all, () -> ((FcnRcdValue) c).getDomain());
      else if (k == 5 || k == 6) see("except", all, () -> c.select(new Value[] {x}) == null ? null : c.takeExcept(new ValueExcept(new Value[] {x}, y))); else if (k == 7) see("equal", all, () -> c.equals(b)); else if (k == 8) see("order", all, () -> { int o = c.compareTo(b); return o < 0 ? "less" : o > 0 ? "more" : "the same"; }); else if (k == 9) see("again", all, () -> twin(c)); else if (k == 10) see("sorted", all, () -> { c.normalize(); return "done"; });
      else if (k == 11 && c instanceof SetEnumValue) see("without", all, () -> ((SetEnumValue) c).diff(new SetEnumValue(new Value[] {x, y}, false))); else if (k == 12 && c instanceof SetEnumValue) see("and", all, () -> ((SetEnumValue) c).cup(new SetEnumValue(new Value[] {x}, false))); else see("one of it", all, () -> x.equals(y) + " " + x.equals(had.get(0)));
    }
    if (has != null) for (Value v : all) known(v); return out.append('\n').append(say(all)).toString();
  }
  /** What has been found out about the list of a set or of the arguments of a function. */
  private static void known(Value v) { if (!(v instanceof SetEnumValue || v instanceof FcnRcdValue)) return; try { java.lang.reflect.Field f = v.getClass().getDeclaredField("sure"); f.setAccessible(true); int k = f.getByte(v); all++; if (k == 3) sure++; else if (k == 4) not++; } catch (ReflectiveOperationException e) { throw new Error(e); } }
  public static void main(String[] a) throws Exception {
    if (a[0].equals("write")) {
      // A model value with a type stands between two that have none, in the order of a set.
      try { has = FcnRcdValue.class.getMethod("has", Value.class); } catch (NoSuchMethodException e) { } places = new ExprNode[5]; for (int i = 0; i < places.length; i++) places[i] = new NumeralNode("" + i, new tla2sany.parser.SyntaxTreeNode(UniqueString.uniqueStringOf("M")), new Errors());
      int mode = Integer.parseInt(a[4]); apart = mode == 1; typed = mode == 2; names = new ModelValue[typed ? 6 : 3]; for (int i = 0; i < names.length; i++) names[i] = (ModelValue) ModelValue.make(typed && i % 2 == 1 ? (i == 3 ? "T_" : "S_") + i : "m" + i); ModelValue.setValues(); for (char c = 'a'; c <= 'z'; c++) { new StringValue("q" + c); new StringValue("q" + c + "x"); } int c = Integer.parseInt(a[1]); long seed = Long.parseLong(a[2]);
      try (java.io.PrintWriter p = new java.io.PrintWriter(a[3])) { for (int i = 0; i < c; i++) { p.println("CASE " + (seed + i)); p.println(of(seed + i)); } } if (has != null) System.out.println(all + " sets and functions, " + sure + " of them with a list that is known to be in order, " + not + " with one that is not"); return;
    }
    String seed = a.length > 1 ? a[1] : "1", cp = System.getProperty("java.class.path"); int cut = cp.lastIndexOf(java.io.File.pathSeparator); if (cut < 0) throw new Error("CLASSES and the jar"); Path me = Path.of(System.getProperty("compares", "tests/spec/Compares.java")); long worst = 0; for (int mode = 0; mode < 3; mode++) worst += both(a[0], seed, cp, cut, me, mode); if (worst > 0) System.exit(1);
  }
  private static long both(String count, String seed, String cp, int cut, Path me, int mode) throws Exception {
    Path[] f = new Path[2]; for (int i = 0; i < 2; i++) { f[i] = Files.createTempFile("compares", ".txt"); Process p = new ProcessBuilder(ProcessHandle.current().info().command().get(), "-Xss64m", "-cp", i == 0 ? cp.substring(cut + 1) : cp, me.toString(), "write", count, seed, f[i].toString(), "" + mode).inheritIO().start(); if (p.waitFor() != 0) throw new Error("it doesn't run"); }
    long lines = 0, bad = 0, fails = 0; Map<String, Integer> kinds = new TreeMap<>(); try (var x = Files.newBufferedReader(f[0]); var y = Files.newBufferedReader(f[1])) {
      String[] p = {x.readLine()}, q = {y.readLine()}; while (p[0] != null) {
        String at = p[0]; List<String> l = one(x, p), m = one(y, q); lines += l.size(); for (String t : l) { if (t.contains("FAILS")) fails++; int k = t.indexOf(' '); for (String w : List.of("member", "apply", "in domain", "domain", "except", "equal", "order", "without", "and")) if (t.startsWith(w + " ")) { kinds.merge(w, 1, Integer::sum); break; } }
        if (!l.equals(m) && bad++ < 5) { int k = 0; while (k < l.size() && k < m.size() && l.get(k).equals(m.get(k))) k++; String t = k < l.size() ? l.get(k) : "-", u = k < m.size() ? m.get(k) : "-"; System.out.println(at + "\n  TLC  " + cut(t, u) + "\n  here " + cut(u, t)); } } }
    for (Path p : f) Files.delete(p); System.out.println(count + " cases " + (mode == 0 ? "without such values" : mode == 1 ? "with such functions" : "with types") + ", " + lines + " lines, " + bad + " cases different, " + fails + " answers are an error " + kinds); return bad;
  }
  /** The lines of one case. `p` has the first line of it, and afterwards that of the next one. */
  private static List<String> one(java.io.BufferedReader r, String[] p) throws Exception { List<String> l = new ArrayList<>(); do l.add(p[0]); while ((p[0] = r.readLine()) != null && !p[0].startsWith("CASE ")); return l; }
  private static String cut(String p, String q) { int k = 0; while (k < p.length() && k < q.length() && p.charAt(k) == q.charAt(k)) k++; k = Math.max(0, k - 60); return (k > 0 ? "..." : "") + p.substring(k, Math.min(p.length(), k + 200)); }
}
