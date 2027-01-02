import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Writes random Java programs that are full of side effects, to compare what the JVM makes of them with what the translator makes of them:
 * `java Programs.java DIR COUNT SEED`; `Translated.java` does the rest. DIR gets the classes R0, R1, ... and T, whose `main` runs them all and prints a line for each,
 * or everything that happens in those whose numbers it gets.
 */
public class Programs {
  static Random random;
  static int r(int n) { return random.nextInt(n); }
  static boolean p(int percent) { return r(100) < percent; }
  @SafeVarargs static <X> X pick(X... a) { return a[r(a.length)]; }

  record Var(String name, String type, boolean fin) {}
  record Meth(String name, boolean isStatic, String ret, List<String> params) {}

  static final String[] SMALL = {"int", "int", "int", "short", "byte", "char"}, WHOLE = {"int", "int", "long", "short", "byte", "char"}, NUM = {"int", "int", "long", "short", "byte", "char", "float", "double"};
  static final String[] ARRAYS = {"int[]", "long[]", "byte[]", "char[]", "short[]", "boolean[]", "double[]", "String[]", "P[]", "Object[]"};
  static final String[] TYPES = {"int", "int", "int", "long", "long", "short", "byte", "char", "float", "double", "boolean", "String", "String", "Object", "P", "P", "E", "I", "Integer", "int[]", "int[]", "long[]", "byte[]", "char[]", "short[]", "boolean[]", "double[]", "String[]", "P[]", "Object[]"};
  /** Every type of a field once. */
  static final String[] FIELDS = {"int", "long", "short", "byte", "char", "float", "double", "boolean", "String", "Object", "P", "E", "I", "Integer", "int[]", "long[]", "byte[]", "char[]", "short[]", "boolean[]", "double[]", "String[]", "P[]", "Object[]"};
  static final Map<String, String> INP = Map.of("a", "int", "b", "long", "c", "String", "d", "P", "e", "int[]", "g", "byte", "h", "double", "k", "char");

  static String code(String t) { return t.replace("[]", "s"); }

  // ---------------------------------------------------------------- one program

  final String name;
  final StringBuilder out = new StringBuilder();
  final List<Meth> meths = new ArrayList<>();
  final List<String> starters = new ArrayList<>();
  final Set<Integer> ifaces = new HashSet<>();
  List<Var> vars = new ArrayList<>();
  int ids, at, ind;
  boolean isStatic, inner;
  final Deque<String> loops = new ArrayDeque<>();
  String ret;
  Programs(String name) { this.name = name; }

  void line(String s) { out.append("  ".repeat(ind)).append(s).append('\n'); }
  String fresh(String b) { return b + ids++; }

  // ---------------------------------------------------------------- expressions

  String literal(String t) {
    switch (t) {
      case "int": return pick("0", "1", "2", "3", "7", "(-1)", "(-5)", "100", "65536", "Integer.MAX_VALUE", "Integer.MIN_VALUE", "0x7fff", "300");
      case "long": return pick("0L", "1L", "(-1L)", "5L", "4294967296L", "Long.MAX_VALUE", "Long.MIN_VALUE", "(-3L)");
      case "short": return "((short) " + pick("0", "1", "-1", "32767", "-32768", "300") + ")";
      case "byte": return "((byte) " + pick("0", "1", "-1", "127", "-128", "5") + ")";
      case "char": return pick("'a'", "'Z'", "'0'", "'\\n'", "'\\0'", "'\\uffff'", "((char) 65)");
      case "float": return pick("0f", "1.5f", "(-0.0f)", "Float.NaN", "1e30f", "Float.MIN_VALUE", "(-2.75f)", "16777217f", "Float.POSITIVE_INFINITY");
      case "double": return pick("0.0", "1.0", "(-0.0)", "2.5", "1e300", "Double.NaN", "Double.NEGATIVE_INFINITY", "(-1e-9)", "4294967297.75", "0.1");
      case "boolean": return pick("true", "false");
      case "String": return pick("\"\"", "\"a\"", "\"Aa\"", "\"BB\"", "\"xyz\"", "((String) null)", "\"\\u00e9\\n\"");
      case "Object": return pick("((Object) null)", "((Object) \"obj\")", "((Object) 5)", "((Object) 'c')", "((Object) 7L)", "((Object) 1.5)");
      case "Integer": return pick("Integer.valueOf(5)", "Integer.valueOf(127)", "Integer.valueOf(1000)", "((Integer) null)");
      case "P": return pick("((P) null)", "new P(1, \"p\")", "new Q(2, \"q\", 3L)");
      case "E": return pick("E.A", "E.B", "E.C");
      case "I": return pick("((I) (x0, y0) -> x0 + 1)", "new P(3, \"i\")", "((I) null)");
      default: {
        String e = t.substring(0, t.length() - 2);
        if (p(20)) return "new " + e + "[" + pick("0", "1", "2", "4") + "]";
        return "new " + t + " {" + literal(e) + ", " + literal(e) + (p(50) ? ", " + literal(e) : "") + "}";
      }
    }
  }

  List<Var> of(String t, boolean write) { List<Var> l = new ArrayList<>(); for (Var v : vars) if (v.type.equals(t) && !(write && v.fin)) l.add(v); return l; }

  /** Something of this type that can be assigned to. */
  String place(String t, int d) {
    for (int i = 0; i < 6; i++) switch (r(6)) {
      case 0: case 1: { List<Var> l = of(t, true); if (!l.isEmpty()) return l.get(r(l.size())).name; break; }
      case 2: if (!isStatic) return (p(30) ? inner ? name + ".this." : "this." : "") + "f_" + code(t) + r(2); break;
      case 3: return "s_" + code(t) + r(2);
      case 4: for (Map.Entry<String, String> f : new TreeMap<>(INP).entrySet()) if (f.getValue().equals(t)) return obj(d) + "." + f.getKey(); break;
      default: if (Arrays.asList(ARRAYS).contains(t + "[]")) return arr(t + "[]", d) + "[" + index(d) + "]";
    }
    return "s_" + code(t) + r(2);
  }
  String index(int d) { return p(40) ? "" + r(2) : p(80) ? "(" + e("int", d - 1) + " & 1)" : e(pick(SMALL), d - 1); }
  /** An object that is seldom null. */
  String obj(int d) { return p(d > 0 ? 25 : 0) ? "T.t(" + e("P", d - 1) + ")" : p(85) ? "p()" : paren(e("P", d - 1)); }
  String arr(String t, int d) { return p(70) ? "s_" + code(t) + r(2) : paren(e(t, d - 1)); }
  static String paren(String s) { return "(" + s + ")"; }
  /** A value to keep. Strings are cut, so that they cannot double again and again. */
  /** Something that goes into a text. An array has its hash code in there, which is longer or shorter in another Java, and the length of a text counts: `T.o` gives something else for it, and it still is an Object for the compiler. */
  String said(String t, int d) { return t.equals("Object") ? "T.o(" + e(t, d) + ")" : e(t, d); }
  String kept(String t, int d) { String x = e(t, d); return !t.equals("String") || x.matches("[\\w.]+|\"[^\"]*\"|\\(\\(String\\) null\\)") ? x : "T.c(" + x + ")"; }

  static final String[] OPS = {"+", "-", "*", "&", "|", "^", "+", "-", "*", "/", "%"}, SHIFTS = {"<<", ">>", ">>>"}, CMP = {"<", "<=", ">", ">=", "==", "!="};

  String e(String t, int d) {
    if (d <= 0) { List<Var> l = of(t, false); return !l.isEmpty() && p(60) ? l.get(r(l.size())).name : p(40) ? place(t, 0) : literal(t); }
    switch (r(16)) {
      case 0: return literal(t);
      case 1: return "(" + e("boolean", d - 1) + " ? " + e(t, d - 1) + " : " + e(t, d - 1) + ")";
      case 2: case 3: return "(" + place(t, d - 1) + " = " + kept(t, d - 1) + ")";
      case 4: { String c = call(t, d); if (c != null) return c; break; }
      case 5: case 6: return "T.t(" + e(t, d - 1) + ")";
      case 7: return place(t, d);
      case 8: { List<Var> l = of(t, false); if (!l.isEmpty()) return l.get(r(l.size())).name; break; }
      default:
    }
    return own(t, d - 1);
  }

  String call(String t, int d) {
    List<Meth> l = new ArrayList<>();
    for (int i = at + 1; i < meths.size(); i++) if (meths.get(i).ret.equals(t) && (!isStatic || meths.get(i).isStatic)) l.add(meths.get(i));
    if (l.isEmpty()) return null;
    Meth m = l.get(r(l.size()));
    StringBuilder b = new StringBuilder(m.name).append('(');
    for (int i = 0; i < m.params.size(); i++) b.append(i > 0 ? ", " : "").append(e(m.params.get(i), d - 1));
    return b.append(')').toString();
  }

  String own(String t, int d) {
    switch (t) {
      case "int": case "long": {
        boolean lg = t.equals("long");
        switch (r(12)) {
          case 0: case 1: case 2: { String a = lg ? "long" : pick(SMALL), b = pick(lg ? WHOLE : SMALL); boolean s = lg && p(50); return "(" + e(s ? b : a, d) + " " + pick(OPS) + " " + e(s ? a : b, d) + ")"; }
          case 3: return "(" + e(lg ? "long" : pick(SMALL), d) + " " + pick(SHIFTS) + " " + e(pick(WHOLE), d) + ")";
          case 4: return "(" + pick("-", "~", "+") + paren(e(lg ? "long" : pick(SMALL), d)) + ")";
          case 5: return "((" + t + ") " + paren(e(pick(NUM), d)) + ")";
          case 6: return "(" + place(t, d) + pick("++", "--") + ")";
          case 7: return "(" + pick("++", "--") + place(t, d) + ")";
          case 8: return "(" + place(t, d) + " " + pick(OPS) + "= " + e(pick(p(80) ? WHOLE : NUM).replace("float", "int").replace("double", "int"), d) + ")";
          case 9: return lg ? "(" + place(t, d) + " " + pick("+", "-", "*") + "= " + e(pick(NUM), d) + ")" : arr(pick(ARRAYS), d) + ".length";
          case 10: return lg ? "(" + place(t, d) + " " + pick(SHIFTS) + "= " + e(pick(WHOLE), d) + ")" : pick(paren(e("String", d)) + ".length()", "((int) " + e("Integer", d) + ")", "((int) (Integer) " + e("Object", d) + ")", e("E", d) + ".ordinal()", "(" + e("boolean", d) + " ? " + e("byte", d) + " : " + e("char", d) + ")", "T.sum(" + e("int", d) + ", " + e("int", d) + ", " + e("int", d) + ")");
          default: return lg ? obj(d) + ".g(" + e("long", d) + ")" : pick(obj(d) + ".f(" + e("int", d) + ", " + e("String", d) + ")", paren(e("I", d)) + ".f(" + e("int", d) + ", " + e("String", d) + ")", "p().add(" + e("int", d) + ").a", "p().new N(" + e("int", d) + ").get(" + e("int", d) + ")");
        }
      }
      case "short": case "byte": case "char":
        switch (r(6)) {
          case 0: return "(" + place(t, d) + pick("++", "--") + ")";
          case 1: return "(" + pick("++", "--") + place(t, d) + ")";
          case 2: return "(" + place(t, d) + " " + pick("+", "-", "*", "&", "|", "^", "/", "%", "<<", ">>", ">>>") + "= " + e(pick(WHOLE), d) + ")";
          case 3: return t.equals("char") ? paren(e("String", d)) + ".charAt(" + index(d) + ")" : "(" + place(t, d) + " += " + e(pick("double", "float", "long"), d) + ")";
          default: return "((" + t + ") " + paren(e(pick(NUM), d)) + ")";
        }
      case "float": case "double":
        switch (r(5)) {
          case 0: return "(" + place(t, d) + pick("++", "--") + ")";
          case 1: return "(" + place(t, d) + " " + pick("+", "-", "*", "/", "%") + "= " + e(pick(NUM), d) + ")";
          case 2: return "((" + t + ") " + paren(e(pick(NUM), d)) + ")";
          default: { boolean s = p(50); String o = t.equals("float") ? pick("int", "long", "float", "char") : pick(NUM); return "(" + e(s ? t : o, d) + " " + pick("+", "-", "*", "/", "%") + " " + e(s ? o : t, d) + ")"; }
        }
      case "boolean":
        switch (r(9)) {
          case 0: return "(" + e("boolean", d) + " " + pick("&&", "||") + " " + e("boolean", d) + ")";
          case 1: return "(" + e("boolean", d) + " " + pick("&", "|", "^", "==", "!=") + " " + e("boolean", d) + ")";
          case 2: return "(!" + e("boolean", d) + ")";
          case 3: return "(" + e("Object", d) + " instanceof " + pick("String", "Integer", "P", "Q", "I", "int[]", "Object[]", "P[]", "Comparable", "Number") + ")";
          case 4: { String o = pick("P", "String", "Object", "E", "Integer", "int[]"); return "(" + e(o, d) + " " + pick("==", "!=") + " " + (p(25) ? "null" : e(o, d)) + ")"; }
          case 5: return "(" + place("boolean", d) + " " + pick("&", "|", "^") + "= " + e("boolean", d) + ")";
          case 6: return "java.util.Objects.equals(" + e("Object", d) + ", " + e("Object", d) + ")";
          default: return "(" + e(pick(NUM), d) + " " + pick(CMP) + " " + e(pick(NUM), d) + ")";
        }
      case "String":
        switch (r(8)) {
          case 0: { String o = pick(TYPES1); return "(" + place("String", d) + " += " + (o.equals("String") ? "T.c(" + e(o, d) + ")" : said(o, d)) + ")"; }
          case 1: return "String.valueOf(" + said(pick("int", "long", "char", "boolean", "double", "float", "Object"), d) + ")";
          case 2: return paren(e("String", d)) + ".substring(" + index(d) + ")";
          case 3: return pick("((String) " + e("Object", d) + ")", e("E", d) + ".name()", "p().text(" + e("int", d) + ", " + said("Object", d) + ")", "T.join(" + e("int", d) + ", " + e("String", d) + ", " + e("String", d) + ")", "T.join(" + e("int", d) + ")");
          case 4: return "(" + said(pick(TYPES1), d) + " + " + e("String", d) + " + " + said(pick(TYPES1), d) + " + " + said(pick(TYPES1), d) + ")";
          case 5: return "(" + e("char", d) + " + " + e("int", d) + " + " + e("String", d) + " + " + e("char", d) + " + " + e("int", d) + ")";
          default: return p(50) ? "(" + e("String", d) + " + " + said(pick(TYPES1), d) + ")" : "(" + said(pick(TYPES1), d) + " + " + e("String", d) + ")";
        }
      case "Object": { String o = pick("int", "long", "char", "byte", "short", "boolean", "double", "float", "String", "P", "E", "Integer", "int[]", "String[]", "P[]", "I");
        // Not a lambda: the name of its class is longer in one Java than in another, and the length of a text with it counts.
        return "((Object) " + (o.equals("I") ? pick("p()", "new P(3, \"i\")", "T.t(new Q(" + e("int", d) + ", \"j\", 2L))") : paren(kept(o, d))) + ")"; }
      case "Integer":
        switch (r(4)) {
          case 0: return "Integer.valueOf(" + e("int", d) + ")";
          case 1: return "((Integer) " + e("Object", d) + ")";
          case 2: return "(" + place("Integer", d) + pick("++", "--") + ")";
          default: return "(" + place("Integer", d) + " " + pick("+", "-", "*", "/") + "= " + e("int", d) + ")";
        }
      case "P":
        switch (r(7)) {
          case 0: case 1: return "new P(" + e("int", d) + ", " + e("String", d) + ")";
          case 2: case 3: return "new Q(" + e("int", d) + ", " + e("String", d) + ", " + e("long", d) + ")";
          case 4: return "((" + pick("P", "Q") + ") " + e("Object", d) + ")";
          case 5: return obj(d) + ".self()";
          default: return obj(d) + ".add(" + e("int", d) + ")";
        }
      case "E": return p(30) ? "E.values()[" + index(d) + "]" : p(20) ? "E.valueOf(" + pick("\"A\"", "\"B\"", e("String", d)) + ")" : literal("E");
      case "I": {
        List<Var> old = vars;
        vars = new ArrayList<>();
        for (Var v : old) if (v.fin) vars.add(v);
        String x = fresh("x"), y = fresh("y"), s;
        vars.add(new Var(x, "int", false)); vars.add(new Var(y, "String", false));
        int q = at;
        switch (r(4)) {
          case 0: case 1: s = "((I) (" + x + ", " + y + ") -> " + e("int", d) + ")"; break;
          case 2: { List<Var> in = vars; vars = new ArrayList<>(in); vars.remove(vars.size() - 1); vars.remove(vars.size() - 1); s = pick("((I) p()::f)", "((I) T::two)", "((I) T.t(" + e("P", 0) + ")::f)"); vars = in; break; }
          default: {
            boolean k = inner;
            inner = true;
            String body = e("int", d);
            vars.remove(vars.size() - 1); vars.remove(vars.size() - 1);
            s = "new I() { int z = " + e("int", d) + "; public int f(int " + x + ", String " + y + ") { return z++ + " + body + "; } }";
            inner = k;
          }
        }
        vars = old;
        at = q;
        return s;
      }
      default: {
        String el = t.substring(0, t.length() - 2);
        switch (r(5)) {
          case 0: return "new " + el + "[" + pick("1", "2", "3", "(" + e("int", d) + " & 3)", e(pick(SMALL), d) + " % 5") + "]";
          case 1: return paren(e(t, d)) + ".clone()";
          case 2: if (t.equals("Object[]")) return pick("((Object[]) " + e("String[]", d) + ")", "((Object[]) " + e("P[]", d) + ")", "((Object[]) " + e("Object", d) + ")");
          default: { StringBuilder b = new StringBuilder("new " + t + " {"); int n = r(4); for (int i = 0; i < n; i++) b.append(i > 0 ? ", " : "").append(kept(el, d)); return b.append("}").toString(); }
        }
      }
    }
  }
  static final String[] TYPES1 = {"int", "long", "short", "byte", "char", "float", "double", "boolean", "String", "Object", "P", "E", "Integer"};

  // ---------------------------------------------------------------- statements

  void block(int d, int n) {
    int keep = vars.size();
    ind++;
    for (int i = 0; i < n; i++) statement(d);
    ind--;
    while (vars.size() > keep) vars.remove(vars.size() - 1);
  }

  void jump() {
    String l = loops.isEmpty() ? null : new ArrayList<>(loops).get(r(loops.size()));
    String j = l == null || p(30) ? p(50) ? "return " + e(ret, 1) + ";" : "throw new " + pick("X1(" + e("String", 1) + ")", "X2(" + e("String", 1) + ")", "IllegalStateException(" + e("String", 1) + ")") + ";"
        : p(30) && !loops.peek().startsWith("B") ? pick("break;", "continue;") : l.startsWith("B") ? "break " + l + ";" : pick("break ", "continue ") + l + ";";
    line("if (" + e("boolean", 2) + ") " + (p(30) ? "{ T.t(" + e("int", 1) + "); " + j + " }" : j));
  }

  void statement(int d) {
    int k = r(d > 0 ? 26 : 9);
    switch (k) {
      case 0: case 1: case 2: { String t = pick(TYPES), v = fresh("v"); boolean f = p(35); line((f ? "final " : "") + t + " " + v + " = " + kept(t, 3) + ";"); vars.add(new Var(v, t, f)); return; }
      case 3: case 4: { String t = pick(TYPES); line(place(t, 2) + " = " + kept(t, 3) + ";"); return; }
      case 5: { String t = pick("int", "long", "short", "byte", "char", "double", "float"); line(p(50) ? place(t, 2) + pick("++", "--") + ";" : place(t, 2) + " " + pick("+", "-", "*", "/", "%") + "= " + e(pick(NUM), 2) + ";"); return; }
      case 6: line("T.t(" + e(pick(TYPES), 3) + ");"); return;
      case 7: line(p(50) ? place("String", 2) + " += " + (p(20) ? "T.c(" + e("String", 2) + ")" : said(pick("int", "Object", "char", "P", "double"), 2)) + ";" : "new P(" + e("int", 2) + ", " + e("String", 2) + ");"); return;
      case 8: jump(); return;
      case 9: case 10: case 11:
        line("if (" + e("boolean", 3) + ") {");
        block(d - 1, 1 + r(3));
        if (p(50)) { line("} else " + (p(30) ? "if (" + e("boolean", 2) + ") " : "") + "{"); block(d - 1, 1 + r(2)); }
        line("}");
        return;
      case 12: case 13: case 14: case 15: {
        String l = fresh("L"), i = fresh("i"), n = "" + (1 + r(4));
        boolean lab = p(50);
        loops.push(lab ? l : "K" + l);
        String label = l + ": ";
        vars.add(new Var(i, "int", false));
        int kind = r(4);
        String c = i + " < " + n + (p(40) ? " && " + e("boolean", 2) : "");
        loops.pop(); loops.push(l);
        if (kind == 0) { line(label + "for (int " + i + " = 0; T.go() && " + c + "; " + i + "++" + (p(30) ? ", T.t(" + e("int", 1) + ")" : "") + ") {"); block(d - 1, 1 + r(3)); line("}"); }
        else if (kind == 1) { line("int " + i + " = 0;"); line(label + "while (T.go() && " + i + "++ < " + n + (p(40) ? " && " + e("boolean", 2) : "") + ") {"); block(d - 1, 1 + r(3)); line("}"); }
        else if (kind == 2) { line("int " + i + " = 0;"); line(label + "do {"); block(d - 1, 1 + r(3)); line("} while (T.go() && ++" + i + " < " + n + (p(40) ? " && " + e("boolean", 2) : "") + ");"); }
        else {
          vars.remove(vars.size() - 1);
          String a = pick(ARRAYS), v = fresh("v");
          line(label + "for (" + a.substring(0, a.length() - 2) + " " + v + " : " + e(a, 2) + ") {");
          vars.add(new Var(v, a.substring(0, a.length() - 2), false));
          block(d - 1, 1 + r(3));
          vars.remove(vars.size() - 1);
          line("}");
          loops.pop();
          return;
        }
        loops.pop();
        if (kind == 0) vars.remove(vars.size() - 1);
        return;
      }
      case 16: case 17: case 18: {
        boolean res = p(30);
        line("try " + (res ? "(C c" + ids + " = new C(" + e("int", 1) + ")" + (p(50) ? "; C d" + ids + " = " + pick("new C(" + e("int", 1) + ")", "null", "T.t(new C(9))") : "") + ") " : "") + "{");
        if (res) ids++;
        block(d - 1, 1 + r(3));
        String[] c = pick(new String[][] {{"RuntimeException"}, {"X2", "X1"}, {"ArithmeticException | NullPointerException"}, {"X1", "IndexOutOfBoundsException"}, {"ArithmeticException", "RuntimeException"}, {"Throwable"}, {"ClassCastException", "X1 | NullPointerException", "Exception"}, {}});
        for (String x : c) { String v = fresh("x"); line("} catch (" + x + " " + v + ") {"); ind++; line("T.log(T.text(" + v + "));"); ind--; block(d - 1, r(3)); if (p(25)) { ind++; line("if (" + e("boolean", 1) + ") throw " + v + ";"); ind--; } }
        if (c.length == 0 && !res || p(40)) { line("} finally {"); block(d - 1, 1 + r(2)); }
        line("}");
        return;
      }
      case 19: case 20: case 21: {
        String[][] kinds = {{"int", "0", "1", "2", "-1", "7", "65536", "3"}, {"char", "'a'", "'Z'", "'0'", "65", "'\\n'"}, {"byte", "0", "1", "-1", "127", "5"}, {"String", "\"\"", "\"a\"", "\"Aa\"", "\"BB\"", "\"xyz\""}, {"E", "A", "B", "C"}, {"short", "0", "1", "300"}};
        String[] w = pick(kinds);
        String l = fresh("B"), sel = e(w[0], 3);
        if (w[0].equals("int") && p(50)) sel = "(" + sel + " & 3)";
        List<String> labels = new ArrayList<>(Arrays.asList(w).subList(1, w.length));
        Collections.shuffle(labels, random);
        line(l + ": switch (" + sel + ") {");
        loops.push(l);
        int groups = 1 + r(4), dflt = p(70) ? r(groups) : -1, keep = vars.size();
        ind++;
        for (int g = 0; g < groups; g++) {
          StringBuilder b = new StringBuilder();
          if (g == dflt) b.append("default: ");
          for (int i = 1 + r(2); i > 0 && !labels.isEmpty(); i--) b.append("case ").append(labels.remove(0)).append(": ");
          if (b.length() == 0) continue;
          line(b.toString());
          line("{");
          block(d - 1, r(3));
          line("}");
          if (p(60)) { ind++; line("break;"); ind--; }
        }
        ind--;
        while (vars.size() > keep) vars.remove(vars.size() - 1);
        loops.pop();
        line("}");
        return;
      }
      case 22: line("synchronized (" + pick("T.LOCK", "T.t(p())", e("Object", 1)) + ") {"); block(d - 1, 1 + r(2)); line("}"); return;
      case 23: {
        String l = fresh("B");
        line(l + ": {");
        loops.push(l);
        block(d - 1, 1 + r(3));
        loops.pop();
        line("}");
        return;
      }
      case 24: {
        // A class in the method, with variables of the method.
        String c = fresh("Local"), v = fresh("v");
        List<Var> old = vars;
        vars = new ArrayList<>();
        for (Var x : old) if (x.fin) vars.add(x);
        boolean k0 = inner;
        inner = true;
        line("class " + c + " extends P {");
        ind++;
        line("int w = " + e("int", 2) + ";");
        line(c + "(int z) { super(z, " + "\"" + c + "\"); T.t(w += z); }");
        line("@Override public int f(int x, String y) { return w++ + " + e("int", 2) + "; }");
        ind--;
        line("}");
        vars = old;
        inner = k0;
        line("P " + v + " = new " + c + "(" + e("int", 2) + ");");
        vars.add(new Var(v, "P", false));
        return;
      }
      default: line("{"); block(d - 1, 1 + r(3)); line("}");
    }
  }

  // ---------------------------------------------------------------- the classes

  /** Classes whose static initializers look at each other. */
  void starter(int n, int all) {
    // Every third one is an interface.
    boolean iface = n % 3 == 1 && p(60);
    int up = n > 0 ? r(n) : 0;
    String c = "Z" + n, sup = n > 0 && p(50) ? (ifaces.contains(up) ? " implements Z" : " extends Z") + up : "";
    if (iface) ifaces.add(n);
    line((iface ? "interface " : "static class ") + c + (iface ? "" : sup) + " {");
    ind++;
    String own = "";
    for (int i = 0; i < 5; i++) {
      String t = pick("int", "long", "String", "Object", "boolean", "Integer", "char"), v = "z" + i;
      String other = "Z" + r(all), x;
      switch (r(7)) {
        case 0: x = t.equals("String") || t.equals("Object") || t.equals("Integer") ? "null" : literal(t); break;
        case 1: x = iface ? literal(t) : null; break;
        case 2: x = literal(t); break;
        case 3: x = "T.t(" + literal(t) + ")"; break;
        case 4: x = t.equals("int") ? "T.t(" + other + ".peek() + 1)" : "T.t(" + literal(t) + ")"; break;
        case 5: x = t.equals("Object") && !iface ? "new " + c + "().toString()" : literal(t); break;
        default: x = t.equals("String") ? "T.t(\"" + c + "\" + " + other + ".peek())" : literal(t);
      }
      line((iface ? "" : p(30) && x != null ? "static final " : p(20) ? "static volatile " : "static ") + t + " " + v + (x == null ? "" : " = " + x) + ";");
      own += " + \" \" + " + v;
      if (!iface && p(25)) { line("static { T.log(\"" + c + "." + i + "\"" + own + "); " + (p(30) ? "if (" + other + ".peek() == " + r(3) + ") T.t(1 / T.zero()); " : "") + "}"); }
    }
    line("static int peek() { T.log(\"peek " + c + "\"" + own + "); return " + (1 + r(3)) + "; }");
    if (!iface) {
      line("int here = T.t(" + r(9) + ");");
      line("{ T.log(\"" + c + " made \" + here); }");
      line("public String toString() { return \"" + c + "\" + here; }");
    } else line("default void hi() { T.log(\"hi\"); }");
    ind--;
    line("}");
    starters.add(c);
  }

  String text() {
    line("/** Made by Programs.java. */");
    line("public class " + name + " {");
    ind++;
    line("enum E { A, B, C { @Override int more() { return 7; } }; int more() { return ordinal(); } }");
    line("interface I { int f(int x, String y); default long g(long x) { return T.t(x + f((int) x, \"g\")); } }");
    line("static class X1 extends RuntimeException { X1(String m) { super(m); T.log(\"X1 \" + m); } }");
    line("static class X2 extends X1 { X2(String m) { super(m + \"2\"); } }");
    line("static class C implements AutoCloseable { int n; C(int n) { this.n = n; T.t(n); } public void close() { T.log(\"close \" + n); if ((n & 3) == 3) throw new X1(\"close\" + n); } public String toString() { return \"C\" + n; } }");
    line("static class P implements I {");
    ind++;
    line("int a = T.t(4); long b; String c; P d; int[] e = {1, 2, 3}; byte g = 3; double h = 0.5; char k = 'k'; final int fixed = 11;");
    line("P(int a, String c) { this.a += a; this.c = T.c(c); first(); }");
    line("void first() { T.log(\"P \" + a + c + fixed); }");
    isStatic = false;
    at = 1000;
    vars.add(new Var("x", "int", false)); vars.add(new Var("y", "String", false));
    line("public int f(int x, String y) { return T.t(a++ + x * 2) + (y == null ? 0 : y.length()); }");
    vars.clear();
    line("P self() { return T.t(this); }");
    line("P add(int n) { a += n; b -= a; return this; }");
    line("String text(int n, Object o) { return c + n + o + a; }");
    line("class N { int m; N(int m) { this.m = m + a++; } int get(int z) { return m += z * a; } }");
    line("public String toString() { return \"P(\" + a + \",\" + b + \",\" + c + \",\" + (d != null) + \",\" + java.util.Arrays.toString(e) + \",\" + g + \",\" + h + \",\" + (int) k + \")\"; }");
    ind--;
    line("}");
    line("static class Q extends P {");
    ind++;
    line("long q = T.t(5L); final int late = T.t(6); final String text = \"const\"; int[] r = {late};");
    line("Q(int a, String c, long q) { super(a, c); this.q -= q; T.log(\"Q \" + this.q + late); }");
    line("@Override void first() { T.log(\"Q \" + a + q + late + text + (r == null) + fixed); super.first(); }");
    line("@Override public int f(int x, String y) { return super.f(x + 1, y + \"q\") - 1; }");
    line("@Override Q self() { q++; return this; }");
    ind--;
    line("}");
    isStatic = true;
    int z = 2 + r(4);
    for (int i = 0; i < z; i++) starter(i, z);
    for (String t : FIELDS) for (int i = 0; i < 2; i++) line((p(15) ? "static volatile " : "static ") + t + " s_" + code(t) + i + (t.endsWith("[]") ? " = " + "new " + t + " {" + literal(t.substring(0, t.length() - 2)) + ", " + literal(t.substring(0, t.length() - 2)) + "}" : p(60) ? " = " + literal(t) : "") + ";");
    for (String t : FIELDS) for (int i = 0; i < 2; i++) line((p(15) ? "volatile " : "") + t + " f_" + code(t) + i + (p(50) ? " = " + literal(t) : "") + ";");
    line("static P it = new P(1, \"it\");");
    line("static P p() { T.log(\"p\"); return it; }");
    int n = 8 + r(5);
    for (int i = 0; i < n; i++) {
      List<String> ps = new ArrayList<>();
      for (int k = r(5); k > 0; k--) ps.add(pick(TYPES));
      meths.add(new Meth("m" + i, p(40), pick(TYPES), ps));
    }
    for (int i = 0; i < n; i++) {
      Meth m = meths.get(i);
      at = i; isStatic = m.isStatic; ret = m.ret; vars = new ArrayList<>(); loops.clear();
      StringBuilder ps = new StringBuilder();
      for (String t : m.params) { String v = fresh("a"); boolean f = p(30); ps.append(ps.length() > 0 ? ", " : "").append(f ? "final " : "").append(t).append(' ').append(v); vars.add(new Var(v, t, f)); }
      line((m.isStatic ? "static " : "") + (p(10) ? "synchronized " : "") + m.ret + " " + m.name + "(" + ps + ") {");
      ind++;
      line("if (!T.go()) return " + literal(m.ret) + ";");
      ind--;
      ind++;
      for (int k = 3 + r(5); k > 0; k--) statement(3);
      line("return " + e(m.ret, 3) + ";");
      ind--;
      line("}");
    }
    line("String state() {");
    ind++;
    line("StringBuilder b = new StringBuilder();");
    for (String t : FIELDS) for (int i = 0; i < 2; i++) { line("T.put(b, f_" + code(t) + i + ");"); line("T.put(b, s_" + code(t) + i + ");"); }
    line("return b.append(it).toString();");
    ind--;
    line("}");
    line("static void run() {");
    ind++;
    for (String c : starters) line("try { T.fuel = 50; T.log(\"" + c + " \" + " + c + ".peek()); } catch (Throwable t) { T.log(T.text(t)); }");
    line(name + " r = null;");
    line("try { T.fuel = 50; r = new " + name + "(); } catch (Throwable t) { T.log(T.text(t)); }");
    line("if (r == null) return;");
    at = 1000; isStatic = true; vars = new ArrayList<>();
    for (int k = 0; k < 2; k++) for (Meth m : meths) {
      StringBuilder as = new StringBuilder();
      for (String t : m.params) as.append(as.length() > 0 ? ", " : "").append(literal(t));
      line("try { T.fuel = 300; T.t(" + (m.isStatic ? "" : "r.") + m.name + "(" + as + ")); } catch (Throwable t) { T.log(T.text(t)); }");
      line("T.log(r.state());");
    }
    ind--;
    line("}");
    ind--;
    line("}");
    return out.toString();
  }

  static final String T = """
      import java.util.*;

      /** What the programs do is written down here. */
      public class T {
        static final Object LOCK = new Object();
        static int fuel, n, zero;
        static long h;
        static boolean show;
        static void log(String s) { n++; s = s.replaceAll("@[0-9a-f]+", "@").replaceAll("Lambda[/$0-9a-fx]*", "Lambda"); h = h * 1000003 + s.hashCode(); if (show) System.out.println(s.replace("\\n", "\\\\n")); }
        static boolean go() { return --fuel > 0; }
        static int zero() { return zero; }
        /** The hash code of an object can be longer or shorter in a text, and then the cut is at another place. */ static String c(String s) { if (s != null) s = s.replaceAll("@[0-9a-f]+", "@"); return s == null || s.length() < 30 ? s : s.substring(0, 30); }
        static Object o(Object v) { return v != null && v.getClass().isArray() ? "array" : v; }
        static int two(int x, String y) { return t(x * 2 - (y == null ? 1 : y.length())); }
        static int sum(int... a) { int s = 0; for (int x : a) s = s * 31 + x; return s; }
        static String join(int n, String... s) { return n + Arrays.toString(s); }
        static int t(int v) { log("int " + v); return v; }
        static long t(long v) { log("long " + v); return v; }
        static short t(short v) { log("short " + v); return v; }
        static byte t(byte v) { log("byte " + v); return v; }
        static char t(char v) { log("char " + (int) v); return v; }
        static float t(float v) { log("float " + v); return v; }
        static double t(double v) { log("double " + v); return v; }
        static boolean t(boolean v) { log("boolean " + v); return v; }
        static <X> X t(X v) { log(name(v)); return v; }
        static String name(Object v) {
          if (v == null) return "null";
          if (v instanceof int[]) return Arrays.toString((int[]) v);
          if (v instanceof long[]) return Arrays.toString((long[]) v);
          if (v instanceof short[]) return Arrays.toString((short[]) v);
          if (v instanceof byte[]) return Arrays.toString((byte[]) v);
          if (v instanceof char[]) { StringBuilder b = new StringBuilder(); for (char c : (char[]) v) b.append((int) c).append(' '); return b.toString(); }
          if (v instanceof boolean[]) return Arrays.toString((boolean[]) v);
          if (v instanceof double[]) return Arrays.toString((double[]) v);
          if (v instanceof Object[]) { StringBuilder b = new StringBuilder(v.getClass().getComponentType().getSimpleName()); for (Object o : (Object[]) v) b.append(' ').append(o instanceof Object[] ? "[" : name(o)); return b.toString(); }
          String c = v.getClass().getName();
          return v instanceof String || v instanceof Number || v instanceof Character || v instanceof Boolean || v instanceof Enum || c.endsWith("P") || c.endsWith("Q") || c.endsWith("C") || c.contains("Local") ? v.getClass().getSimpleName() + v : "object";
        }
        static void put(StringBuilder b, Object v) { b.append(name(v)).append(';'); }
        static String text(Throwable t) {
          // Java's interpreter forgets the text for `chars[i]` when the code runs for the second time.
          String c = t.getClass().getName(), m = t instanceof ClassCastException || t instanceof NullPointerException && (t.getMessage() == null || t.getMessage().startsWith("Cannot load from char array")) ? "" : t.getMessage();
          // javac writes the code of a `finally` twice, and a variable that it has added itself, as for a `switch` over strings, has another number there. The translator writes the one of the first.
          if (m != null) m = m.replaceAll("<local[0-9]+>", "<local>");
          StringBuilder b = new StringBuilder(c.substring(c.lastIndexOf('.') + 1)).append(": ").append(m);
          for (Throwable s : t.getSuppressed()) b.append(" (").append(text(s)).append(')');
          if (t.getCause() != null && t.getCause() != t) b.append(" <- ").append(text(t.getCause()));
          return b.toString();
        }
        interface Program { void run(); }
        static void one(int k, String name, Program p, Set<Integer> which) {
          n = 0; h = 0;
          if (!which.isEmpty() && !which.contains(k)) return;
          show = !which.isEmpty();
          try { p.run(); } catch (Throwable t) { log("run " + text(t)); }
          System.out.println(name + " " + n + " " + h);
        }
        public static void main(String[] a) {
          Set<Integer> w = new HashSet<>();
          for (String s : a) w.add(Integer.parseInt(s));
      """;

  /** What the random ones have seldom: code behind a loop whose body never ends, and a `finally` that always leaves, with something around it that catches: the Blood compiler once refused both. And a `finally` that jumps by itself, inside of a loop that it has to leave: once it only left that loop, and ran twice. */
  static final String ENDS = """
      public class Ends {
        static int n;
        static boolean go() { return ++n % 9 != 0; }
        static int f(int k) { if (k > 0) throw new IllegalStateException("f" + k); return k; }
        static double a(int k) { synchronized (Ends.class) { int i = 0; do { n += k; try { n++; if (true) { n += 2; throw new IllegalStateException("x" + n); } } finally { n += 5; } } while (go() && ++i < 2); } return n / 2.0; }
        static double b(int k) { int i = 0; do { n += k; try { n++; if (true) { n += 2; throw new IllegalStateException("x" + n); } } finally { n += 5; } } while (go() && ++i < 2); return n / 2.0; }
        static double c(int k) { try { int i = 0; do { n += k; if (true) throw new IllegalStateException("y" + n); } while (go() && ++i < 2); } catch (ArithmeticException e) { n = 7; } return n / 2.0; }
        static double d(int k) { synchronized (Ends.class) { if (true) throw new IllegalStateException("z" + n); } return n / 2.0; }
        static String e(int k) { String s = ""; L: { try { try { s += f(k); } catch (ArithmeticException x) { s += "A"; } finally { if (true) break L; s += "x"; } s += "y"; } catch (IllegalStateException x) { s += "I"; } s += "z"; } return s + n; }
        static String g(int k) { String s = ""; L: { try { try { s += f(k); } finally { if (true) { s += f(k - 1); break L; } } } catch (IllegalStateException x) { s += x.getMessage(); } s += "z"; } return s; }
        static int h(int k) { while (go()) { try { f(k); } finally { continue; } } return n; }
        static int i(int k) { try { try { f(k); } finally { return 7; } } catch (RuntimeException x) { return 8; } }
        /** A jump out of a loop or a `switch` inside of the `try`, and the `finally` jumps by itself: it leaves that loop as well. */
        static String j(int k) { String s = ""; L: { try { switch (k) { case 0: break; case 1: break L; default: s += "d"; } s += "t"; } finally { s += "f"; if (k > 0) break L; s += "g"; } s += "z"; } return s; }
        static String m(int k) { String s = ""; for (int i = 0; i < 3; i++) { try { for (int x = 0; x < 3; x++) { if (x == k) break; if (x == 1) continue; s += x; if (k == 2) return s + "r"; } s += "t"; } finally { s += "f"; if (i < 2) continue; s += "g"; } s += "z"; } return s; }
        static String q(int k) { String s = ""; A: for (int i = 0; i < 2; i++) { B: for (int x = 0; x < 3; x++) { try { while (true) { s += x; if (x == k) continue A; if (x == 2) break B; break; } } finally { s += "f"; if (x == 0) continue B; if (i == 1) break A; } s += "z"; } s += "y"; } return s; }
        static void run() { for (int i = 0; i < 33; i++) try { int k = i % 3; T.log("" + (i < 3 ? a(k) : i < 6 ? b(k) : i < 9 ? c(k) : i < 12 ? d(k) : i < 15 ? e(k) : i < 18 ? g(k) : i < 21 ? h(k) : i < 24 ? i(k) : i < 27 ? j(k) : i < 30 ? m(k) : q(k))); } catch (RuntimeException x) { T.log(i + " " + T.text(x) + " " + n); } }
      }
      """;

  /** A local variable that gets its value in the middle of an expression, by a call that can't collect, and behind it one that can and needs it. Whether the collector can lose it there is nothing that a run shows, so `Translated.java` asks `Roots.java`. */
  static final String AMID = """
      public class Amid {
        static Object held, other;
        static Object look(int k) { return k > 0 ? held : other; }
        static int needs(Object a, Object b) { Object[] l = {a, new Object[3], b}; held = l; return l[0] == a ? 3 : 4; }
        static int alone(int k) { Object a; a = look(k); if (a == null) return -1; return needs(a, a); }
        static int behind(int k) { Object a; if ((a = look(k)) == null) return -1; return needs(a, a); }
        static int inside(int k) { Object a; if ((a = look(k)) != null) { return needs(a, a); } return -1; }
        static int otherwise(int k) { Object a; if ((a = look(k)) == null) { return -1; } else { return needs(a, a); } }
        static int second(int k) { Object a = null; if (k == 7) { return -2; } else if ((a = look(k)) != null) { return needs(a, a); } return -1; }
        static int number(int k) { Object a; boolean b = (a = look(k)) == null; if (b) return -1; return needs(a, a); }
        static int again(int k) { Object a; boolean b = k == 3; b = (a = look(k)) == null; if (b) return -1; return needs(a, a); }
        static int two(int k) { Object a = null, b = null; if (k == 5 || (a = look(k)) == null || k > 2 && (b = look(k - 2)) == null) return -1; return needs(a, b); }
        static int loop(int k) { Object a = null; int i = k; while (i > 0 && (a = look(i)) == null) i--; return a == null ? -1 : needs(a, a); }
        static int cases(int k) { Object a; switch ((a = look(k)) == null ? 1 : k > 3 ? 2 : 3) { case 1: return -1; case 2: return needs(a, a); default: return needs(a, other); } }
        static int choice(int k) { Object a = null; Object b = k > 3 ? (a = look(k)) : null; if (b == null || a == null) return -1; return needs(a, a); }
        static int argument(Object o, int k) { int n = Math.max(k, (o = look(k)) == null ? 1 : 2); if (o == null) return n; return needs(o, o); }
        static void run() { held = "a"; for (int k = -1; k < 9; k++) T.log(alone(k) + " " + behind(k) + " " + inside(k) + " " + otherwise(k) + " " + second(k) + " " + number(k) + " " + again(k) + " " + two(k) + " " + loop(k) + " " + cases(k) + " " + choice(k) + " " + argument(null, k)); }
      }
      """;
  /** The classes that are always the same. */ static final String[] FIXED = {"Ends", "Amid"};

  public static void main(String[] a) throws IOException {
    Path dir = Paths.get(a[0]);
    int n = Integer.parseInt(a[1]);
    long seed = Long.parseLong(a[2]);
    Files.createDirectories(dir);
    StringBuilder main = new StringBuilder(T);
    for (int i = 0; i < n; i++) {
      random = new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L);
      Files.writeString(dir.resolve("R" + i + ".java"), new Programs("R" + i).text());
      main.append("    one(").append(i).append(", \"R").append(i).append("\", R").append(i).append("::run, w);\n");
    }
    String[] texts = {ENDS, AMID}; for (int i = 0; i < FIXED.length; i++) { Files.writeString(dir.resolve(FIXED[i] + ".java"), texts[i]); main.append("    one(").append(n + i).append(", \"").append(FIXED[i]).append("\", ").append(FIXED[i]).append("::run, w);\n"); }
    Files.writeString(dir.resolve("T.java"), main.append("  }\n}\n").toString());
  }
}
