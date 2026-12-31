package tlc2.tool.impl;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.util.IdThread;
import tlc2.value.impl.*;
import util.*;

/**
 * OperatorsT JAR DIR SEED DEFINITIONS TRIES: writes a module of random definitions into DIR, reads it as TLC does, and works each of them out for random arguments, in three ways: with `Operators`, by reflection in the same classes, and with TLC's own classes from its JAR. All have to come to the same value, of the same class and with the same text, or to the same error, and to have asked for the same expressions in the same order. The first two also have to count as many expressions.
 *
 * With one more argument, three threads work out the same definitions with one tool, and each of them has to count for itself, or nobody.
 *
 * TLC lists an interval when it compares it with something else, and a wide one takes it minutes. So wide ones only stand outermost.
 *
 * The definitions are made of the operators of `Integers`, `Naturals` and `Sequences`, inside of each other, of f[e], r.field, = and #. The arguments are numbers up to the end of 32 bits, strings, booleans, model values, sequences, functions on an interval that TLC takes for sequences or not, records with several lists of fields, sorted or not, and sets. At the end it says how often each operator came to a value and to an error.
 */
public class OperatorsT {
  private final Random r; private final boolean naturals; private int more; private OperatorsT(long seed) { r = new Random(seed); naturals = seed % 4 == 3; }
  private boolean p(int k) { return r.nextInt(k) == 0; } private String of(String... l) { return l[r.nextInt(l.length)]; }
  private String number() { return of("0", "1", "2", "3", "7", "8", "15", "256", "1073741824", "2147483647", "32768", "65536", "10", "9"); }
  /** t: n a number, b a boolean, s a sequence, v anything. Now and then something of another kind. */
  private String e(char t, int d) {
    if (p(25)) t = "nbsv".charAt(r.nextInt(4)); String[] names = {"a", "b", "c", "d"};
    if (d <= 0 || p(6)) switch (t) { case 'n': return p(3) ? number() : of(names); case 'b': return p(4) ? of("TRUE", "FALSE") : of(names); case 's': return p(3) ? of("<<>>", "<<1>>", "<<1, 2, 3>>", "<<4, \"x\">>") : of(names); default: return p(4) ? number() : p(4) ? of("\"x\"", "\"y\"", "{1, 2}", "[x |-> 1, y |-> 2]", "[y |-> 3]", "K") : of(names); }
    switch (t) {
      case 'n': switch (r.nextInt(14)) {
        case 0: case 1: return bin(" + ", d); case 2: case 3: return bin(" - ", d); case 4: return bin(" * ", d); case 5: case 6: return bin(" \\div ", d); case 7: case 8: return bin(" % ", d); case 9: return naturals ? bin(" + ", d) : "(-" + e('n', d - 1) + ")";
        case 10: return "Len(" + e('s', d - 1) + ")"; case 11: return (p(2) ? "f" : e('s', d - 1)) + "[" + (p(5) ? of("Head(", "Tail(") + e('s', d - 1) + ")" : p(5) ? e('b', d - 1) : e('n', d - 1)) + "]"; case 12: return (p(3) ? e('v', d - 1) : "r") + of(".x", ".y", ".z"); default: return "Seen(" + r.nextInt(100) + ", " + e('n', d - 1) + ")"; }
      case 'b': return "(" + (p(5) ? e('v', d - 1) + of(" = ", " # ") + e('v', d - 1) : p(8) ? "(" + e('n', d - 1) + " % 65536)" + of(" = ", " # ") + e('n', d - 1) : e('n', d - 1) + of(" < ", " <= ", " > ", " >= ", " = ", " # ") + e('n', d - 1)) + ")";
      case 's': switch (r.nextInt(9)) { case 0: case 1: return "Append(" + e('s', d - 1) + ", " + e('v', d - 1) + ")"; case 2: return "(" + e('s', d - 1) + " \\o " + e('s', d - 1) + ")"; case 3: return "Tail(" + e('s', d - 1) + ")"; case 4: case 5: return "SubSeq(" + e('s', d - 1) + ", " + e('n', d - 1) + ", " + e('n', d - 1) + ")"; case 6: return "[i" + ++more + " \\in 1..3 |-> " + e('n', d - 1) + "]"; case 7: return "<<" + e('v', d - 1) + ", " + e('v', d - 1) + ">>"; default: return "[x |-> " + e('n', d - 1) + ", y |-> " + e('v', d - 1) + "]"; }
      default: switch (r.nextInt(7)) { case 0: return "Head(" + e('s', d - 1) + ")"; case 1: return "((" + e('n', d - 1) + " % 5)..(" + e('n', d - 1) + " % 7))"; case 2: return e('b', d - 1); case 3: return e('s', d - 1); case 4: return "[y |-> " + e('n', d - 1) + ", x |-> " + e('n', d - 1) + "]"; default: return e('n', d - 1); }
    }
  }
  private String bin(String o, int d) { return "(" + e('n', d - 1) + o + e('n', p(3) ? 0 : d - 1) + ")"; }

  /** What an argument can be. */
  private Value value() {
    switch (r.nextInt(26)) {
      case 0: return new StringValue("x"); case 1: return new StringValue(""); case 2: return p(2) ? BoolValue.ValTrue : BoolValue.ValFalse; case 3: return ModelValue.make("m1"); case 4: return TupleValue.EmptyTuple;
      case 5: case 6: return new TupleValue(few()); case 7: { Value[] l = few(); return new FcnRcdValue(new IntervalValue(1, l.length), l); } case 8: { Value[] l = few(); int from = r.nextInt(4) - 1; return new FcnRcdValue(new IntervalValue(from, from + l.length - 1), l); }
      case 9: { Value[] l = few(), k = new Value[l.length]; for (int i = 0; i < k.length; i++) k[i] = IntValue.gen(k.length - i); return new FcnRcdValue(k, l, false); } case 10: return new RecordValue(new UniqueString[] {UniqueString.of("x"), UniqueString.of("y")}, new Value[] {number1(), number1()}, false);
      case 11: return new RecordValue(new UniqueString[] {UniqueString.of("y"), UniqueString.of("x")}, new Value[] {number1(), number1()}, false); case 12: return new RecordValue(new UniqueString[] {UniqueString.of("z")}, new Value[] {number1()}, true); case 13: return new IntervalValue(1, 3); case 14: return new SetEnumValue(few(), false);
      default: return number1();
    }
  }
  private Value number1() { switch (r.nextInt(8)) { case 0: return IntValue.gen(r.nextInt()); case 1: return IntValue.gen(Integer.MAX_VALUE - r.nextInt(3)); case 2: return IntValue.gen(Integer.MIN_VALUE + r.nextInt(3)); case 3: return IntValue.gen(-r.nextInt(20)); default: return IntValue.gen(r.nextInt(12)); } }
  /** A function on an interval, or a sequence. */
  private Value function() { Value[] l = few(); int from = p(3) ? 1 : r.nextInt(9) - 3; return p(4) ? new TupleValue(l) : p(8) ? value() : new FcnRcdValue(new IntervalValue(from, from + l.length - 1), l); }
  /** A record with some of these fields, in any order, or in the order in which TLC has them. */
  private Value record() {
    if (p(12)) return value(); List<String> n = new ArrayList<>(List.of("x", "y", "z", "u", "v")); Collections.shuffle(n, r); n = n.subList(0, 1 + r.nextInt(5)); UniqueString[] l = new UniqueString[n.size()]; Value[] v = new Value[l.length]; for (int i = 0; i < l.length; i++) { l[i] = UniqueString.of(n.get(i)); v[i] = number1(); }
    Value q = new RecordValue(l, v, false); if (!p(5)) q.normalize(); return q;
  }
  private Value[] few() { Value[] l = new Value[1 + r.nextInt(4)]; for (int i = 0; i < l.length; i++) l[i] = p(4) ? new StringValue("s" + r.nextInt(3)) : number1(); return l; }

  /** What `Seen` was asked for, in this order. */
  private static final StringBuilder seen = new StringBuilder();
  /** One that everybody can see at work: it stands in for `Seen`, and writes down that it was asked. */
  static class Eye extends OpValue {
    @Override public Value eval(Value[] l, int control) { seen.append(l[0]).append(':').append(l[1]).append(' '); return l[1]; }
    @Override public byte getKind() { return METHODVALUE; } @Override public int compareTo(Object o) { throw new IllegalStateException(); } @Override public boolean member(Value v) { throw new IllegalStateException(); } @Override public boolean isFinite() { throw new IllegalStateException(); }
    @Override public Value takeExcept(ValueExcept e) { throw new IllegalStateException(); } @Override public Value takeExcept(ValueExcept[] e) { throw new IllegalStateException(); } @Override public boolean isNormalized() { return true; } @Override public Value normalize() { return this; } @Override public boolean isDefined() { return true; } @Override public tlc2.value.IValue deepCopy() { return this; }
    @Override public int size() { return 0; } @Override public StringBuffer toString(StringBuffer b, int o, boolean s) { return b.append("Seen"); } @Override public boolean equals(Object o) { throw new IllegalStateException(); }
  }
  /** The same for several threads, which can't write down anything together. */
  static final class Quiet extends Eye { @Override public Value eval(Value[] l, int control) { return l[1]; } }
  /** TLC's own classes don't have what this version has added. */
  private static void set(Object o, Class<?> c, String field, Object v) { try { java.lang.reflect.Field f = c.getDeclaredField(field); f.setAccessible(true); f.set(o, v); } catch (NoSuchFieldException e) { } catch (IllegalAccessException e) { throw new IllegalStateException(e); } }
  private static boolean known(OpDefNode o) { try { return (Byte) SymbolNode.class.getField("java").get(o) != 0; } catch (NoSuchFieldException e) { return false; } catch (IllegalAccessException e) { throw new IllegalStateException(e); } }
  /** How many expressions were counted; TLC itself doesn't count. */
  private static long work(Tool t) { try { return (Long) Tool.class.getMethod("work").invoke(t); } catch (NoSuchMethodException e) { return 0; } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }

  /** All answers for the module `m` in `d`. `way`: 0 with `Operators`, 1 without. The last ones say which operators are known. */
  public static String[] answers(String d, String m, long seed, int tries, int way) throws Exception {
    PrintStream out = System.out; ToolIO.setMode(ToolIO.TOOL); ToolIO.reset(); System.setOut(new PrintStream(OutputStream.nullOutputStream())); Tool t; try { t = new FastTool(d, m, m, new SimpleFilenameToStream(new String[] {d})); } finally { System.setOut(out); }
    ModuleNode top = t.getSpecProcessor().getRootModule(); for (OpDefNode o : top.getOpDefs()) if (o.getName().toString().equals("Seen")) o.setToolObject(t.getId(), new Eye()); set(t, Tool.class, "counts", true); set(t, Tool.class, "direct", way == 0);
    List<String> l = new ArrayList<>(); OperatorsT g = new OperatorsT(seed); g.r.setSeed(seed);
    for (OpDefNode o : top.getOpDefs()) if (o.getName().toString().matches("D\\d+")) for (int i = 0; i < tries; i++) {
      Context c = Context.Empty; for (FormalParamNode q : o.getParams()) c = c.cons(q, q.getName().toString().equals("f") ? g.function() : q.getName().toString().equals("r") ? g.record() : g.value());
      seen.setLength(0); long had = work(t); String s; try { Value v = t.eval(o.getBody(), c, TLCState.Empty, TLCState.Empty, EvalControl.Clear, CostModel.DO_NOT_RECORD); s = v.getClass().getSimpleName() + " " + v; } catch (StackOverflowError e) { s = "deep"; } catch (Throwable e) { s = "FAILS " + e.getClass().getSimpleName() + ": " + e.getMessage(); }
      SemanticNode x = o.getBody(); l.add((x instanceof OpApplNode ? ((OpApplNode) x).getOperator().getName() : "") + "\t" + o.getName() + "\t" + s + " | " + seen + "\t" + (work(t) - had));
    }
    for (OpDefNode o : top.getOpDefs()) if (known(o)) l.add("known\t" + o.getName()); return l.toArray(new String[0]);
  }
  /** With several workers nobody counts, until one of them has found an error: then each thread counts for itself, also if all of them have the same tool, see `Turns`. How many of `tries` rounds of three threads with one tool came to another number than one worker alone, for the module `m` in `d`. */
  private static String several(String d, String m, long seed, int tries) throws Exception {
    PrintStream out = System.out; ToolIO.setMode(ToolIO.TOOL); System.setOut(new PrintStream(OutputStream.nullOutputStream())); Tool t; try { t = new FastTool(d, m, m, new SimpleFilenameToStream(new String[] {d})); } finally { System.setOut(out); }
    List<OpDefNode> l = new ArrayList<>(); for (OpDefNode o : t.getSpecProcessor().getRootModule().getOpDefs()) { if (o.getName().toString().equals("Seen")) o.setToolObject(t.getId(), new Quiet()); if (o.getName().toString().matches("D\\d+")) l.add(o); }
    long[] alone = new long[3], each = new long[3]; for (int k = 0; k < 3; k++) { long had = t.work(); all(t, l, seed + k, tries); alone[k] = t.work() - had; }
    int had = tlc2.TLCGlobals.getNumWorkers(); int bad = 0; tlc2.TLCGlobals.setNumWorkers(3); try {
      t.tells(false); for (int round = 0; round < 4; round++) {
        final boolean on = round % 2 == 1; if (on) t.tells(true); IdThread[] w = new IdThread[3]; for (int k = 0; k < 3; k++) { final int i = k; w[k] = new IdThread(k) { @Override public void run() { all(t, l, seed + i, tries); each[i] = this.work; } }; } for (IdThread x : w) x.start(); for (IdThread x : w) x.join();
        for (int k = 0; k < 3; k++) if (each[k] != (on ? alone[k] : 0)) { bad++; System.out.println(m + ": worker " + k + " has counted " + each[k] + " and not " + (on ? alone[k] : 0)); } if (on) t.tells(false);
      }
    } finally { tlc2.TLCGlobals.setNumWorkers(had); } return bad + " of 12 counts of several workers wrong, " + alone[0] + " expressions in one of them";
  }
  private static void all(Tool t, List<OpDefNode> l, long seed, int tries) {
    OperatorsT g = new OperatorsT(seed); g.r.setSeed(seed); for (OpDefNode o : l) for (int i = 0; i < tries; i++) {
      Context c = Context.Empty; for (FormalParamNode q : o.getParams()) c = c.cons(q, q.getName().toString().equals("f") ? g.function() : q.getName().toString().equals("r") ? g.record() : g.value());
      try { t.eval(o.getBody(), c, TLCState.Empty, TLCState.Empty, EvalControl.Clear, CostModel.DO_NOT_RECORD); } catch (StackOverflowError | RuntimeException e) { }
    }
  }
  /** The same with the classes of the jar, and from here only this one. */
  private static String[] tlc(String jar, String d, String m, long seed, int tries) throws Exception {
    java.net.URL own = OperatorsT.class.getProtectionDomain().getCodeSource().getLocation(); ClassLoader l = new java.net.URLClassLoader(new java.net.URL[] {Path.of(jar).toUri().toURL(), own}, ClassLoader.getPlatformClassLoader());
    Class<?> c = l.loadClass(OperatorsT.class.getName()), t = l.loadClass(Tool.class.getName()); if (c == OperatorsT.class || !t.getProtectionDomain().getCodeSource().getLocation().getPath().endsWith(".jar")) throw new IllegalStateException("these are not TLC's own classes");
    return (String[]) c.getMethod("answers", String.class, String.class, long.class, int.class, int.class).invoke(null, d, m, seed, tries, 1);
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[1]).toAbsolutePath(); Files.createDirectories(d); long seed = Long.parseLong(a[2]); int defs = Integer.parseInt(a[3]), tries = Integer.parseInt(a[4]); OperatorsT g = new OperatorsT(seed); String m = "Op" + seed;
    StringBuilder b = new StringBuilder("---- MODULE " + m + " ----\nEXTENDS " + (g.naturals ? "Naturals" : "Integers") + ", Sequences\nCONSTANT K\nVARIABLE w\nSeen(k, x) == x\n"); for (int i = 0; i < defs; i++) b.append("D" + i + "(a, b, c, d, f, r) == " + (i % 20 == 7 ? "(" + g.e('n', g.r.nextInt(4)) + ".." + g.e('n', g.r.nextInt(4)) + ")" : g.e("nnnbsv".charAt(i % 6), 1 + g.r.nextInt(5))) + "\n"); b.append("Init == w = 0\nNext == w' = w\n====\n");
    Files.writeString(d.resolve(m + ".tla"), b.toString()); Files.writeString(d.resolve(m + ".cfg"), "CONSTANT K = K\nINIT Init\nNEXT Next\n");
    String[] here = answers(d.toString(), m, seed, tries, 0), by = answers(d.toString(), m, seed, tries, 1), tlc = tlc(a[0], d.toString(), m, seed, tries); int n = defs * tries, good = 0, differ = 0, count = 0; Map<String, int[]> known = new TreeMap<>(); for (int i = n; i < here.length; i++) known.put(here[i].substring(6), new int[2]);
    if (known.isEmpty() || tlc.length != n) throw new IllegalStateException("no operator is known, or TLC knows them, too: this proves nothing");
    for (int i = 0; i < n; i++) {
      String[] x = here[i].split("\t"), y = by[i].split("\t"), z = tlc[i].split("\t"); boolean fails = z[2].startsWith("FAILS"); if (!fails) good++; int[] k = known.get(z[0]); if (k != null) k[fails ? 1 : 0]++;
      if (!x[2].equals(z[2]) || !y[2].equals(z[2])) { if (differ++ < 4) System.out.println(m + " " + z[1] + "\n  here          " + x[2] + "\n  by reflection " + y[2] + "\n  TLC           " + z[2]); } else if (!x[3].equals(y[3]) && count++ < 4) System.out.println(m + " " + z[1] + " counts " + x[3] + " and not " + y[3]);
    }
    if (a.length > 5) System.out.println(m + ": " + several(d.toString(), m, seed, tries));
    StringBuilder q = new StringBuilder(); known.forEach((k, v) -> q.append(' ').append(k).append(' ').append(v[0]).append('/').append(v[1])); System.out.println(m + ": " + n + " tries, " + good + " values, " + (n - good) + " errors, " + differ + " different, " + count + " counted in another way; value/error by the outermost operator:" + q);
  }
}
