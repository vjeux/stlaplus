import java.nio.file.*;
import java.util.*;

/**
 * Random specifications with many small states, for the store: Many DIR SEED COUNT. They have numbers that grow, intervals that are empty, sequences
 * that get longer and shorter, values that change their form late, and steps that the compiler does not know between others that it knows. Invariants,
 * constraints and properties of steps fail after some hundred states, or never. Some end in a deadlock.
 */
public class Many {
  static Random r; static List<String[]> vars; static boolean bound; static int recursive;
  static String pick(String... a) { return a[r.nextInt(a.length)]; }
  static String any(String kinds) { List<String> l = new ArrayList<>(); for (String[] v : vars) if (kinds.contains(v[1])) l.add(v[0]); return l.isEmpty() ? null : l.get(r.nextInt(l.size())); }
  static String num(int d) {
    int k = r.nextInt(14); String v;
    if (bound && k < 3) return "e";
    if (k < 7 && (v = any("n")) != null) return v;
    if (d > 0) switch (k) {
      case 7: if ((v = any("qQ")) != null) return "Len(" + v + ")"; break;
      case 8: if ((v = any("S")) != null) return pick("Cardinality(" + v + ")", "Sum(" + v + ")"); break;
      case 9: if ((v = any("f")) != null) return v + "[" + pick("1", "2", "3", "1 + ((" + num(d - 1) + ") % 3)") + "]"; break;
      case 10: if ((v = any("r")) != null) return v + ".a"; break;
      case 11: return "((" + num(d - 1) + " + " + num(d - 1) + ") % " + (2 + r.nextInt(4)) + ")";
      case 12: return "(IF " + bool(d - 1) + " THEN " + num(d - 1) + " ELSE " + num(d - 1) + ")";
      case 13: if ((v = any("q")) != null) return "(IF " + v + " = <<>> THEN 0 ELSE Head(" + v + "))"; break;
    }
    return "" + r.nextInt(4);
  }
  static String bool(int d) {
    int k = r.nextInt(12); String v;
    if (k < 2 && (v = any("b")) != null) return v;
    if (d > 0) switch (k) {
      case 2: return "(" + bool(d - 1) + pick(" /\\ ", " \\/ ") + bool(d - 1) + ")";
      case 3: return "~" + bool(d - 1);
      case 4: if ((v = any("S")) != null) return "(" + num(d - 1) + " \\in " + v + ")"; break;
      case 5: if ((v = any("i")) != null) return pick("(" + num(d - 1) + " \\in " + v + ")", "(" + v + " = {})", "(Cardinality(" + v + ") > 1)"); break;
      case 6: if ((v = any("s")) != null) return "(" + v + pick(" = ", " # ") + pick("\"a\"", "\"b\"", "\"c\"") + ")"; break;
      case 7: if ((v = any("qQ")) != null) return "(" + v + pick(" = ", " # ") + "<<>>)"; break;
      case 8: if ((v = any("S")) != null) return "(" + pick("\\E", "\\A") + " z \\in " + v + " : z " + pick("<", ">", "#") + " " + num(0) + ")"; break;
    }
    return "(" + num(d) + pick(" < ", " = ", " # ", " >= ") + num(d) + ")";
  }
  /** What a variable becomes, and what has to hold before. */
  static String[] step(String[] v) {
    String x = v[0]; int m = Integer.parseInt(v[2]);
    switch (v[1].charAt(0)) {
      case 'n': switch (r.nextInt(5)) { case 0: return new String[] {x + " < " + m, x + " + 1"}; case 1: return new String[] {x + " > 0", x + " - 1"}; case 2: return new String[] {null, "(" + x + " + " + num(1) + ") % " + (m + 1)}; case 3: return new String[] {null, "(" + num(1) + ") % " + (m + 1)}; default: return new String[] {x + " = " + m, "0"}; }
      case 'w': switch (r.nextInt(5)) { case 0: case 1: return new String[] {x + " < " + m + " /\\ " + x + " > -" + m, x + " * " + (2 + r.nextInt(5)) + " + " + num(0)}; case 2: return new String[] {bool(1), "(0 - " + x + ")"}; case 3: return new String[] {x + " >= " + m, x + " % " + (3 + r.nextInt(5))}; default: return new String[] {bool(1), num(1)}; }
      case 'b': return new String[] {null, pick("~" + x, bool(1), "TRUE")};
      case 's': return new String[] {null, pick("\"a\"", "\"b\"", "\"c\"", "(IF " + bool(1) + " THEN \"b\" ELSE " + x + ")")};
      case 'm': return new String[] {null, pick("m1", "m2", "(IF " + x + " = m1 THEN m2 ELSE m1)")};
      case 'S': return new String[] {null, pick(x + " \\cup {(" + num(1) + ") % " + m + "}", x + " \\ {" + num(1) + "}", "{}", "{z \\in " + x + " : z # " + num(0) + "}", "{(" + num(0) + ") % " + m + ", (" + num(0) + ") % " + m + "}")};
      case 'i': return new String[] {null, pick("(" + num(1) + ")..(" + num(1) + ")", "(" + num(0) + " + 1)..(" + num(0) + ")", "(" + num(1) + ").." + r.nextInt(3))};
      case 'q': switch (r.nextInt(4)) { case 0: case 1: return new String[] {"Len(" + x + ") < " + m, "Append(" + x + ", " + num(1) + ")"}; case 2: return new String[] {x + " # <<>>", "Tail(" + x + ")"}; default: return new String[] {bool(0), "<<>>"}; }
      case 'Q': switch (r.nextInt(4)) { case 0: case 1: return new String[] {"Len(" + x + ") < " + m, "Append(" + x + ", " + v[3].replace("#", num(0)).replace("%", pick("TRUE", "FALSE")) + ")"}; case 2: return new String[] {x + " # <<>>", "Tail(" + x + ")"}; default: return new String[] {bool(0), "<<" + v[3].replace("#", num(0)).replace("%", bool(0)) + ">>"}; }
      case 'r': return new String[] {null, pick("[" + x + " EXCEPT !.a = (@ + 1) % " + (m + 1) + "]", "[" + x + " EXCEPT !.b = ~@]", "[a |-> " + num(0) + ", b |-> " + bool(0) + ", s |-> \"a\"]", "[" + x + " EXCEPT !.s = " + pick("\"a\"", "\"b\"") + ", !.a = " + num(0) + "]")};
      case 'f': return new String[] {null, pick("[" + x + " EXCEPT ![1 + ((" + num(1) + ") % 3)] = (@ + 1) % " + (m + 1) + "]", "[" + x + " EXCEPT ![" + (1 + r.nextInt(3)) + "] = " + num(0) + "]", "[z \\in 1..3 |-> " + pick("z", num(0), "IF z = " + num(0) + " THEN 1 ELSE 0") + "]")};
      case 'g': return new String[] {null, "[" + x + " EXCEPT ![" + pick("m1", "m2") + "] = " + pick("@ \\cup {" + num(0) + "}", "{}", "@ \\ {" + num(0) + "}") + "]"};
      default: return new String[] {bool(1), v[3 + r.nextInt(v.length - 3)].replace("#", num(0)).replace("@", x)}; // another form
    }
  }
  static String action() {
    bound = r.nextInt(3) == 0; StringBuilder b = new StringBuilder(); List<String> parts = new ArrayList<>(); Set<String> done = new HashSet<>();
    if (r.nextInt(3) == 0) parts.add(bool(1));
    int n = 1 + r.nextInt(2); if (r.nextInt(8) == 0) n = vars.size();
    for (int i = 0; i < n; i++) { String[] v = vars.get(r.nextInt(vars.size())); if (!done.add(v[0])) continue; String[] s = step(v); if (s[0] != null) parts.add(0, s[0]); int k = r.nextInt(12); parts.add(k == 0 && v[1].equals("n") ? v[0] + "' \\in {" + num(0) + ", " + num(0) + "}" : k == 1 && v[1].equals("n") ? v[0] + "' \\in UNION {{" + num(0) + "}, {0, " + num(0) + "}}" : v[0] + "' = " + s[1]); }
    StringBuilder u = new StringBuilder(); for (String[] v : vars) if (!done.contains(v[0])) u.append(u.length() > 0 ? ", " : "").append(v[0]); if (u.length() > 0) parts.add("UNCHANGED <<" + u + ">>");
    if (bound) b.append("\\E e \\in ").append(pick("0..2", "{0, 3}", "1..2", any("S") == null ? "{1}" : any("S"))).append(" : ");
    for (String p : parts) b.append("/\\ ").append(p).append(' ');
    bound = false; return b.toString();
  }
  static String free(String[] v) {
    String x = v[0], o = "", e; int m = Integer.parseInt(v[2]); for (String[] w : vars) if (w != v) o += (o.isEmpty() ? "" : ", ") + w[0];
    switch (v[1].charAt(0)) {
      case 'n': e = x + "' = (" + x + " + 1) % " + (m + 1); break;
      case 'w': e = x + " < " + m + " /\\ " + x + "' = " + x + " * 3 + 1"; break;
      case 'b': e = x + "' = ~" + x; break;
      case 's': e = x + "' \\in {\"a\", \"b\", \"c\"}"; break;
      case 'm': e = x + "' \\in {m1, m2}"; break;
      case 'S': e = "\\E y \\in 0.." + (m - 1) + " : " + x + "' = IF y \\in " + x + " THEN " + x + " \\ {y} ELSE " + x + " \\cup {y}"; break;
      case 'i': e = "\\E y \\in 0..2 : " + x + "' = y.." + r.nextInt(3); break;
      case 'q': e = "\\E y \\in 0..1 : IF Len(" + x + ") < " + m + " THEN " + x + "' = Append(" + x + ", y) ELSE " + x + "' = Tail(" + x + ")"; break;
      case 'r': e = x + "' = [" + x + " EXCEPT !.a = (@ + 1) % 3, !.b = ~@]"; break;
      case 'f': e = "\\E y \\in 1..3 : " + x + "' = [" + x + " EXCEPT ![y] = (@ + 1) % " + (m + 1) + "]"; break;
      case 'g': e = "\\E y \\in {m1, m2} : " + x + "' = [" + x + " EXCEPT ![y] = IF @ = {} THEN {1} ELSE {}]"; break;
      default: return action();
    }
    return "(" + e + ") /\\ UNCHANGED <<" + o + ">>";
  }
  static String rare(String s) { int n = 1 + r.nextInt(2); StringBuilder b = new StringBuilder("~("); for (int i = 0; i < n; i++) { String v = any("n"); b.append(i > 0 ? " /\\ " : "").append(v == null ? bool(1) : v + s + " = " + r.nextInt(4)); } return b.append(" /\\ ").append(bool(1)).append(")").toString(); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int n = Integer.parseInt(a[2]);
    for (int i = 0; i < n; i++) {
      r = new Random((Long.parseLong(a[1]) * 1000003L + i) * 0x9E3779B97F4A7C15L); vars = new ArrayList<>(); int k = 3 + r.nextInt(3); String init = "", name = "M" + i; vars.add(new String[] {"v0", "n", "" + (3 + r.nextInt(5))}); String[] first = {"0"}; init = "v0 = 0";
      for (int j = 1; j < k; j++) {
        String v = "v" + j; String t = pick("n", "n", "w", "b", "s", "m", "S", "S", "i", "i", "q", "q", "Q", "r", "f", "g", "v", "v"), x;
        switch (t) {
          case "n": vars.add(new String[] {v, t, "" + (2 + r.nextInt(6))}); x = "" + r.nextInt(2); break;
          case "w": vars.add(new String[] {v, t, pick("9", "100", "5000", "70000", "1000000")}); x = pick("1", "0", "(-1)"); break;
          case "b": vars.add(new String[] {v, t, "0"}); x = "FALSE"; break;
          case "s": vars.add(new String[] {v, t, "0"}); x = "\"a\""; break;
          case "m": vars.add(new String[] {v, t, "0"}); x = "m1"; break;
          case "S": vars.add(new String[] {v, t, "" + (2 + r.nextInt(4))}); x = pick("{}", "{0}", "{0, 1}"); break;
          case "i": vars.add(new String[] {v, t, "0"}); x = pick("1..0", "0..1", "2..2", "3..1"); break;
          case "q": vars.add(new String[] {v, t, "" + (1 + r.nextInt(3))}); x = pick("<<>>", "<<1>>"); break;
          case "Q": { String e = pick("<<#>>", "[a |-> #, b |-> %]", "<<#, #>>", "IF % THEN <<>> ELSE <<#>>", "{#}"); vars.add(new String[] {v, t, "" + (1 + r.nextInt(2)), e}); x = "<<>>"; break; }
          case "r": vars.add(new String[] {v, t, "2"}); x = "[a |-> 0, b |-> FALSE, s |-> \"a\"]"; break;
          case "f": vars.add(new String[] {v, t, "" + (1 + r.nextInt(2))}); x = "[z \\in 1..3 |-> 0]"; break;
          case "g": vars.add(new String[] {v, t, "0"}); x = "[z \\in {m1, m2} |-> {}]"; break;
          default: { List<String> l = new ArrayList<>(List.of("<<>>", "<<#>>", "<<#, 1, 2>>", "<<#, <<1>>>>", "[a |-> #]", "[a |-> #, b |-> \"x\"]", "{#}", "{#, 1}", "{\"a\"}", "#..2", "0..#", "\"a\"", "5", "TRUE", "[z \\in 1..2 |-> #]", "[z \\in {1, 2} |-> #]", "{{}, {#}}", "@", "m2", "[z \\in 1..0 |-> 0]", "[z \\in 5..4 |-> 0]", "[z \\in {} |-> 0]", "3..(1 + #)", "[z \\in 2..(2 + #) |-> 0]")); Collections.shuffle(l, r); List<String> w = new ArrayList<>(List.of(v, t, "0")); w.addAll(l.subList(0, 2 + r.nextInt(3))); vars.add(w.toArray(new String[0])); x = l.get(0).replace("#", "0").replace("@", "0"); }
        }
        init += " /\\ " + v + " = " + x;
      }
      StringBuilder b = new StringBuilder("---- MODULE " + name + " ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANTS m1, m2\nVARIABLES "); String all = ""; for (String[] v : vars) all += (all.isEmpty() ? "" : ", ") + v[0]; b.append(all).append("\n");
      b.append("RECURSIVE Sum(_)\nSum(s) == IF s = {} THEN 0 ELSE LET z == CHOOSE z \\in s : TRUE IN z + Sum(s \\ {z})\n");
      b.append(r.nextInt(5) == 0 ? "Init == v0 \\in 0..2 /\\ " + init.substring(init.indexOf(' ', 5) < 0 ? 6 : init.indexOf("/\\") + 3) : "Init == " + init).append("\n");
      // Most variables can always move on their own, so that there are many states.
      int acts = 2 + r.nextInt(4); for (int j = 0; j < acts; j++) b.append("A" + j + " == ").append(action()).append("\n");
      for (String[] v : vars) if (r.nextInt(6) > 0) b.append("A" + acts++ + " == ").append(free(v)).append("\n"); b.append("Next == "); for (int j = 0; j < acts; j++) b.append(j > 0 ? " \\/ " : "").append("A" + j); b.append("\n");
      StringBuilder c = new StringBuilder("CONSTANTS m1 = m1 m2 = m2\n"); int f = r.nextInt(10); boolean prop = r.nextInt(3) == 0;
      if (prop) { b.append("Spec == Init /\\ [][Next]_<<" + all + ">>\nStep == [][" + (r.nextInt(2) == 0 ? "v0' >= v0 - " + (3 + r.nextInt(6)) : "(" + rare("") + " \\/ " + rare("'") + ")") + "]_<<" + all + ">>\n"); c.append("SPECIFICATION Spec\nPROPERTY Step\n"); } else c.append("INIT Init\nNEXT Next\n");
      if (f < 7) { b.append("Inv == " + (f < 4 ? "v0 \\in 0..9" : rare("")) + "\n"); c.append("INVARIANT Inv\n"); }
      if (r.nextInt(4) > 0) { b.append("Con == " + pick("v0 < 7", rare(""), "v0 < 7 /\\ " + rare(""), "Cardinality({z \\in 0..3 : z < v0}) < 4") + "\n"); c.append("CONSTRAINT Con\n"); }
      if (r.nextInt(4) == 0) { b.append("Act == " + pick("v0' # 5 \\/ v0 = 4", "(" + rare("") + " \\/ " + rare("'") + ")") + "\n"); c.append("ACTION_CONSTRAINT Act\n"); }
      c.append("CHECK_DEADLOCK " + (r.nextInt(3) == 0 ? "TRUE" : "FALSE") + "\n"); b.append("====\n"); Files.writeString(d.resolve(name + ".tla"), b); Files.writeString(d.resolve(name + ".cfg"), c);
    }
  }
}
