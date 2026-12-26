import java.nio.file.*;
import java.util.*;
/**
 * Random models with sets of sets, for `Onoff.java`: Nested DIRECTORY FIRST COUNT. Numbers stay below a bound, so the analysis can find what the inner sets have. TLC prints during the search, from the states that the code has made; a
 * trace would not do, because TLC works that out itself. Some models fail late in the run, and every sixth one has SYMMETRY, a VIEW or a temporal property.
 */
public class Nested {
  private final Random r; private int names; private final int most; private final boolean bad, spans;
  private Nested(long s) { r = new Random(s * 7919 + 13); most = new int[] {6, 8, 9, 12, 60}[r.nextInt(5)]; bad = p(3); spans = p(8); }
  private boolean p(int k) { return r.nextInt(k) == 0; }
  private String of(String... l) { return l[r.nextInt(l.length)]; }
  private static String without(List<String> l, String x, String t) { l.remove(x); return t; }
  /** The names that are there: numbers, sets, sets of sets. */
  private List<String> is = new ArrayList<>(), ss = new ArrayList<>(), fs = new ArrayList<>();
  private String num(int d) {
    if (d <= 0 || p(3)) return !is.isEmpty() && !p(3) ? is.get(r.nextInt(is.size())) : "" + r.nextInt(p(6) ? most : 6);
    switch (r.nextInt(5)) {
      case 0: return "((" + num(d - 1) + " + 1) % " + most + ")"; case 1: return "(Cardinality(" + set(d - 1) + ") % 6)"; case 2: return "(Cardinality(" + few(d - 1) + ") % 6)";
      case 3: return "(n % " + (2 + r.nextInt(4)) + ")"; default: return "(IF " + yes(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")";
    }
  }
  private String set(int d) {
    if (d <= 0 || p(4)) { if (!ss.isEmpty() && !p(3)) return ss.get(r.nextInt(ss.size())); int k = r.nextInt(4); StringBuilder b = new StringBuilder("{"); for (int i = 0; i < k; i++) b.append(i > 0 ? ", " : "").append(num(0)); return b + "}"; }
    String x = "x" + ++names;
    switch (r.nextInt(spans ? 10 : 9)) {
      case 0: return "(" + set(d - 1) + " \\cup " + set(d - 1) + ")"; case 1: return "(" + set(d - 1) + " \\ " + set(d - 1) + ")"; case 2: return "(" + set(d - 1) + " \\cap " + set(d - 1) + ")"; case 3: case 4: return "(UNION " + few(d - 1) + ")";
      case 5: { String s = set(d - 1); is.add(x); return without(is, x, "{" + x + " \\in " + s + " : " + yes(d - 1) + "}"); }
      case 6: { String s = set(d - 1); is.add(x); return without(is, x, "{" + num(d - 1) + " : " + x + " \\in " + s + "}"); }
      case 7: { String y = "z" + names, w = "w" + names, f = few(d - 1); ss.add(x); return without(ss, x, "(LET " + y + " == " + f + " IN IF " + y + " = {} THEN {} ELSE CHOOSE " + x + " \\in " + y + " : " + (p(2) ? "TRUE" : yes(1) + " \\/ \\A " + w + " \\in " + y + " : " + w + " = " + x + " \\/ TRUE") + ")"); }
      case 8: return "{" + num(d - 1) + ", " + num(d - 1) + "}"; default: return "(" + num(0) + ".." + num(0) + ")";
    }
  }
  private String few(int d) {
    if (d <= 0 || p(5)) { if (!fs.isEmpty() && !p(4)) return fs.get(r.nextInt(fs.size())); int k = r.nextInt(3); StringBuilder b = new StringBuilder("{"); for (int i = 0; i < k; i++) b.append(i > 0 ? ", " : "").append(set(0)); return b + "}"; }
    String x = "y" + ++names;
    switch (r.nextInt(13)) {
      case 0: case 1: return "(" + few(d - 1) + " \\cup {" + set(d - 1) + "})"; case 2: return "(" + few(d - 1) + " \\cup " + few(d - 1) + ")"; case 3: return "(" + few(d - 1) + " \\ {" + set(d - 1) + "})"; case 4: return "(" + few(d - 1) + " \\ " + few(d - 1) + ")";
      case 5: return "(" + few(d - 1) + " \\cap " + few(d - 1) + ")"; case 6: { String f = few(d - 1); ss.add(x); return without(ss, x, "{" + x + " \\in " + f + " : " + yes(d - 1) + "}"); }
      case 7: { String f = few(d - 1); ss.add(x); return without(ss, x, "{" + set(d - 1) + " : " + x + " \\in " + f + "}"); } case 8: { String f = p(2) ? "0.." + r.nextInt(4) : set(d - 1); is.add(x); return without(is, x, "{" + set(d - 1) + " : " + x + " \\in " + f + "}"); }
      case 9: return "(IF " + yes(d - 1) + " THEN " + few(d - 1) + " ELSE " + few(d - 1) + ")"; case 10: { String f = few(d - 1); fs.add(x); return without(fs, x, "(LET " + x + " == " + f + " IN " + few(d - 1) + ")"); }
      case 11: return "{" + set(d - 1) + ", " + set(d - 1) + "}"; default: return p(4) ? "(SUBSET {" + num(0) + ", " + num(0) + "})" : "{" + set(d - 1) + "}";
    }
  }
  private String yes(int d) {
    if (d <= 0) return num(0) + " < " + num(0);
    // What TLC can't compare, from some step on.
    if (bad && p(4)) return "(IF n < " + of("3", "8", "30", "45") + " THEN " + yes(d - 1) + " ELSE " + of(set(d - 1) + " = 5", num(0) + " \\in " + num(0), set(0) + " \\in " + set(d - 1), "\"x\" \\in " + few(d - 1), few(d - 1) + " = {1}", yes(d - 1)) + ")";
    switch (r.nextInt(12)) {
      case 0: case 1: return "(" + set(d - 1) + " \\in " + few(d - 1) + ")"; case 2: return "(" + num(d - 1) + " \\in " + set(d - 1) + ")"; case 3: return "(" + few(d - 1) + " = " + few(d - 1) + ")"; case 4: return "(" + few(d - 1) + " \\subseteq " + few(d - 1) + ")";
      case 5: return "(" + set(d - 1) + " = " + set(d - 1) + ")"; case 6: return "(" + set(d - 1) + " \\subseteq " + set(d - 1) + ")"; case 7: case 8: return "(" + any(d, of("\\E ", "\\A ")) + ")"; case 9: return "~" + yes(d - 1);
      case 10: return "(" + few(d - 1) + " \\subseteq SUBSET " + set(d - 1) + ")"; default: return "(" + num(d - 1) + " < " + num(d - 1) + ")";
    }
  }
  private String any(int d, String q) { String x = "x" + ++names, f = few(d - 1); ss.add(x); return without(ss, x, q + x + " \\in " + f + " : " + yes(d - 1)); }

  private String model(String name) {
    int form = r.nextInt(4), k = 1 + r.nextInt(3), deep = 2 + r.nextInt(2), many = k == 1 ? 60 : k == 2 ? 9 : 6; // 0: two sets of sets; 1: one, and a set; 2: in a record; 3: in a function
    StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets, TLC\nVARIABLES n, s, t\n"); String i1 = few(1), i2 = few(1);
    b.append("Init == n = 0 /\\ ").append(form == 0 ? "s = " + i1 + " /\\ t = " + i2 : form == 1 ? "s = " + i1 + " /\\ t = " + set(0) : form == 2 ? "s = [a |-> " + i1 + ", b |-> " + i2 + "] /\\ t = 0" : "s = [j \\in 1..2 |-> IF j = 1 THEN " + i1 + " ELSE " + i2 + "] /\\ t = " + set(0)).append("\n");
    is.add("n % " + most); if (form == 0) fs.addAll(List.of("s", "t")); else if (form == 1) { fs.add("s"); ss.add("t"); } else if (form == 2) { fs.addAll(List.of("s.a", "s.b")); is.add("t"); } else { fs.addAll(List.of("s[1]", "s[2]")); ss.add("t"); }
    for (int i = 0; i < k; i++) {
      b.append("A").append(i).append(" == "); String x = null; boolean f = false; if (p(3)) { x = "x" + ++names; f = p(2); b.append("\\E ").append(x).append(" \\in ").append(f ? few(1) : "0..2").append(" : "); (f ? ss : is).add(x); }
      b.append("/\\ ").append(p(3) ? yes(1) + " \\/ n % 2 = " + i % 2 : "TRUE").append("\n  /\\ "); if (p(2)) b.append(any(3, of("\\A ", "\\A ", "\\E "))).append("\n  /\\ ");
      if (form == 0) b.append(p(5) ? "s' \\in {" + few(deep) + ", " + few(1) + "}" : "s' = " + few(deep)).append("\n  /\\ ").append(p(3) ? "UNCHANGED t" : "t' = " + few(deep));
      else if (form == 1) b.append("s' = ").append(few(deep)).append("\n  /\\ ").append(p(4) ? "UNCHANGED t" : p(4) ? "t' \\in " + few(1) : "t' = " + set(deep));
      else if (form == 2) b.append(p(2) ? "s' = [s EXCEPT !.a = " + few(deep) + "]" : "s' = [a |-> " + few(deep) + ", b |-> " + few(1) + "]").append("\n  /\\ t' = ").append(num(2));
      else b.append(p(2) ? "s' = [s EXCEPT ![1] = " + few(deep) + ", ![2] = " + few(1) + "]" : "s' = [j \\in 1..2 |-> IF j = " + num(0) + " THEN " + few(deep) + " ELSE s[j]]").append("\n  /\\ t' = ").append(set(2));
      b.append("\n"); if (x != null) (f ? ss : is).remove(x);
    }
    b.append("Next == n < ").append(many).append(" /\\ n' = n + 1 /\\ ("); for (int i = 0; i < k; i++) b.append(i > 0 ? " \\/ " : "").append("A").append(i);
    return b.append(")\n  /\\ (n % ").append(k == 1 ? 7 : 3).append(" = 2 => PrintT(<<n, s, t, ").append(few(2)).append(", ").append(set(2)).append(", ").append(yes(2)).append(">>))\nInv == n < 100 \\/ ").append(yes(2)).append("\n====\n").toString();
  }
  private static final String[] OPS = {"s \\cup {{<<x, n % 3>>, <<y, 3>>}}", "s \\ {{<<x, n % 3>>, <<y, 3>>}}", "{z \\cup {<<x, 3>>} : z \\in s}", "{z \\in s : <<x, 1>> \\notin z}", "(s \\ {{<<x, 0>>}}) \\cup {{<<y, n % 4>>}}", "{{<<x, 0>>}, {<<y, n % 3>>}, {<<x, 1>>, <<y, 2>>}}", "s \\cup t",
    "s \\cap t", "{z \\ {<<x, 1>>} : z \\in s} \\cup {{<<y, 2>>}}", "{z \\cap w : z \\in s, w \\in t}", "s \\cup {UNION t}"};
  /** The inner sets have pairs of a model value and a number. `k` = 0: SYMMETRY, 1: a VIEW, 2: a temporal property. */
  private String more(String name, int k) {
    int deep = 3 + r.nextInt(2); return "---- MODULE " + name + " ----\nEXTENDS Integers, FiniteSets, TLC\nCONSTANTS a, b, c\nVARIABLES n, s, t\nM == {a, b, c}\nvars == <<n, s, t>>\nInit == n = 0 /\\ s = {{<<a, 0>>, <<b, 1>>}, {<<c, 2>>}} /\\ t = {{<<b, 3>>}}\n"
      + "Next == (n < " + deep + " /\\ n' = n + 1 /\\ \\E x \\in M, y \\in M : (s' = " + of(OPS) + " \\/ s' = " + of(OPS) + ") /\\ t' = (IF n % 2 = 0 THEN t ELSE " + of(OPS) + "))" + (k == 2 ? " \\/ (n = " + deep + " /\\ n' = 0 /\\ UNCHANGED <<s, t>>)" : "")
      + "\nSym == Permutations(M)\nView == " + of("<<s, n>>", "<<Cardinality(s), t, n>>") + "\nCon == Cardinality(s) < 6 /\\ Cardinality(t) < 6\nInv == n < 2 \\/ Cardinality(s) < " + (3 + r.nextInt(6)) + " \\/ {<<a, 0>>} \\in s\nSpec == Init /\\ [][Next]_vars /\\ WF_vars(Next)\nLive == []<>(n = 0) /\\ [](s = {} => <>(n = 1))\n====\n";
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); long from = Long.parseLong(a[1]); int n = Integer.parseInt(a[2]);
    for (long i = from; i < from + n; i++) {
      String m = "N" + i; int k = (int) (i / 6 % 3); boolean more = i % 6 == 0; Nested g = new Nested(i); Files.writeString(d.resolve(m + ".tla"), more ? g.more(m, k) : g.model(m));
      Files.writeString(d.resolve(m + ".cfg"), (more && k == 2 ? "SPECIFICATION Spec\nPROPERTY Live\n" : "INIT Init\nNEXT Next\nINVARIANT Inv\n") + "CHECK_DEADLOCK FALSE\n" + (more ? "CONSTANTS a = a b = b c = c\nCONSTRAINT Con\n" + (k == 0 ? "SYMMETRY Sym\n" : k == 1 ? "VIEW View\n" : "") : ""));
    }
  }
}
