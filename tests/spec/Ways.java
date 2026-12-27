import java.nio.file.*; import java.util.*;
/**
 * Ways DIR SEED COUNT: random initial predicates with 7 to 12 variables, in which several ways give values to different variables and then meet again: \/, IF, CASE, \E, =>, names with arguments, and all of these inside of each other. What comes behind
 * such a place is a test for the variables that have a value on this way, and a choice for the others. So whoever remembers how it goes on there has to know exactly which ones have a value. Invariants and constraints read many variables; some of
 * them fail. With `-Dstla.compile.sum=true` on both sides, a state with a wrong value is noticed, too.
 */
public class Ways {
  static Random r; static int n; static String[] name; static String[][] all; static long most;
  /** Values of one kind each, so that TLC can compare what one way gives with what another one asks for. */
  static final String[][] KINDS = {{"0", "1", "2", "3"}, {"5", "7", "9"}, {"-1", "0", "4000"}, {"TRUE", "FALSE"}, {"\"a\"", "\"b\"", "\"c\""}, {"{}", "{1}", "{1, 2}"}, {"<<1, 2>>", "<<2, 1>>", "<<3, 3>>"}, {"[a |-> 0, b |-> 1]", "[a |-> 1, b |-> 0]"}, {"p1", "p2"}, {"[i \\in 1..2 |-> 0]", "[i \\in 1..2 |-> i]"}};
  static String any(int v) { return r.nextInt(3) > 0 ? goal[v] : all[v][r.nextInt(all[v].length)]; }
  static String set(int v, int k) { List<String> l = new ArrayList<>(Arrays.asList(all[v])); Collections.shuffle(l, r); if (r.nextInt(6) > 0) { l.remove(goal[v]); l.add(0, goal[v]); } l = new ArrayList<>(l.subList(0, Math.min(k, l.size()))); Collections.shuffle(l, r); return "{" + String.join(", ", l) + "}"; }
  /** The variables of `s`, one of them. */
  static int one(BitSet s) { int k = r.nextInt(s.cardinality()), i = s.nextSetBit(0); while (k-- > 0) i = s.nextSetBit(i + 1); return i; }

  /**
   * A condition on variables that have a value for sure. There is one assignment that all of it has to allow (`goal`): most conditions are written so that they hold for it, and most values are its values. Else nearly all predicates
   * would contradict themselves, and have no state at all.
   */
  static String test(BitSet sure, int deep) { for (int i = 0; ; i++) { String s = test1(sure, deep); if (i > 20 || holds(s) || r.nextInt(12) == 0) return i > 20 ? "TRUE" : s; } }
  static String[] goal;
  /** Whether such a condition holds for the assignment. */
  static boolean holds(String s) { int[] at = {0}; return or(s, at); }
  private static boolean or(String s, int[] at) { boolean x = and(s, at); while (s.startsWith(" \\/ ", at[0])) { at[0] += 4; x |= and(s, at); } return x; }
  private static boolean and(String s, int[] at) { boolean x = atom(s, at); while (s.startsWith(" /\\ ", at[0])) { at[0] += 4; x &= atom(s, at); } return x; }
  private static boolean atom(String s, int[] at) {
    if (s.startsWith("TRUE", at[0])) { at[0] += 4; return true; } if (s.startsWith("FALSE", at[0])) { at[0] += 5; return false; } if (s.charAt(at[0]) == '~') { at[0]++; return !atom(s, at); }
    if (s.charAt(at[0]) == '(') { at[0]++; boolean x = or(s, at); at[0]++; return x; }
    int e = s.indexOf(' ', at[0]), v = Arrays.asList(name).indexOf(s.substring(at[0], e)); String x = goal[v]; int o = s.indexOf(' ', e + 1); String op = s.substring(e + 1, o); at[0] = o + 1;
    if (op.equals("\\in")) { at[0]++; boolean in = false; while (true) { String y = value(s, at, v); in |= y.equals(x); if (s.charAt(at[0]) == '}') { at[0]++; return in; } at[0] += 2; } }
    String y = value(s, at, v); return op.equals("=") == y.equals(x);
  }
  private static String value(String s, int[] at, int v) { String b = null; for (String y : all[v]) if (s.startsWith(y, at[0]) && (b == null || y.length() > b.length())) b = y; if (b == null) { int e = at[0]; while (e < s.length() && Character.isLetterOrDigit(s.charAt(e))) e++; b = goal[Arrays.asList(name).indexOf(s.substring(at[0], e))]; at[0] = e; return b; } at[0] += b.length(); return b; }
  static String test1(BitSet sure, int deep) {
    if (sure.isEmpty()) return r.nextInt(4) == 0 ? "FALSE" : "TRUE"; int v = one(sure);
    switch (r.nextInt(deep > 0 ? 7 : 3)) { case 0: return name[v] + " = " + any(v); case 1: return name[v] + " # " + any(v); case 2: return name[v] + " \\in " + set(v, 2); case 3: return "(" + test(sure, deep - 1) + " \\/ " + test(sure, deep - 1) + ")"; case 4: return "(" + test(sure, deep - 1) + " /\\ " + test(sure, deep - 1) + ")"; case 5: return "~(" + test(sure, deep - 1) + ")"; default: { int w = one(sure); return all[v] == all[w] ? name[v] + " = " + name[w] : test(sure, deep - 1); } }
  }
  /** Gives a value to a variable that may have none yet, or asks about the one that it has. */
  static String give(int v, BitSet sure) {
    String s; List<Integer> like = new ArrayList<>(); for (int w = sure.nextSetBit(0); w >= 0; w = sure.nextSetBit(w + 1)) if (w != v && all[w] == all[v]) like.add(w);
    if (!like.isEmpty() && r.nextInt(3) == 0) s = name[v] + " = " + name[like.get(r.nextInt(like.size()))]; else if (r.nextInt(3) == 0 && most > 3) { int k = 2 + r.nextInt(2); if (!sure.get(v)) most /= k; s = name[v] + " \\in " + set(v, k); } else s = name[v] + " = " + any(v);
    sure.set(v); return s;
  }
  /** Something that gives values, and changes `sure` to the variables that have one on every way through it. */
  static String part(BitSet sure, int deep) {
    int kind = deep <= 0 ? 0 : r.nextInt(12);
    if (kind < 3) return give(r.nextInt(n), sure);
    if (kind < 6) { int k = 2 + r.nextInt(2); if (most > k) most /= k; List<String> l = new ArrayList<>(); BitSet both = null; for (int i = 0; i < k; i++) { BitSet s = (BitSet) sure.clone(); l.add(some(s, deep - 1)); if (both == null) both = s; else both.and(s); } sure.or(both); return "(" + String.join(" \\/ ", l) + ")"; }
    if (kind < 8) { String c = test(sure, 1); BitSet a = (BitSet) sure.clone(), b = (BitSet) sure.clone(); String x = some(a, deep - 1), y = some(b, deep - 1); a.and(b); sure.or(a); return "(IF " + c + " THEN " + x + " ELSE " + y + ")"; }
    if (kind == 8) { int k = 2 + r.nextInt(2); StringBuilder s = new StringBuilder("(CASE "); BitSet both = null; for (int i = 0; i < k; i++) { BitSet a = (BitSet) sure.clone(); String c = test(sure, 1), x = some(a, deep - 1); s.append(i > 0 ? " [] " : "").append(i == k - 1 ? "OTHER" : c).append(" -> ").append(x); if (both == null) both = a; else both.and(a); } sure.or(both); return s + ")"; }
    if (kind == 9) { int v = r.nextInt(n); String q = "e" + (++names); int k = 1 + r.nextInt(2); if (most > k) most /= k; BitSet a = (BitSet) sure.clone(); a.set(v); String x = "(\\E " + q + " \\in " + set(v, k) + " : " + name[v] + " = " + q + " /\\ " + some(a, deep - 1) + ")"; sure.or(a); return x; }
    if (kind == 10) { String c = test(sure, 1); BitSet a = (BitSet) sure.clone(); return "(" + c + " => " + some(a, deep - 1) + ")"; }
    int v = r.nextInt(n); BitSet a = (BitSet) sure.clone(); a.set(v); String x = "(LET e" + (++names) + " == " + any(v) + " IN Give(" + name[v] + ", e" + names + ") /\\ " + some(a, deep - 1) + ")"; sure.or(a); return x;
  }
  static int names;
  static String some(BitSet sure, int deep) { int k = 1 + r.nextInt(2); List<String> l = new ArrayList<>(); for (int i = 0; i < k; i++) l.add(r.nextInt(5) == 0 && !sure.isEmpty() ? test(sure, 1) : part(sure, deep)); return l.size() == 1 ? l.get(0) : "(" + String.join(" /\\ ", l) + ")"; }

  public static void main(String[] a) throws Exception {
    Path dir = Files.createDirectories(Path.of(a[0])); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]);
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); r.nextInt(); names = 0; n = 7 + r.nextInt(6); most = 3000; name = new String[n]; all = new String[n][]; for (int i = 0; i < n; i++) { name[i] = "v" + i; all[i] = KINDS[r.nextInt(KINDS.length)]; } goal = new String[n]; for (int i = 0; i < n; i++) goal[i] = all[i][r.nextInt(all[i].length)];
      String mod = "W" + seed + "_" + k; BitSet sure = new BitSet(); List<String> l = new ArrayList<>(); for (int i = 2 + r.nextInt(4); i > 0; i--) { l.add(part(sure, 1 + r.nextInt(3))); if (r.nextInt(4) == 0) l.add(test(sure, 1)); }
      // Whatever has no value on every way gets one now. In a random order, so that the places where ways meet are followed by all kinds of steps.
      List<Integer> rest = new ArrayList<>(); for (int i = 0; i < n; i++) if (!sure.get(i)) rest.add(i); Collections.shuffle(rest, r); for (int v : rest) { l.add(give(v, sure)); if (r.nextInt(5) == 0) l.add(test(sure, 1)); }
      String vars = String.join(", ", name); StringBuilder b = new StringBuilder("---- MODULE " + mod + " ----\nEXTENDS Integers, Sequences, FiniteSets\nCONSTANTS p1, p2\nVARIABLES " + vars + "\nvars == <<" + vars + ">>\nGive(x, y) == x = y\nInit ==\n");
      for (String s : l) b.append("  /\\ ").append(s).append('\n'); b.append("Next == ").append(r.nextInt(3) == 0 ? "UNCHANGED vars\n" : "FALSE /\\ UNCHANGED vars\n");
      StringBuilder g = new StringBuilder("CONSTANTS p1 = p1\np2 = p2\nINIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n"); BitSet every = new BitSet(); every.set(0, n);
      if (r.nextInt(3) == 0) { b.append("Inv == ").append(r.nextInt(4) == 0 ? test(every, 2) : "(" + test(every, 2) + ") \\/ TRUE").append('\n'); g.append("INVARIANT Inv\n"); }
      if (r.nextInt(3) == 0) { b.append("Con == ").append(test(every, 1)).append('\n'); g.append("CONSTRAINT Con\n"); }
      Files.writeString(dir.resolve(mod + ".tla"), b + "====\n"); Files.writeString(dir.resolve(mod + ".cfg"), g.toString());
    }
  }
}
