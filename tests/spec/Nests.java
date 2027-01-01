import java.net.*;
import java.nio.file.*;
import java.util.*;
import tla2sany.semantic.*;
import tla2sany.semantic.Errors;
import tlc2.tool.FingerprintException;
import tlc2.value.*;
import tlc2.value.impl.*;

/**
 * Unions, intersections and differences inside of each other (`tlc2.value.impl.Nested`) beside TLC's own classes. The same program runs twice, with the classes of the port in front of the jar and with the jar alone, and writes what it sees of random sets: their members in the order in which they come, also after a `reset`
 * and if the one who asks stops on the way (at its end a part is asked again by TLC, and not here, so that is left out), whether values are members, how many there are, what other sets have to do with them, the text of each value, which parts were asked for what and when, and every error with the places in the specification that TLC adds to it. Some parts fail, some can't be gone through,
 * some have a list already, and some come twice. The jar has to be the last part of the class path.
 *
 * `java -cp CLASSES:tla2tools.jar tests/spec/Nests.java COUNT [SEED [DEPTH]]`. Here `Nested` begins with two levels, with `-Dstla.nested=8` as it does in a run.
 */
public class Nests {
  static StringBuilder out; static Random r; static int n(int k) { return r.nextInt(k); } static int number, depth;
  /** A set that writes down what it is asked. */
  static final class Asked extends EnumerableValue implements Enumerable {
    final int id, bad; final Value[] l; final boolean many; Asked(Value[] l, int bad) { this.l = l; this.bad = bad; id = number++; many = false; }
    public byte getKind() { return USERVALUE; } public boolean member(Value x) { out.append('?').append(id); if (bad == 1 && l.length > 0 && x.equals(l[0])) throw new RuntimeException("member of " + id); for (Value v : l) if (v.equals(x)) return true; return false; }
    public Value takeExcept(ValueExcept e) { return this; } public Value takeExcept(ValueExcept[] e) { return this; } public Value normalize() { return this; } public boolean isNormalized() { return true; } public boolean isFinite() { return bad != 5; } public int size() { return l.length; } public boolean isDefined() { return bad != 6; } public IValue deepCopy() { return this; }
    public int compareTo(Object o) { return toSetEnum().compareTo(o); } public Value toSetEnum() { return new SetEnumValue(l.clone(), false); } public StringBuffer toString(StringBuffer b, int o, boolean s) { return b.append("A").append(id); } public IValue permute(IMVPerm p) { return this; } public long fingerPrint(long f) { return f; } public void deepNormalize() { }
    public ValueEnumeration elements() { out.append('(').append(id); if (bad == 2) throw new RuntimeException("elements of " + id); return new ValueEnumeration() { int i; public void reset() { out.append('<').append(id); i = 0; } public Value nextElement() { if (bad == 3 && i == l.length - 1) throw new RuntimeException("a member of " + id); if (i < l.length) out.append('.').append(id); return i < l.length ? l[i++] : null; } }; }
  }
  static ExprNode[] places;
  static <T extends Value> T at(T v) { if (n(3) == 0) v.setSource(places[n(places.length)]); return v; }
  static Value leaf() {
    int k = n(20), a = n(6) - 1; Value[] l = new Value[n(5)]; for (int i = 0; i < l.length; i++) l[i] = IntValue.gen(n(8)); if (k < 9) return at(new Asked(l, n(12) == 0 ? 1 + n(6) : 0)); if (k < 12) return at(new IntervalValue(a, a + n(5) - 1)); if (k < 15) { SetEnumValue s = new SetEnumValue(l, false); if (n(2) == 0) s.normalize(); return at(s); }
    if (k == 15) return at(IntValue.gen(1)); if (k == 16) return at(new SetEnumValue(new Value[] {new StringValue("a"), IntValue.gen(1)}, false)); if (k == 17) return at(new UnionValue(new SetEnumValue(new Value[] {new IntervalValue(0, n(4)), new SetEnumValue(l, false)}, false))); if (k == 18) return tlc2.module.Naturals.Nat(); return at(new SetEnumValue(new Value[0], true));
  }
  static List<Value> had;
  static Value set(int d) {
    if (d <= 0 || n(7) == 0 && d < depth) return leaf(); if (!had.isEmpty() && n(9) == 0) return had.get(n(had.size())); boolean one = n(3) > 0; Value a = set(one ? d - 1 : n(d)), b = set(one ? n(2) == 0 ? 0 : n(d) : d - 1); int k = n(6); Value v = at(k < 3 ? new SetCupValue(a, b) : k == 3 ? new SetCapValue(a, b) : new SetDiffValue(a, b));
    if (n(8) == 0) see("list", () -> { v.fingerPrint(1); return "listed"; }); had.add(v); return v;
  }
  interface What { String get(); }
  static void see(String name, What w) {
    out.append('\n').append(name).append(' '); try { out.append(w.get()); } catch (FingerprintException e) { out.append("FAILS ").append(e.getRootCause()).append(" AT ").append(e.getTrace().replace('\n', '|')); } catch (RuntimeException | AssertionError e) { out.append("FAILS ").append(e); }
  }
  static String some(ValueEnumeration e, int most) { StringBuilder s = new StringBuilder(); Value x; int i = 0; while (i++ < most && (x = e.nextElement()) != null) s.append(x).append(','); return s.toString(); }
  static String of(long seed) {
    r = new Random(seed); number = 0; out = new StringBuilder(); had = new ArrayList<>(); Value v = set(1 + n(depth)); Value w = set(1 + n(3)); Enumerable s = v instanceof Enumerable ? (Enumerable) v : null; int most = n(6);
    for (int k = 0; k < 4 && s != null; k++) switch (n(9)) {
      case 0: see("all", () -> some(s.elements(), 1 << 12)); break; case 1: see("some", () -> { ValueEnumeration e = s.elements(); String a = some(e, most); e.reset(); return a + " again " + some(e, 1 << 12) + " " + e.nextElement(); }); break;
      case 2: see("members", () -> { StringBuilder b = new StringBuilder(); for (int i = -1; i < 8; i++) b.append(v.member(IntValue.gen(i))).append(' '); return b.toString(); }); break; case 3: see("size", () -> "" + v.size()); break;
      case 4: see("in", () -> "" + s.isSubsetEq(w)); break; case 5: if (w instanceof Enumerable) see("around", () -> "" + ((Enumerable) w).isSubsetEq(v)); break; case 6: see("text", () -> v.toString()); break; case 7: see("equal", () -> v.equals(w) + " " + v.compareTo(w)); break;
      default: see("other", () -> v.isFinite() + " " + v.isDefined() + " " + v.member(new StringValue("b")));
    }
    see("after", () -> { StringBuilder b = new StringBuilder(); for (Value x : had) b.append(x.isNormalized() ? '1' : '0'); return b.toString(); }); return out.toString();
  }
  public static void main(String[] a) throws Exception {
    if (a[0].equals("write")) { places = new ExprNode[5]; for (int i = 0; i < places.length; i++) places[i] = new NumeralNode("" + i, tla2sany.st.TreeNode.class.cast(new tla2sany.parser.SyntaxTreeNode(util.UniqueString.uniqueStringOf("M"))), new Errors()); int c = Integer.parseInt(a[1]); long seed = Long.parseLong(a[2]); depth = Integer.parseInt(a[3]); try (java.io.PrintWriter p = new java.io.PrintWriter(a[4])) { for (int i = 0; i < c; i++) { p.println("SET " + (seed + i)); p.println(of(seed + i)); } } return; }
    String seed = a.length > 1 ? a[1] : "1", deep = a.length > 2 ? a[2] : "7", cp = System.getProperty("java.class.path"); int cut = cp.lastIndexOf(java.io.File.pathSeparator); if (cut < 0) throw new Error("CLASSES and the jar"); Path me = Path.of(System.getProperty("nests", "tests/spec/Nests.java")); Path[] f = new Path[2];
    for (int i = 0; i < 2; i++) { f[i] = Files.createTempFile("nests", ".txt"); Process p = new ProcessBuilder(ProcessHandle.current().info().command().get(), "-Xss512m", "-Dstla.nested=" + System.getProperty("stla.nested", "2"), "-cp", i == 0 ? cp.substring(cut + 1) : cp, me.toString(), "write", a[0], seed, deep, f[i].toString()).inheritIO().start(); if (p.waitFor() != 0) throw new Error("it doesn't run"); }
    List<String> x = Files.readAllLines(f[0]), y = Files.readAllLines(f[1]); int bad = 0, fails = 0; String at = ""; for (int i = 0; i < Math.max(x.size(), y.size()); i++) { String p = i < x.size() ? x.get(i) : "-", q = i < y.size() ? y.get(i) : "-"; if (p.startsWith("SET ")) at = p; if (p.contains("FAILS")) fails++; if (!p.equals(q) && bad++ < 6) System.out.println(at + "\n  TLC  " + p + "\n  here " + q); }
    for (Path p : f) Files.delete(p); System.out.println(a[0] + " sets, " + x.size() + " lines, " + bad + " different, " + fails + " with an error"); if (bad > 0) System.exit(1);
  }
}
