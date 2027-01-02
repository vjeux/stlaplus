import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Checks that the collector finds every reference, in the code that the translator wrote. It knows nothing of how the translator decides: it reads the Blood code, and follows each
 * reference on each way through each function.
 *
 *   java [-Dwithout=1000 [-Djumps=true]] [-Dprogram=./stla] Roots.java DIR
 *
 * A reference is safe while the collector runs if it is in a word of the shadow stack that belongs to the frame, or if it can be reached from an argument (which the caller keeps)
 * through fields that never change. All others are lost when something is called that can collect, and it is a mistake if the code uses them later, or hands them to a function that
 * can collect. Objects of some classes are registered when they are made and never collected (`lasting` in gen/classes.blood); that this happens is checked too.
 *
 * `without`: takes away single words that keep something, and says whether it notices; with `jumps` only in functions that jump out of several loops at once. `program`: how much the native stack can grow before a thread looks whether it ends.
 */
public class Roots {
  // ---------------------------------------------------------------- reading the code

  static final class Fn {
    String name, ret = "()", file; int line, from, to; // tokens of the body
    List<String[]> params = new ArrayList<>();
    Tok[] toks;
    boolean runtime, cold;
    Block body;
    // What is known about it.
    boolean never, gcs, gc, tight = true; // never comes back; can collect at all; can collect and come back; returns only what can be reached from its arguments
    BitSet parts = new BitSet(); // which arguments these are
    boolean asks; // uses its arguments after a collection, so the caller has to keep them
    boolean silent, relies; // a setter that does not say that it writes into the object; writes in this way into the object that it gets first, so that one must not be old
    boolean th; // gets the thread
    final Map<Fn, int[]> calls = new ConcurrentHashMap<>(); // the functions that it calls, and the fewest words of its frame when it does: all, and those of a frame for which it looked at the end of the stacks
    int bytes; // of the native stack
    String field; Boolean isStatic; // an accessor
    public String toString() { return name; }
  }
  static final class Tok { final char kind; final String s; final int line; final boolean nl; Tok(char k, String s, int l, boolean nl) { kind = k; this.s = s; line = l; this.nl = nl; } public String toString() { return s; } }

  static Tok[] lex(String s) {
    List<Tok> r = new ArrayList<>();
    int i = 0, n = s.length(), line = 1;
    boolean nl = true;
    while (i < n) {
      char c = s.charAt(i);
      if (c == '\n') { line++; nl = true; i++; continue; }
      if (c == ' ' || c == '\t' || c == '\r') { i++; continue; }
      if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') { while (i < n && s.charAt(i) != '\n') i++; continue; }
      int j = i;
      char k;
      int at = line;
      if (Character.isLetter(c) || c == '_') { while (j < n && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) j++; k = 'a'; }
      else if (Character.isDigit(c)) {
        while (j < n && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_' || s.charAt(j) == '.' && j + 1 < n && Character.isDigit(s.charAt(j + 1)) || (s.charAt(j) == '-' || s.charAt(j) == '+') && (s.charAt(j - 1) == 'e' || s.charAt(j - 1) == 'E') && !s.startsWith("0x", i))) j++;
        k = '0';
      }
      else if (c == '"') { j++; while (s.charAt(j) != '"') { if (s.charAt(j) == '\\') j++; if (s.charAt(j) == '\n') line++; j++; } j++; k = '"'; }
      else if (c == '\'') { j++; while (s.charAt(j) != '\'') { if (s.charAt(j) == '\\') j++; j++; } j++; k = '0'; }
      else { String two = i + 1 < n ? s.substring(i, i + 2) : ""; j = Set.of("&&", "||", "==", "!=", "<=", ">=", "=>", "->", "<<", ">>", "+=", "-=", "..").contains(two) ? i + 2 : i + 1; k = '.'; }
      r.add(new Tok(k, s.substring(i, j), at, nl));
      nl = false;
      i = j;
    }
    r.add(new Tok('.', "\0", line, true));
    return r.toArray(new Tok[0]);
  }

  static final Map<String, Fn> fns = new HashMap<>();
  static final List<Fn> all = new ArrayList<>();
  static final Map<String, String> consts = new HashMap<>();
  static final java.util.Set<String> structs = new HashSet<>();

  static final class P {
    final Tok[] t; int i; final String file;
    P(Tok[] t, int i, String file) { this.t = t; this.i = i; this.file = file; }
    RuntimeException bad(String why) { return new IllegalStateException(file + ":" + t[i].line + ": " + why + " at `" + t[i].s + "`"); }
    boolean is(String s) { return t[i].s.equals(s) && t[i].kind != '"'; }
    boolean take(String s) { if (is(s)) { i++; return true; } return false; }
    void need(String s) { if (!take(s)) throw bad("expected " + s); }

    /** Skips to the bracket that closes the one here. */
    void skip() { int d = 0; do { String s = t[i].kind == '"' ? "" : t[i].s; if (s.equals("(") || s.equals("{") || s.equals("[")) d++; else if (s.equals(")") || s.equals("}") || s.equals("]")) d--; i++; } while (d > 0); }
    String type() { StringBuilder s = new StringBuilder(); int d = 0; while (true) { String x = t[i].s; if (d == 0 && (x.equals(",") || x.equals(")") || x.equals("{") || x.equals("=") || x.equals("needs") || x.equals("fails") || x.equals("from") || t[i].nl && s.length() > 0)) return s.toString(); if (x.equals("(") || x.equals("[") || x.equals("<")) d++; if (x.equals(")") || x.equals("]") || x.equals(">")) d--; if (x.equals(">>")) d -= 2; s.append(x).append(x.equals("mut") || x.equals("view") ? " " : ""); i++; } }

    void file(boolean runtime) {
      boolean cold = false;
      while (!is("\0")) {
        if (is("@")) { i += 2; if (t[i - 1].s.equals("cold")) cold = true; if (is("(")) skip(); continue; }
        if (is("pub") || is("inline")) { i++; continue; }
        if (is("struct") || is("enum")) { i++; structs.add(t[i].s); while (!is("{") && !t[i + 1].nl) i++; if (is("{")) skip(); else i++; cold = false; continue; }
        if (is("const")) { i++; String n = name(); need(":"); consts.put(n, type()); while (!t[i].nl) { if (is("{") || is("[") || is("(")) skip(); else i++; } cold = false; continue; }
        if (is("fn")) {
          Fn f = new Fn();
          f.line = t[i].line; f.file = file; f.runtime = runtime; f.cold = cold; cold = false;
          i++;
          f.name = name();
          if (is("<")) while (!is("(")) i++;
          need("(");
          while (!take(")")) {
            String n = ""; while (!is(":")) n = t[i++].s; i++;
            String ty = type();
            if (ty.equals("Th")) f.th = true;
            f.params.add(new String[] {n, ty});
            take(",");
          }
          if (take("->")) f.ret = type();
          if (take("from")) skip();
          while (is("needs") || is("fails")) { i++; skip(); }
          f.toks = t; f.from = i;
          skip();
          f.to = i;
          if (fns.put(f.name, f) != null && !runtime) System.out.println("TWICE " + f.name);
          all.add(f);
          continue;
        }
        if (is("{") || is("(") || is("[")) { skip(); continue; }
        i++;
      }
    }
    String name() { StringBuilder s = new StringBuilder(t[i++].s); while (is(".") ) { i++; s.append('.').append(t[i++].s); } return s.toString(); }

    // ---------------------------------------------------------------- statements

    Block block() { need("{"); Block b = new Block(); b.line = t[i].line; while (true) { while (take(";")) {} if (take("}")) return b; b.l.add(stm()); } }
    Node stm() {
      int line = t[i].line;
      Node n = stm0();
      n.line = line;
      if (!is(";") && !is("}") && !t[i].nl) throw bad("end of statement expected");
      return n;
    }
    Node stm0() {
      if (take("let")) {
        Let l = new Let();
        if (is("(")) throw bad("pattern");
        l.name = t[i++].s;
        if (take(":")) l.type = type();
        need("=");
        l.e = expr(false);
        return l;
      }
      if (is("if")) { Node n = iff(); return n; }
      if (take("while")) { Loop l = new Loop(); l.cond = expr(true); l.body = block(); return l; }
      if (take("loop")) { Loop l = new Loop(); l.body = block(); return l; }
      if (is("match")) return match();
      if (take("try")) { Try y = new Try(); y.body = block(); need("catch"); need("{"); y.name = t[i++].s; need("=>"); y.handler = is("{") ? block() : one(expr(false)); need("}"); return y; }
      if (take("return")) { Ret r = new Ret(); if (!is("}") && !is(";") && !t[i].nl) r.e = expr(false); return r; }
      if (take("fail")) { Fail r = new Fail(); r.e = expr(false); return r; }
      if (take("break")) return new Brk();
      if (take("continue")) return new Cont();
      if (is("{") ) { Node b = block(); return b; }
      Node e = expr(false);
      if (is("=") || is("+=") || is("-=")) { boolean plain = is("="); i++; Set s = new Set(); if (e instanceof Dot && ((Dot) e).name.equals("sp")) s.name = "th.sp"; else { if (!(e instanceof Name)) throw bad("assignment to something"); s.name = ((Name) e).s; } s.plain = plain; s.e = expr(false); return s; }
      return e;
    }
    Block one(Node e) { Block b = new Block(); b.l.add(e); return b; }
    Node iff() {
      need("if");
      If f = new If(); f.line = t[i].line;
      f.cond = expr(true);
      f.then = block();
      if (take("else")) f.els = is("if") ? one(iff()) : block();
      return f;
    }
    Node match() {
      need("match");
      Match m = new Match(); m.line = t[i].line;
      m.e = expr(true);
      need("{");
      while (!take("}")) {
        while (!is("=>")) { if (is("_")) m.dflt = true; if (is("(") || is("[")) skip(); else i++; }
        need("=>");
        m.arms.add(is("{") ? block() : one(stmOrExpr()));
        take(",");
      }
      return m;
    }
    Node stmOrExpr() { return stm0(); }

    // ---------------------------------------------------------------- expressions

    static int prec(String s) { switch (s) { case "||": return 1; case "&&": return 2; case "==": case "!=": case "<": case ">": case "<=": case ">=": return 3; case "|": return 4; case "^": return 5; case "&": return 6; case "<<": case ">>": return 7; case "+": case "-": return 8; case "*": case "/": case "%": return 9; default: return 0; } }
    /** `head`: a brace after a name begins a block, not a value. */
    Node expr(boolean head) { return bin(1, head); }
    Node bin(int min, boolean head) {
      Node a = unary(head);
      while (true) {
        int p = t[i].kind == '.' && !t[i].nl ? prec(t[i].s) : 0;
        if (p < min) return a;
        Bin b = new Bin(); b.line = t[i].line; b.op = t[i++].s; b.a = a; b.b = bin(p + 1, head);
        a = b;
      }
    }
    Node unary(boolean head) { if (is("!") || is("-") || is("~")) { i++; Un u = new Un(); u.line = t[i].line; u.e = unary(head); return u; } if (is("mut")) i++; return post(prim(head), head); }
    Node prim(boolean head) {
      int line = t[i].line;
      Node r;
      if (take("(")) { if (take(")")) { r = new Lit(); } else { r = expr(false); while (take(",")) expr(false); need(")"); r = paren(r); } }
      else if (is("{")) r = block();
      else if (is("if")) r = iff();
      else if (is("match")) r = match();
      else if (take("[")) { Call a = new Call(); a.fn = "[]"; while (!take("]")) { a.args.add(expr(false)); if (!take(",")) { need("]"); break; } } r = a; }
      else if (t[i].kind == '0' || t[i].kind == '"') { Lit l = new Lit(); l.s = t[i++].s; r = l; }
      else if (t[i].kind == 'a') {
        Name n = new Name(); n.s = t[i++].s; r = n;
        // A path: a constant or a function of a type.
        while (is(".") && t[i + 1].kind == 'a' && (n.s.equals("std") || n.s.startsWith("std.") || n.s.indexOf('.') < 0 && path(n.s))) { i++; n.s += "." + t[i++].s; }
        if (is("{") && !head && !t[i].nl && (Character.isUpperCase(n.s.charAt(0)) || structs.contains(n.s))) { i++; Make m = new Make(); m.type = n.s; while (!take("}")) { i++; need(":"); m.es.add(expr(false)); take(","); } r = m; }
        else if (is("(") && !t[i].nl) { Call k = new Call(); k.fn = n.s; args(k); r = k; }
      } else throw bad("expression");
      r.line = line;
      return r;
    }
    Node paren(Node n) { return n; }
    /** Whether a name is that of a type or module, so that what follows the dot belongs to it. */
    boolean path(String s) { return structs.contains(s) || s.equals("std") || s.startsWith("std.") || Character.isUpperCase(s.charAt(0)) && !consts.containsKey(s) && !s.startsWith("S_"); }
    void args(Call k) { need("("); while (!take(")")) { take("mut"); k.args.add(expr(false)); if (!take(",")) { need(")"); break; } } }
    Node post(Node e, boolean head) {
      while (true) {
        int line = t[i].line;
        if (is("?")) { i++; Q q = new Q(); q.e = e; q.line = line; e = q; continue; }
        if (is(".") && t[i + 1].kind == 'a') {
          i++;
          String n = t[i++].s;
          if (is("(") && !t[i].nl) { Call k = new Call(); k.self = e; k.fn = n; args(k); k.line = line; e = k; }
          else { Dot d = new Dot(); d.e = e; d.name = n; d.line = line; e = d; }
          continue;
        }
        if (is("[") && !t[i].nl) { i++; Dot d = new Dot(); d.e = e; d.name = "[]"; d.line = line; expr(false); need("]"); e = d; continue; }
        return e;
      }
    }
  }

  static class Node { int line; }
  static final class Block extends Node { final List<Node> l = new ArrayList<>(); }
  static final class Let extends Node { String name, type; Node e; }
  static final class Set extends Node { String name; boolean plain; Node e; static <T> java.util.Set<T> of(T... a) { return java.util.Set.of(a); } }
  static final class If extends Node { Node cond; Block then, els; }
  static final class Loop extends Node { Node cond; Block body; }
  static final class Match extends Node { Node e; final List<Block> arms = new ArrayList<>(); boolean dflt; }
  static final class Try extends Node { Block body, handler; String name; }
  static final class Ret extends Node { Node e; }
  static final class Fail extends Node { Node e; }
  static final class Brk extends Node {}
  static final class Cont extends Node {}
  static final class Bin extends Node { String op; Node a, b; }
  static final class Un extends Node { Node e; }
  static final class Q extends Node { Node e; }
  static final class Dot extends Node { Node e; String name; }
  static final class Name extends Node { String s; }
  static final class Lit extends Node { String s = "()"; }
  static final class Make extends Node { String type; final List<Node> es = new ArrayList<>(); }
  static final class Call extends Node { String fn; Node self; final List<Node> args = new ArrayList<>(); }

  // ---------------------------------------------------------------- following references

  /** Sets of words of the frame. Of each set, one word has to be there still. */
  static final class Keeps {
    final List<BitSet> l;
    Keeps(List<BitSet> l) { this.l = l; }
    boolean safe() { for (BitSet b : l) if (b.isEmpty()) return false; return true; }
    Keeps with(int k) { List<BitSet> r = new ArrayList<>(); for (BitSet b : l) { BitSet c = (BitSet) b.clone(); c.set(k); if (!r.contains(c)) r.add(c); } return new Keeps(r); }
    Keeps without(int from, int to) { boolean any = false; for (BitSet b : l) { int i = b.nextSetBit(from); any |= i >= 0 && i < to; } if (!any) return this; List<BitSet> r = new ArrayList<>(); for (BitSet b : l) { BitSet c = (BitSet) b.clone(); c.clear(from, to); if (!r.contains(c)) r.add(c); } return new Keeps(r); }
    Keeps and(Keeps o) { if (l.containsAll(o.l)) return this; if (o.l.containsAll(l)) return o; List<BitSet> r = new ArrayList<>(l); for (BitSet b : o.l) if (!r.contains(b)) r.add(b); if (r.size() > 8) { BitSet c = (BitSet) r.get(0).clone(); for (BitSet b : r) c.and(b); return new Keeps(List.of(c)); } return new Keeps(r); }
    @Override public boolean equals(Object o) { return o instanceof Keeps && l.size() == ((Keeps) o).l.size() && l.containsAll(((Keeps) o).l); }
    @Override public int hashCode() { return l.size(); }
  }
  /** What keeps a value: nothing that it needs, an argument, or words of the frame. */
  static final class V {
    final boolean ref, fixed, lost; final Keeps at; final String type;
    /** The arguments that it can be reached from, if it is fixed. */
    final BitSet of;
    /** Whether the object cannot be old: 2 if it was made here and nothing was collected since then, 1 if it is the one that the function got as `this`, as long as nothing was. */
    final int young;
    V(boolean ref, boolean fixed, boolean lost, Keeps at, String type) { this(ref, fixed, lost, at, type, NOBODY); }
    V(boolean ref, boolean fixed, boolean lost, Keeps at, String type, BitSet of) { this(ref, fixed, lost, at, type, of, 0); }
    V(boolean ref, boolean fixed, boolean lost, Keeps at, String type, BitSet of, int young) { boolean stays = ref && stay.contains(type); this.young = young; this.ref = ref; this.fixed = fixed || stays; this.lost = lost && !stays; this.at = at; this.type = type; this.of = of; }
    static V argument(String t, int i, boolean kept) { BitSet b = new BitSet(); b.set(i); return new V(true, kept, false, NONE, t, b); }
    static BitSet union(BitSet a, BitSet b) { if (a.equals(b)) return a; BitSet c = (BitSet) a.clone(); c.or(b); return c; }
    static final Keeps NONE = new Keeps(List.of(new BitSet()));
    static final BitSet NOBODY = new BitSet();
    static V plain(String t) { return new V(false, true, false, NONE, t); }
    static V fresh(String t) { return new V(true, false, false, NONE, t); }
    static V fixed(String t) { return new V(true, true, false, NONE, t); }
    boolean safe() { return !ref || fixed || at.safe(); }
    V as(String t) { return new V(ref, fixed, lost, at, t, of, young); }
    V young(int y) { return new V(ref, fixed, lost, at, type, of, y); }
    V with(int k) { return !ref || fixed ? this : new V(ref, fixed, lost, at.with(k), type, of, young); }
    V without(int from, int to) { Keeps b = at.without(from, to); return b == at ? this : new V(ref, fixed, lost, b, type, of, young); }
    V collected() { return safe() || lost ? young == 0 ? this : young(0) : new V(ref, fixed, true, at, type, of); }
    V meet(V o) {
      if (this == o || o == null) return this;
      if (!ref) return o; if (!o.ref) return this;
      Keeps b;
      boolean fx = fixed && o.fixed;
      if (fixed) b = o.at; else if (o.fixed) b = at; else b = at.and(o.at);
      boolean l = lost || o.lost;
      int y = Math.min(young, o.young);
      if (fx == fixed && l == lost && y == young && b.equals(at) && of.equals(o.of)) return this;
      return new V(true, fx, l, b, type, union(of, o.of), y);
    }
    boolean same(V o) { return ref == o.ref && fixed == o.fixed && lost == o.lost && young == o.young && at.equals(o.at) && of.equals(o.of); }
  }

  static final class S {
    int jmp; // what the variable of this name has: 0 where nobody jumps, -1 if that isn't known. See [[loop]].
    final HashMap<Integer, V> v; int has; boolean collected, blind; // words of the frame, -1 without one; whether something may have been collected on the way here; whether nobody looked at the end of the stacks for the frame
    S(HashMap<Integer, V> v, int has, boolean c) { this.v = v; this.has = has; this.collected = c; }
    S copy() { S r = new S(new HashMap<>(v), has, collected); r.blind = blind; r.jmp = jmp; return r; }
    /** Null stands for a place that no way leads to. */
    static S meet(S a, S b) {
      if (a == null) return b == null ? null : b.copy(); if (b == null) return a;
      a.v.keySet().retainAll(b.v.keySet());
      for (Map.Entry<Integer, V> e : a.v.entrySet()) e.setValue(e.getValue().meet(b.v.get(e.getKey())));
      if (a.has != b.has) { int h = Math.min(a.has, b.has); a.has = h; for (Map.Entry<Integer, V> e : a.v.entrySet()) e.setValue(e.getValue().without(Math.max(h, 0), 4096)); }
      if (a.jmp != b.jmp) a.jmp = -1;
      a.collected |= b.collected;
      a.blind = a.has >= 0 && (a.blind || b.blind);
      return a;
    }
    static boolean same(S a, S b) { if (a == null || b == null) return a == b; if (a.has != b.has || a.jmp != b.jmp || a.collected != b.collected || a.blind != b.blind || !a.v.keySet().equals(b.v.keySet())) return false; for (Map.Entry<Integer, V> e : a.v.entrySet()) if (!e.getValue().same(b.v.get(e.getKey()))) return false; return true; }
  }

  static final java.util.Set<String> PLAIN = java.util.Set.of("i32", "i64", "u32", "u64", "bool", "u16", "i16", "i8", "u8", "f32", "f64", "()", "VM", "view VM", "str", "Th", "view Os");
  static boolean isRef(String t) { return !PLAIN.contains(t) && !t.startsWith("std") && !t.startsWith("Vec<") && !t.startsWith("&"); }
  /** Functions of the runtime that have the thread and still cannot collect. */
  
  /** For a function of the runtime: whether something that it calls can collect. After `fail` there is only an exception. */
  static void runtime(Fn f) { runtime(f, null); }
  static void runtime(Fn f, Map<Fn, int[]> calls) {
    boolean out = false; int depth = 0, at = -1, words = 0;
    for (int i = f.from; i < f.to; i++) {
      Tok t = f.toks[i];
      if (t.s.equals("(") || t.s.equals("{") || t.s.equals("[")) depth++;
      if (t.s.equals(")") || t.s.equals("}") || t.s.equals("]")) depth--;
      if (out && (depth < at || depth == at && (t.nl || t.s.equals(";")))) out = false;
      if (t.kind == 'a' && t.s.equals("fail")) { out = true; at = depth; }
      if (t.s.equals("sp") && f.toks[i + 1].s.equals("=")) words = 0;
      if (t.kind != 'a' || !f.toks[i + 1].s.equals("(") || f.toks[i + 1].nl) continue;
      if ((t.s.equals("enter") || t.s.equals("open")) && f.toks[i - 2].s.equals("th")) { words = f.toks[i + 2].kind == '0' ? Integer.parseInt(f.toks[i + 2].s) : 1; continue; }
      List<Fn> to = new ArrayList<>();
      if (f.toks[i - 1].s.equals(".")) {
        String o = f.toks[i - 2].s, m = o.equals("th") ? "Th." : o.equals("vm") ? "VM." : structs.contains(o) ? o + "." : null;
        if (m != null) { Fn g = fns.get(m + t.s); if (g != null) to.add(g); } else if (calls == null || !Character.isUpperCase(o.charAt(0))) to.addAll(byLast.getOrDefault(t.s, List.of()));
      } else { Fn g = fns.get(t.s); if (g != null) to.add(g); }
      if (calls != null) for (Fn g : to) calls.merge(g, new int[] {words, words}, (y, z) -> y[0] < z[0] ? y : z); else
      for (Fn g : to) { f.gcs |= g.gcs; if (!out) f.gc |= g.gc; }
    }
  }
 static final Map<String, List<Fn>> byLast = new HashMap<>();
  /** Classes whose objects are never collected, because each one is registered when it is made: a reference to one is always safe. And their arrays that are registered before another one takes their place. */
  static final java.util.Set<String> stay = new HashSet<>(), replaced = new HashSet<>();
  /** A list of numbers in the generated code. */
  static int[] numbers(String t, String name) { int i = t.indexOf("] = [", t.indexOf("pub const " + name + ":")) + 5; return Arrays.stream(t.substring(i, t.indexOf(']', i)).split(",")).mapToInt(x -> Integer.parseInt(x.trim())).toArray(); }
  /** Reads which classes these are, and whether all objects and arrays are registered. */
  static int stays(Path classes, List<Fn> l) throws IOException {
    String t = Files.readString(classes);
    Matcher m = Pattern.compile("pub fn lasting\\(c: u32, vm: VM\\) -> bool \\{ (.*) \\}").matcher(t);
    if (!m.find()) return 0;
    Map<Integer, String> name = new HashMap<>(); Map<String, Integer> number = new HashMap<>();
    for (Matcher k = Pattern.compile("pub const C_(\\w+): u32 = (\\d+)").matcher(t); k.find(); ) { name.put(Integer.parseInt(k.group(2)), k.group(1)); number.put(k.group(1), Integer.parseInt(k.group(2))); }
    java.util.Set<Integer> top = new HashSet<>();
    for (Matcher k = Pattern.compile("C_(\\w+)").matcher(m.group(1)); k.find(); ) top.add(number.get(k.group(1)));
    // Eight numbers for each class. The first one is its superclass, and the sixth one says where its interfaces begin in their list.
    int[] facts = numbers(t, "CLASS_FACTS"), ifs = numbers(t, "CLASS_IFS");
    for (int c : name.keySet()) {
      boolean in = false;
      for (int k = c; k != 0; k = facts[8 * k]) { in |= top.contains(k); for (int i = facts[8 * k + 5]; i < facts[8 * k + 13]; i++) in |= top.contains(ifs[i]); }
      if (in) stay.add(name.get(c));
    }
    int bad = 0, made = 0;
    for (Fn f : l) {
      String[] n = f.name.split("\\.", 2);
      for (int i = f.from; i < f.to - 4; i++) {
        String k = f.toks[i].s;
        // `alloc(C_X, `: only a function that registers the object at once.
        if (k.equals("alloc") && f.toks[i + 2].s.startsWith("C_") && stay.contains(f.toks[i + 2].s.substring(2))) {
          made++;
          String next = Arrays.stream(f.toks, i, Math.min(i + 42, f.to)).map(y -> y.s).collect(Collectors.joining(" "));
          if (!next.matches("alloc \\( \\w+ , \\d+ , vm , mut th \\) \\? \\} \\. keep \\( sf , 0 , vm \\) Lasting \\. add \\( Object \\{ r : this \\. r \\} , vm , mut th \\) \\? .*")) { bad++; System.out.println(f.file + ":" + f.toks[i].line + ": " + f.name + ": an object that stays is not registered"); }
        }
      }
    }
    // Fields that are written by `_put`, which registers what was there. Who writes one in another way makes a mistake, see `change`.
    for (Fn f : l) if (f.field != null && !f.isStatic && f.ret.endsWith("Arr") && stay.contains(f.name.substring(0, f.name.indexOf('.')))) {
      String n = f.name.substring(f.name.indexOf('.') + 1);
      Fn g = fns.get(f.name.substring(0, f.name.length() - n.length()) + n + "put"), o = fns.get(f.name + "own");
      if (g == null && o == null) continue;
      if (g != null && !Arrays.stream(g.toks, g.from, g.to).map(y -> y.s).collect(Collectors.joining(" ")).matches("\\{ replace \\( this \\. r \\+ \\d+ , v \\. r , vm , mut th \\) \\? ; vm \\. wrote \\( this \\. r \\) \\}")) { bad++; System.out.println(g.name + " does not register what was there"); }
      replaced.add(f.name);
      if (o != null && !Arrays.stream(o.toks, o.from, o.to).map(y -> y.s).collect(Collectors.joining(" ")).matches("\\{ fill \\( this \\. r \\+ \\d+ , v \\. r , vm , mut th \\) \\? ; vm \\. wrote \\( this \\. r \\) \\}")) { bad++; System.out.println(o.name + " does not do what `fill` does"); }
    }
    bad += own(l, stay);
    // Most collections leave out what is old. So whoever writes a reference into an object says so (`VM.wrote` in runtime/heap.blood), unless it is one to an object that stays in any case, or the collector always looks at the object. The setters for new objects do not say so: who uses them is looked at below.
    java.util.Set<String> busy = busy(t, name, number, facts);
    int[] says = new int[4];
    for (Fn f : l) if (f.name.matches(".*_(set|init|new)") && f.params.size() == 3 && f.params.get(0)[0].equals("this") && f.params.get(1)[0].equals("v")) {
      String s = Arrays.stream(f.toks, f.from, f.to).map(y -> y.s).collect(Collectors.joining(" ")), type = f.params.get(1)[1];
      if (!s.contains("store ( v . r ,")) continue;
      boolean said = s.endsWith("; vm . wrote ( this . r ) }"), looks = busy.contains(f.name.substring(0, f.name.indexOf('.')));
      if (f.name.endsWith("_new")) f.silent = true;
      says[said ? 0 : f.silent ? 3 : looks ? 2 : 1]++;
      if (!said && !f.silent && !looks && !stay.contains(type)) { bad++; System.out.println(f.name + " writes a reference to " + type + " and does not say so"); }
    }
    System.out.printf("%d setters of references say so, %d do not have to, %d are for objects that the collector always looks at, %d for new ones%n", says[0], says[1], says[2], says[3]);
    // Outside of setters only the text of the program itself writes into objects: `vm.st`, `vm.putL` and `vm.cas` are for the runtime, which is read by hand. A frame's words are no objects.
    for (Fn f : l) for (int i = f.from; i < f.to - 3; i++) if (f.toks[i].s.equals("vm") && f.toks[i + 1].s.equals(".") && f.toks[i + 2].s.matches("st|st64|putL|putLv|putLr|cas|words") && f.toks[i + 3].s.equals("(")) {
      String at = f.toks[i + 4].s; boolean frame = at.matches("sf|base\\d*|at") || at.equals("th"), fresh = f.name.matches(".*\\.new(_.*)?") && at.equals("this") && f.toks[i + 2].s.startsWith("put");
      if (!frame && !fresh) { bad++; System.out.println(f.file + ":" + f.toks[i].line + ": " + f.name + " writes into memory by itself: vm." + f.toks[i + 2].s + "(" + at); }
    }
    System.out.printf("%d classes whose objects stay, made in %d functions, %d arrays that others can replace%n", stay.size(), made, replaced.size());
    return bad;
  }
  /**
   * `FIELD_own` writes an array into an object without asking whether another thread does the same: right only as long as no other code has the object. So each of them has to stand in a constructor, for its own object, before the first place that lets the object out. And if there is such a
   * place in a constructor with one of them, a fence has to stand before it: who gets the object there finds the arrays finished. Other constructors of the same object count like their own text.
   */
  static int own(List<Fn> l, java.util.Set<String> stay) {
    int bad = 0, n = 0, lets = 0;
    // Who finds an object in the field of another one, without a lock, sees it finished: a fence stands between its constructor and the end of each function that makes one.
    for (Fn f : l) if (f.name.matches("\\w+\\.new(_.*)?")) {
      int made = -1, fence = -1; for (int i = f.from; i < f.to - 1; i++) { if (f.toks[i].s.startsWith("init") && f.toks[i - 1].s.equals(".") && f.toks[i + 1].s.equals("(") || f.toks[i].s.equals("alloc")) made = i; if (f.toks[i].s.equals("published")) fence = i; }
      if (made >= 0 && fence < made) { bad++; System.out.println(f.file + ":" + f.line + ": " + f.name + ": no fence behind the constructor"); }
    }
    for (Fn f : l) {
      int first = shown(f, new HashSet<>()), last = -1;
      for (int i = f.from; i < f.to - 1; i++) if (f.toks[i].kind == 'a' && f.toks[i].s.endsWith("_own") && f.toks[i + 1].s.equals("(") && f.toks[i - 1].s.equals(".")) {
        n++; last = i;
        if (!maker(f.name) || !f.toks[i - 2].s.equals("this") && !f.toks[i - 3].s.equals("this") && !(f.toks[i - 2].s.equals("}") && f.toks[i - 4].s.equals(".") && f.toks[i - 5].s.equals("this"))) { bad++; System.out.println(f.file + ":" + f.toks[i].line + ": " + f.name + ": an array for an object that others can have"); }
        else if (i > first) { bad++; System.out.println(f.file + ":" + f.toks[i].line + ": " + f.name + ": an array for an object that others could get in line " + f.toks[first].line); }
      }
      if (last < 0 || first == Integer.MAX_VALUE) continue;
      lets++;
      boolean fence = false; for (int i = last; i < first; i++) fence |= f.toks[i].s.equals("published");
      if (!fence) { bad++; System.out.println(f.file + ":" + f.toks[first].line + ": " + f.name + ": no fence before others can get the object"); }
    }
    System.out.printf("%d arrays for objects that nobody else has yet, in constructors of which %d show their object later%n", n, lets);
    return bad;
  }
  /** The place in a constructor where other code can get its object for the first time: `this` that is not before one of its own fields and not the object of another constructor that keeps it to itself. */
  static int shown(Fn f, java.util.Set<String> on) {
    for (int i = f.from; i < f.to; i++) if (f.toks[i].s.equals("this") && f.toks[i].kind == 'a') {
      int k = i + 1, from = i; if (f.toks[k].s.equals(".") && f.toks[k + 1].s.equals("r") && f.toks[k + 2].s.equals("}")) { k += 3; while (!f.toks[from].s.equals("{")) from--; from--; } // `C { r: this.r }`
      if (f.toks[k].s.equals(".") && f.toks[k + 1].s.matches("\\w+_(own|put|set|new|init)?") && f.toks[k + 2].s.equals("(")) continue;
      // `vm.again(this.r)` only says to the collector that somebody writes into it.
      if (f.toks[i - 1].s.equals("(") && f.toks[i - 2].s.equals("again") && f.toks[i - 4].s.equals("vm")) continue;
      if (f.toks[k].s.equals(".") && f.toks[k + 1].s.matches("nn|r") || f.toks[k].s.equals(".") && f.toks[k + 1].s.startsWith("init")) { Fn g = f.toks[k + 1].s.startsWith("init") ? fns.get(f.name.substring(0, f.name.indexOf('.') + 1) + f.toks[k + 1].s) : null; if (g != null && maker(g.name) && quiet(g, on)) continue; return i; }
      if (f.toks[from - 1].s.equals("(") && f.toks[from - 2].s.startsWith("init") && f.toks[from - 3].s.equals(".") && (f.toks[k].s.equals(",") || f.toks[k].s.equals(")"))) { Fn g = fns.get(f.toks[from - 4].s + "." + f.toks[from - 2].s); if (g != null && maker(g.name) && quiet(g, on)) continue; }
      return i;
    }
    return Integer.MAX_VALUE;
  }
  private static boolean quiet(Fn g, java.util.Set<String> on) { return on.add(g.name) && shown(g, on) == Integer.MAX_VALUE; }
  /** The classes whose objects the collector looks at each time: `busy` in the generated code, and `busyUser` for the user's classes below them. All classes below one have to be in it, too. */
  static java.util.Set<String> busy(String t, Map<Integer, String> name, Map<String, Integer> number, int[] facts) {
    java.util.Set<String> r = new HashSet<>();
    Matcher m = Pattern.compile("pub fn busy\\(c: u32\\) -> bool \\{ (.*) \\}").matcher(t), u = Pattern.compile("pub fn busyUser\\(c: u32, vm: VM\\) -> bool \\{ (.*) \\}").matcher(t);
    if (!m.find() || !u.find()) return r;
    java.util.Set<Integer> in = new HashSet<>();
    for (Matcher k = Pattern.compile("c == C_(\\w+)|c >= C_(\\w+) && c <= (\\d+)").matcher(m.group(1)); k.find(); ) if (k.group(1) != null) in.add(number.get(k.group(1))); else for (int c = number.get(k.group(2)); c <= Integer.parseInt(k.group(3)); c++) in.add(c);
    for (int c : in) {
      boolean all = u.group(1).contains("vm.isUser(c, C_" + name.get(c) + ")");
      for (int d : name.keySet()) for (int k = d; k != 0; k = facts[8 * k]) all &= k != c || in.contains(d);
      for (int k = facts[8 * c]; k != 0 && !all; k = facts[8 * k]) all = in.contains(k);
      if (all) r.add(name.get(c));
    }
    return r;
  }
  static final java.util.Set<String> mutable = Collections.synchronizedSet(new HashSet<>());
  static boolean verbose, setters = true;
  /** The constructors: what `new` functions call for their new object, and what these call for it. */
  static final java.util.Set<String> makers = new HashSet<>();
  static boolean maker(String n) { return makers.contains(n); }
  static void makers(List<Fn> l) {
    Deque<Fn> todo = new ArrayDeque<>();
    java.util.Set<String> made = new HashSet<>();
    for (Fn f : l) if (f.name.matches(".*\\.new(_.*)?")) { todo.add(f); made.add(f.name.substring(0, f.name.indexOf('.'))); }
    // Classes of which there are no objects.
    for (Fn f : l) if (f.name.matches(".*\\.init(_[^_].*)?") && !made.contains(f.name.substring(0, f.name.indexOf('.'))) && makers.add(f.name)) todo.add(f);
    while (!todo.isEmpty()) {
      Fn f = todo.pop();
      for (int i = f.from; i < f.to - 6; i++) {
        if (f.toks[i].kind != 'a' || !f.toks[i].s.startsWith("init") || !f.toks[i + 1].s.equals("(") || !f.toks[i - 1].s.equals(".")) continue;
        String o = f.toks[i - 2].s, n;
        // `this.init(`, `C.init(this`, `C.init(C { r: this.r }`
        if (o.equals("this")) n = f.name.substring(0, f.name.indexOf('.') + 1) + f.toks[i].s;
        else if (f.toks[i + 2].s.equals("this") || f.toks[i + 2].s.equals(o) && f.toks[i + 6].s.equals("this")) n = o + "." + f.toks[i].s;
        else continue;
        Fn g = fns.get(n);
        if (g != null && !g.params.isEmpty() && g.params.get(0)[0].equals("this") && makers.add(n)) todo.add(g);
      }
    }
  }
  /** The runtime does the same in `ofChars`, with a new object, and what reflection writes keeps the old value: see Reflection.keep. */
  /** Reflection keeps what it overwrites. */
  static boolean keeps(Fn f) { return f.name.matches("member[0-9]+") && Arrays.stream(f.toks, f.from, f.to).anyMatch(t -> t.s.equals("keep")); }
  static void change(String fn, Fn f) { if (keeps(f)) return; String n = fn.substring(0, fn.length() - (fn.endsWith("_init") ? 4 : 3)); Fn g = fns.get(n); if (g != null && g.field != null && mutable.add(n) && verbose) System.out.println("changes " + n + " in " + f.name); }
  static final Map<String, Integer> unknown = new TreeMap<>();

  static final class Flow {
    final Fn f; final boolean report; final List<String> out;
    final Deque<Map<String, Integer>> scopes = new ArrayDeque<>();
    final Map<Integer, String> names = new HashMap<>();
    int ids;
    S s;
    Map<Integer, S> brk = new TreeMap<>(); S cont, thrown; boolean inTry;
    S exit;
    boolean gcs, relies, tight = true; final BitSet from = new BitSet(); // found
    final java.util.Set<String> said = new HashSet<>();
    final boolean asks;
    Flow(Fn f, boolean report, List<String> out) { this(f, f.asks, report, out); }
    Flow(Fn f, boolean asks, boolean report, List<String> out) { this.f = f; this.asks = asks; this.report = report; this.out = out; }

    boolean lost;
    void say(int line, String what) { if (!what.contains("frame")) lost = true; if (report && said.add(line + what)) synchronized (out) { out.add(f.file + ":" + line + ": " + f.name + ": " + what); } }

    void run() {
      s = new S(new HashMap<>(), -1, false);
      scopes.push(new HashMap<>());
      int i = 0;
      for (String[] p : f.params) { declare(p[0], !isRef(p[1]) ? V.plain(p[1]) : V.argument(p[1], i, asks).young(i == 0 && p[0].equals("this") ? 1 : 0)); i++; }
      V r = block(f.body, true);
      if (s != null) leave(r, f.body.line);
    }
    void leave(V r, int line) {
      if (r != null && r.ref) { if (r.lost) say(line, "returns something that is lost"); if (!r.fixed) tight = false; else from.or(r.of); }
      if (s != null) { if (s.has >= 0) say(line, "returns with a frame of " + s.has); exit = S.meet(exit, s); }
      s = null;
    }

    int declare(String n, V v) { int id = ++ids; scopes.peek().put(n, id); names.put(id, n); if (s != null) s.v.put(id, v); return id; }
    Integer find(String n) { for (Map<String, Integer> m : scopes) { Integer i = m.get(n); if (i != null) return i; } return null; }

    // Values that wait for the rest of an expression are like locals.
    int hold(V v) { int id = ++ids; if (s != null && v != null) s.v.put(id, v); return id; }
    V drop(int id, int line, String what) { if (s == null) return V.plain("?"); V v = s.v.remove(id); if (v == null) return V.plain("?"); if (v.lost) say(line, what + " is used after a collection that did not see it"); return v; }

    void collect(boolean comes) {
      gcs = true;
      if (s == null) return;
      S t = comes ? s : s.copy();
      for (Map.Entry<Integer, V> e : t.v.entrySet()) e.setValue(e.getValue().collected());
      t.collected = true;
      if (!comes && inTry) thrown = S.meet(thrown, t);
    }
    void fails() { if (inTry && s != null) thrown = S.meet(thrown, s); }
    void put(int k, Integer id) { // word k gets another value
      if (s == null) return;
      for (Map.Entry<Integer, V> e : s.v.entrySet()) e.setValue(e.getValue().without(k, k + 1));
      if (k >= s.has) throw new IllegalStateException(f.name + ": word " + k + " of " + s.has);
      if (id != null) { V v = s.v.get(id); if (v != null) s.v.put(id, v.with(k)); }
    }
    void frame(int n) { if (s == null) return; if (n > 0 && s.blind) throw new IllegalStateException(f.name + ": a frame that hides the end of the stacks"); if (n <= 0) s.blind = false; for (Map.Entry<Integer, V> e : s.v.entrySet()) e.setValue(e.getValue().without(Math.max(n, 0), 4096)); s.has = n; }

    // ---------------------------------------------------------------- statements

    Map<Integer, S> away = new TreeMap<>(); // the ways that have just left a loop with something in `jmp`
    /** The value of a block is that of its last expression. */
    V block(Block b, boolean value) {
      scopes.push(new HashMap<>());
      V r = V.plain("()");
      for (int i = 0; i < b.l.size(); i++) {
        Node n = b.l.get(i);
        if (!away.isEmpty()) {
          Map<Integer, S> w = away; away = new TreeMap<>(); S rest = s; Integer k = w.containsKey(-1) ? null : jumps(n);
          if (k != null && w.containsKey(k)) { s = w.remove(k); stm(((If) n).then, false); s = S.meet(rest, s); away = w; continue; }
          if (k != null) { away = w; continue; }
          for (S x : w.values()) s = S.meet(s, x);
        }
        if (s == null) break;
        r = stm(n, value && i == b.l.size() - 1);
      }
      for (S x : away.values()) s = S.meet(s, x);
      away = new TreeMap<>();
      Map<String, Integer> m = scopes.pop();
      if (s != null) s.v.keySet().removeAll(m.values());
      return r;
    }
    /** `if jmp == 2 { ... }`: 2. */
    static Integer jumps(Node n) { return n instanceof If && ((If) n).els == null && ((If) n).cond instanceof Bin && ((Bin) ((If) n).cond).op.equals("==") && ((Bin) ((If) n).cond).a instanceof Name && ((Name) ((Bin) ((If) n).cond).a).s.equals("jmp") ? num(((Bin) ((If) n).cond).b) : null; }
    V stm(Node n, boolean value) {
      if (n instanceof Let) {
        Let l = (Let) n;
        V v = eval(l.e);
        if (s == null) return v;
        if (l.name.equals("_")) return V.plain("()");
        if (l.type != null && !v.type.startsWith("sp")) v = isRef(l.type) == v.ref ? v.as(l.type) : isRef(l.type) ? new V(true, false, false, V.NONE, l.type) : v.ref && l.type.equals("u32") ? v : V.plain(l.type);
        // `let sf = th.enter(...)?`: which words the frame has is part of the state.
        declare(l.name, v);
        return V.plain("()");
      }
      if (n instanceof Set) {
        Set a = (Set) n;
        if (a.name.equals("th.sp")) { sp(a.e); return V.plain("()"); }
        V v = eval(a.e);
        Integer id = find(a.name);
        if (id == null) throw new IllegalStateException(f.name + ":" + n.line + ": " + a.name);
        if (s != null && a.name.equals("jmp")) s.jmp = num(a.e);
        if (s != null && a.plain) { V old = s.v.get(id); if (old != null && old.ref || v.ref) s.v.put(id, v.ref ? v.as(old == null ? v.type : old.type) : v); }
        return V.plain("()");
      }
      if (n instanceof Loop) { loop((Loop) n); return V.plain("()"); }
      if (n instanceof Try) { attempt((Try) n, value); return last; }
      if (n instanceof Ret) { V v = ((Ret) n).e == null ? V.plain("()") : eval(((Ret) n).e); if (s != null) leave(v, n.line); return V.plain("()"); }
      if (n instanceof Fail) { eval(((Fail) n).e); fails(); s = null; return V.plain("()"); }
      if (n instanceof Brk) { if (s != null) brk.put(s.jmp, S.meet(brk.get(s.jmp), s)); s = null; return V.plain("()"); }
      if (n instanceof Cont) { cont = S.meet(cont, s); s = null; return V.plain("()"); }
      if (n instanceof Block) return block((Block) n, value);
      return eval(n);
    }
    V last = V.plain("()");

    /** `th.sp = sf`, `th.sp = sf + n`, `th.sp = base`. */
    void sp(Node e) {
      if (e instanceof Name && ((Name) e).s.equals("sf")) { frame(-1); }
      else if (e instanceof Name) { V v = s == null ? null : s.v.get(find(((Name) e).s)); if (v == null || !v.type.startsWith("sp")) throw new IllegalStateException(f.name + ":" + e.line + ": th.sp = " + ((Name) e).s); frame(Integer.parseInt(v.type.substring(2))); }
      else frame(word(e));
    }
    int word(Node e) {
      if (e instanceof Name && ((Name) e).s.equals("sf")) return 0;
      if (e instanceof Bin && ((Bin) e).op.equals("+") && ((Bin) e).a instanceof Name && ((Name) ((Bin) e).a).s.equals("sf")) return num(((Bin) e).b);
      throw new IllegalStateException(f.name + ":" + e.line + ": which word?");
    }

    /** A jump out of several loops says in `jmp` where it goes, and leaves the first one. Behind each loop on its way stands `if jmp == 2 { ... break }`. So there is a state for each value of `jmp`, and only the one for 2 goes into this `if`. What was collected
     *  on the way of a jump doesn't matter for the code behind, where only the others come. Before, this program complained 679 times about Apalache, whose code is full of such jumps, and each time it was wrong. */
    void loop(Loop l) {
      Map<Integer, S> b0 = brk; S c0 = cont;
      S head = s == null ? null : s.copy(), end = null;
      for (int n = 0; ; n++) {
        brk = new TreeMap<>(); cont = null;
        s = head == null ? null : head.copy();
        end = null;
        // `while true` only ends by a `break`.
        if (l.cond != null) { eval(l.cond); end = s == null || l.cond instanceof Name && ((Name) l.cond).s.equals("true") ? null : s.copy(); }
        block(l.body, false);
        S next = S.meet(head == null ? null : head.copy(), S.meet(s, cont));
        if (S.same(next, head) || n > 200) break;
        head = next;
      }
      away = brk; s = S.meet(end, away.remove(0));
      brk = b0; cont = c0;
    }

    void attempt(Try y, boolean value) {
      S t0 = thrown; boolean in0 = inTry;
      thrown = null; inTry = true;
      V a = block(y.body, value);
      S after = s, h = thrown;
      thrown = t0; inTry = in0;
      s = h;
      V b = V.plain("()");
      if (s != null) {
        scopes.push(new HashMap<>());
        int id = declare(y.name, V.fresh("Ex"));
        b = block(y.handler, value);
        scopes.pop();
        if (s != null) s.v.remove(id);
      }
      last = after == null ? b : s == null ? a : merge(a, b);
      s = S.meet(after, s);
    }
    static V merge(V a, V b) { return a.type.equals("()") || !a.ref && b.ref ? b : a.meet(b); }

    // ---------------------------------------------------------------- expressions

    V eval(Node n) {
      if (s == null) return V.plain("?");
      if (n instanceof Lit) return V.plain("?");
      if (n instanceof Block) return block((Block) n, true);
      if (n instanceof If) {
        If i = (If) n;
        eval(i.cond);
        if (s == null) return V.plain("?");
        S s0 = s.copy();
        V a = block(i.then, true);
        S s1 = s;
        s = s0;
        V b = i.els == null ? V.plain("()") : block(i.els, true);
        V r = s1 == null ? b : s == null ? a : merge(a, b);
        s = S.meet(s1, s);
        return r;
      }
      if (n instanceof Match) {
        Match m = (Match) n;
        eval(m.e);
        if (s == null) return V.plain("?");
        S s0 = s, e = null; V r = null;
        for (Block b : m.arms) { s = s0.copy(); V v = block(b, true); if (s != null) { r = r == null ? v : merge(r, v); e = S.meet(e, s); } }
        s = e;
        return r == null ? V.plain("?") : r;
      }
      if (n instanceof Bin) {
        Bin b = (Bin) n;
        if (b.op.equals("&&") || b.op.equals("||")) { eval(b.a); if (s == null) return V.plain("bool"); S s0 = s.copy(); eval(b.b); s = S.meet(s, s0); return V.plain("bool"); }
        int h = hold(eval(b.a));
        eval(b.b);
        drop(h, n.line, "the left side");
        return V.plain("?");
      }
      if (n instanceof Un) { eval(((Un) n).e); return V.plain("?"); }
      if (n instanceof Q) { V v = eval(((Q) n).e); return v; } // calls look after exceptions themselves
      if (n instanceof Name) return name((Name) n);
      if (n instanceof Dot) {
        Dot d = (Dot) n;
        if (d.e instanceof Name && ((Name) d.e).s.equals("th") && d.name.equals("sp")) return new V(false, true, false, V.NONE, "sp" + s.has);
        V v = eval(d.e);
        return d.name.equals("r") ? v.as("u32") : V.plain("?");
      }
      if (n instanceof Make) { Make m = (Make) n; V v = V.plain(m.type); for (Node e : m.es) { V x = eval(e); if (x.ref) v = x.as(m.type); else if (isRef(m.type)) v = e instanceof Lit ? V.fixed(m.type) : V.fresh(m.type).young(x.type.equals("alloc") ? 2 : 0); } return v; }
      if (n instanceof Call) return call((Call) n);
      if (n instanceof Fail || n instanceof Ret || n instanceof Set || n instanceof Try || n instanceof Loop || n instanceof Let || n instanceof Brk || n instanceof Cont) { V v = stm(n, true); return v; }
      throw new IllegalStateException(f.name + ": " + n.getClass());
    }

    V name(Name n) {
      Integer id = find(n.s);
      if (id != null) {
        V v = s.v.get(id);
        if (v == null) throw new IllegalStateException(f.name + ":" + n.line + ": " + n.s + " has no value");
        if (v.lost) say(n.line, n.s + " is used after a collection that did not see it");
        return v;
      }
      if (n.s.endsWith(".null") || n.s.startsWith("S_")) return V.fixed(n.s.endsWith(".null") ? n.s.substring(0, n.s.length() - 5) : "Str");
      String t = consts.get(n.s);
      if (t != null) return isRef(t) ? V.fixed(t) : V.plain(t);
      return V.plain("?");
    }

    V call(Call k) {
      // The frame.
      if (k.self instanceof Name && ((Name) k.self).s.equals("th")) {
        switch (k.fn) {
          case "enter": if (s.has >= 0) say(k.line, "a second frame"); collect(true); collect(false); s.has = num(k.args.get(0)); s.blind = false; return V.plain("u32");
          case "open": s.has = num(k.args.get(0)); s.blind = false; return V.plain("u32");
          case "begin": s.has = num(k.args.get(0)); s.blind = true; return V.plain("u32");
          case "again": if (!s.blind) throw new IllegalStateException(f.name + ": th.again"); s.blind = false; frame(num(k.args.get(1))); s.has = num(k.args.get(2)); s.blind = true; return V.plain("()");
          case "begun": collect(true); collect(false); s.blind = false; return V.plain("()");
          case "more": { if (s.blind) throw new IllegalStateException(f.name + ": th.more"); int from = num(k.args.get(1)), to = num(k.args.get(2)); if (from != s.has) say(k.line, "more than " + s.has + " from " + from); s.has = to; return V.plain("()"); }
          case "poll": collect(true); return V.plain("()");
          default: throw new IllegalStateException(f.name + ": th." + k.fn);
        }
      }
      if (k.self instanceof Name && ((Name) k.self).s.equals("vm")) {
        if (k.fn.equals("st")) {
          Node x = k.args.get(1);
          V v = eval(x);
          int w = word(k.args.get(0));
          Integer id = x instanceof Dot && ((Dot) x).e instanceof Name ? find(((Name) ((Dot) x).e).s) : x instanceof Call && ((Call) x).self instanceof Name && ((Call) x).fn.equals("ref") ? find(((Name) ((Call) x).self).s) : null;
          put(w, id);
          return V.plain("()");
        }
        if (k.fn.equals("drop")) { int a = word(k.args.get(0)), b = word(k.args.get(1)); for (int i = a; i < b; i++) { for (Map.Entry<Integer, V> e : s.v.entrySet()) e.setValue(e.getValue().without(i, i + 1)); } return V.plain("()"); }
        List<Integer> h = new ArrayList<>();
        for (Node a : k.args) h.add(hold(eval(a)));
        for (int i : h) drop(i, k.line, "an argument");
        fails();
        // Fields that lambdas and boxes read in this way.
        return k.fn.equals("getL") ? V.fresh("u32") : V.plain("?");
      }
      if (k.fn.equals("leave") && k.self == null) { int h = hold(eval(k.args.get(0))); if (s == null) return V.plain("?"); if (s.has < 0) say(k.line, "leaves without a frame"); V v = drop(h, k.line, "the result"); frame(-1); return v.ref && !v.fixed ? new V(true, false, v.lost, V.NONE, v.type, v.of) : v; }
      if (k.fn.equals("[]")) { // an array of values
        List<Integer> h = new ArrayList<>();
        for (Node a : k.args) h.add(hold(eval(a)));
        V r = V.plain("?");
        boolean kept = true;
        for (int i : h) { V v = drop(i, k.line, "an element"); if (v.ref) { r = v; kept &= v.safe(); } }
        return r.ref ? kept ? V.fixed("[]") : V.fresh("[]") : r;
      }
      List<Integer> held = new ArrayList<>();
      V self = null;
      String fn = k.fn;
      if (k.self != null) {
        self = eval(k.self);
        if (s == null) return V.plain("?");
        if (k.fn.equals("keep")) { int w = k.args.size() == 3 ? num(k.args.get(1)) : word(k.args.get(0)); int h = hold(self); put(w, h); return s.v.remove(h); }
        if (k.fn.equals("nn")) { fails(); return self; }
        if (k.fn.equals("ref")) return self.as("u32");
        fn = self.type + "." + k.fn;
        if (setters && (k.fn.endsWith("_set") || k.fn.endsWith("_init") || k.fn.endsWith("_new")) && !(k.self instanceof Name && ((Name) k.self).s.equals("this") && f.name.startsWith(self.type + ".") && maker(f.name))) change(fn, f);
        if (!fns.containsKey(fn)) {
          // A number: `.to_i32()`.
          for (Node a : k.args) eval(a);
          if (self.ref && !k.fn.startsWith("to_")) synchronized (unknown) { unknown.merge(fn, 1, Integer::sum); }
          return k.fn.equals("to_u64") || k.fn.equals("to_u32") ? self.as("u32") : V.plain("?");
        }
        held.add(hold(self));
      }
      else if (setters && (fn.endsWith("_set") || fn.endsWith("_init") || fn.endsWith("_new")) && !f.name.startsWith(fn.substring(0, fn.indexOf('.') + 1) + "clinit")) change(fn, f);
      if (fn.endsWith("_set") && replaced.contains(fn.substring(0, fn.length() - 3)) && !keeps(f)) say(k.line, "puts another array into a field and does not register what was there");
      for (Node a : k.args) { held.add(hold(eval(a))); if (s == null) return V.plain("?"); }
      if (fn.endsWith(".cast") || fn.endsWith(".is")) {
        V v = drop(held.get(0), k.line, "an argument");
        for (int i = 1; i < held.size(); i++) drop(held.get(i), k.line, "an argument");
        if (fn.endsWith(".is")) return V.plain("bool");
        fails();
        return v.as(fn.substring(0, fn.length() - 5));
      }
      if (fn.equals("caught")) {
        V e = drop(held.get(0), k.line, "the exception");
        for (int i = 1; i < held.size(); i++) drop(held.get(i), k.line, "an argument");
        Node at = k.args.get(1);
        collect(true);
        Integer id = k.args.get(0) instanceof Name ? find(((Name) k.args.get(0)).s) : null;
        if (id != null) s.v.put(id, V.fresh("Ex")); // it was a number, or nothing was collected
        if (at instanceof Lit) return V.fresh("Throwable");
        int w = word(at);
        int h = hold(V.fresh("Throwable"));
        put(w, h);
        if (id != null) s.v.put(id, s.v.get(id).with(w));
        return s.v.remove(h);
      }
      Fn g = fns.get(fn);
      List<V> vs = new ArrayList<>();
      for (int i = 0; i < held.size(); i++) vs.add(drop(held.get(i), k.line, "argument " + (i + 1) + " of " + fn));
      if (s == null) return V.plain("?");
      if (g == null) {
        if (!fn.startsWith("std") && !java.util.Set.of("Ex", "npe", "thrown", "classOf").contains(fn)) synchronized (unknown) { unknown.merge(fn, 1, Integer::sum); }
        if (fn.equals("classOf")) return V.fixed("Class");
        V r = V.plain("?");
        for (V v : vs) if (v.ref) r = v;
        return r;
      }
      if (g.field != null) {
        if (!isRef(g.ret)) return V.plain(g.ret);
        if (replaced.contains(g.name)) return V.fixed(g.ret);
        if (mutable.contains(g.name)) return V.fresh(g.ret);
        if (g.isStatic) return V.fixed(g.ret);
        // A constructor can still change its own fields.
        if (f.name.startsWith(g.name.substring(0, g.name.indexOf('.') + 1)) && maker(f.name)) return V.fresh(g.ret);
        // It can be old, also if the object that has it is not.
        return vs.get(0).as(g.ret).young(0);
      }
      if (fn.equals("thrown") || fn.equals("npe")) return vs.isEmpty() ? V.plain("Ex") : vs.get(0).as("Ex");
      if (fn.equals("classOf")) return V.fixed("Class");
      if (report) f.calls.merge(g, new int[] {Math.max(0, s.has), s.blind ? 0 : Math.max(0, s.has)}, (y, z) -> new int[] {Math.min(y[0], z[0]), Math.min(y[1], z[1])});
      boolean gc = g.gc, gcs = g.gcs;
      // Nobody asks there whether the object is old. So it must not be, or somebody has just put it into the collector's list.
      if (g.silent || g.relies && !again(k)) { int y = vs.get(0).young; relies |= y == 1; if (y == 0) say(k.line, "the object that " + fn + " writes into can be old, and nobody says so"); }
      if (gcs) {
        if (g.runtime ? gc : g.asks) for (int i = 0; i < vs.size(); i++) if (!vs.get(i).safe()) if (!(vs.get(i).type.equals("Ex") && fn.equals("initFailed"))) say(k.line, "argument " + (i + 1) + " of " + fn + " is not kept");
        collect(false);
      } else fails();
      if (g.never) { s = null; return V.plain("?"); }
      if (gc) collect(true);
      // From now on it stays: the object does, and before another array takes its place, `_put` and `_own` register it. The translator relies on that for the value of `o.f = a`.
      if ((fn.endsWith("_put") || fn.endsWith("_own")) && replaced.contains(fn.substring(0, fn.length() - 3)) && k.args.get(0) instanceof Name) { Integer id = find(((Name) k.args.get(0)).s); if (id != null) s.v.put(id, V.fixed(s.v.get(id).type)); }
      if (fn.equals("alloc")) return V.plain("alloc");
      if (!isRef(g.ret)) return V.plain(g.ret);
      if (g.runtime || !g.tight) return V.fresh(g.ret);
      V r = null;
      for (int i = 0; i < vs.size(); i++) { V v = vs.get(i); if (v.ref && g.parts.get(i)) r = r == null ? v : both(r, v); }
      return r == null ? V.fixed(g.ret) : r.as(g.ret).young(0);
    }
    /** `C.init(o, ..., vm.again(o.r), mut th)`: the same object, and nothing can be collected any more before the constructor begins. */
    static boolean again(Call k) {
      int n = k.args.size() - 1; if (n >= 0 && k.args.get(n) instanceof Name && ((Name) k.args.get(n)).s.equals("th")) n--;
      if (n < 0 || !(k.args.get(n) instanceof Call)) return false;
      Call a = (Call) k.args.get(n);
      String o = object(k.self != null ? k.self : k.args.get(0));
      return a.fn.equals("again") && a.self instanceof Name && ((Name) a.self).s.equals("vm") && o != null && a.args.get(0) instanceof Dot && o.equals(object(a.args.get(0)));
    }
    /** The local that has the object: `o`, `o.r`, `C { r: o.r }`, `C.cast(o.r, vm)?`. */
    static String object(Node n) {
      if (n instanceof Name) return ((Name) n).s;
      if (n instanceof Dot) return ((Dot) n).name.equals("r") ? object(((Dot) n).e) : null;
      if (n instanceof Q) return object(((Q) n).e);
      if (n instanceof Make) return ((Make) n).es.size() == 1 ? object(((Make) n).es.get(0)) : null;
      return n instanceof Call && ((Call) n).self == null && ((Call) n).fn.endsWith(".cast") ? object(((Call) n).args.get(0)) : null;
    }
    /** What keeps a value that can come from one or the other. */
    static V both(V a, V b) {
      Keeps c = a.fixed ? b.at : b.fixed ? a.at : a.at.and(b.at);
      return new V(true, a.fixed && b.fixed, a.lost || b.lost, c, a.type, V.union(a.of, b.of));
    }
  }
  /**
   * How much of the native stack a thread can use before it looks at the end of its stacks. It looks when it makes a frame that goes beyond a multiple of `2^LOOK` words. So between two
   * looks the frames of the functions that call each other grow by less than that, and the native stack by at most q bytes for each of these words, where q is the largest quotient over all
   * cycles of calls, and by what a way without a cycle can add. A frame of `th.begin` does not look, the next one does; so each cycle needs another frame.
   * What each function needs comes from the program, built with `--symbols`. A function that is not there was copied into the others.
   */
  static void stack(List<Fn> work, List<Fn> hand, String program) throws IOException {
    Process p = new ProcessBuilder("objdump", "-d", "--no-show-raw-insn", "-j", ".text", program).redirectError(ProcessBuilder.Redirect.INHERIT).start();
    Pattern name = Pattern.compile("[0-9a-f]+ <blood\\$stla_stla\\.(.*?)(?:_[0-9a-f]{42})?\\$[0-9a-f]{32}>:"), room = Pattern.compile("\\bsub +\\$0x([0-9a-f]+),%rsp$");
    try (BufferedReader r = p.inputReader()) {
      Fn in = null; int k = 0;
      for (String l; (l = r.readLine()) != null; ) {
        if (l.endsWith(">:")) { Matcher m = name.matcher(l); in = m.matches() ? fns.get(m.group(1)) : null; k = 0; if (in != null) in.bytes = Math.max(in.bytes, 8); continue; }
        // Its registers and its locals: what the first instructions take.
        if (in == null || k++ >= 40) continue;
        if (l.contains("\tpush ")) in.bytes += 8; else { Matcher m = room.matcher(l); if (m.find()) in.bytes += Integer.parseInt(m.group(1), 16); }
      }
    }
    for (Fn f : hand) if (!f.name.equals("Th.look") && !f.name.equals("caught")) runtime(f, f.calls);
    List<Fn> l = new ArrayList<>(work); l.addAll(hand);
    Map<Fn, Integer> no = new HashMap<>(); for (Fn f : l) no.put(f, no.size());
    int n = l.size(), e = 0; for (Fn f : l) for (Fn g : f.calls.keySet()) if (no.containsKey(g)) e++;
    int[] from = new int[e], to = new int[e], words = new int[e], looks = new int[e], bytes = new int[e]; e = 0;
    for (Fn f : l) for (Map.Entry<Fn, int[]> c : f.calls.entrySet()) if (no.containsKey(c.getKey())) { from[e] = no.get(f); to[e] = no.get(c.getKey()); words[e] = c.getValue()[0]; looks[e] = c.getValue()[1]; bytes[e++] = f.bytes; }
    double low = 0, high = 100000; int[] best = null;
    while (high - low > 1) { double q = (low + high) / 2; int[] c = cycle(n, from, to, words, bytes, q); if (c != null) { low = q; best = c; } else high = q; }
    System.out.printf("native stack: at most %.0f bytes for each word of the frames, and %.0f more%n", high, longest);
    if (best != null) show(l, best, from, words, bytes);
    // Without the calls from a frame that looked.
    int[] big = new int[e]; for (int i = 0; i < e; i++) big[i] = looks[i] > 0 ? 1000000000 : 0;
    int[] c = cycle(n, from, to, big, bytes, 1);
    if (c != null) { System.out.println("nobody looks at the end of the stacks here:"); show(l, c, from, words, bytes); } else System.out.printf("before the next frame that looks: at most %.0f bytes%n", longest);
  }
  static void show(List<Fn> l, int[] c, int[] from, int[] words, int[] bytes) { for (int i : c) System.out.println("   " + l.get(from[i]) + ": " + bytes[i] + " bytes, " + words[i] + " words"); }
  /** What the longest way needs that the last call of [[cycle]] found. */
  static double longest;
  /** The edges of a cycle that needs more than q bytes for each word. */
  static int[] cycle(int n, int[] from, int[] to, int[] words, int[] bytes, double q) {
    double[] d = new double[n]; int[] by = new int[n]; Arrays.fill(by, -1); int x = -1;
    for (int round = 0; round < 400; round++) { x = -1; for (int i = 0; i < from.length; i++) { double v = d[from[i]] + bytes[i] - q * words[i]; if (v > d[to[i]] + 1e-6) { d[to[i]] = v; by[to[i]] = i; x = to[i]; } } if (x < 0) { longest = Arrays.stream(d).max().getAsDouble(); return null; }
      if (round % 10 == 9) { int[] seen = new int[n]; for (int s = 0; s < n; s++) { if (seen[s] != 0) continue; int y = s; while (y >= 0 && seen[y] == 0) { seen[y] = s + 1; y = by[y] < 0 ? -1 : from[by[y]]; } if (y >= 0 && seen[y] == s + 1) { List<Integer> l = new ArrayList<>(); int z = y; do { l.add(by[z]); z = from[by[z]]; } while (z != y); return l.stream().mapToInt(k -> k).toArray(); } } } }
    return null;
  }
  /** Whether this program notices a mistake: takes away one word that keeps something, in `n` functions. Some are not needed: they keep what something else keeps, too. */
  static void without(List<Fn> work, int n) {
    Random r = new Random(1);
    int found = 0, not = 0;
    List<Fn> l = work.stream().filter(f -> f.file.startsWith("src") && (!Boolean.getBoolean("jumps") || Arrays.stream(f.toks, f.from, f.to).anyMatch(t -> t.s.equals("jmp")))).toList();
    while (found + not < n) {
      Fn f = l.get(r.nextInt(l.size()));
      List<Integer> at = new ArrayList<>();
      for (int i = f.from; i < f.to; i++) if (f.toks[i].s.equals("keep") && f.toks[i - 1].s.equals(".")) at.add(i);
      if (at.isEmpty()) continue;
      int i = at.get(r.nextInt(at.size())), j = i;
      while (!f.toks[j].s.equals(")")) j++;
      List<Tok> t = new ArrayList<>(Arrays.asList(f.toks).subList(f.from, f.to));
      t.subList(i - 1 - f.from, j + 1 - f.from).clear();
      t.add(new Tok('.', "\0", 0, true));
      Fn g = new Fn();
      g.name = f.name; g.params = f.params; g.ret = f.ret; g.file = f.file; g.toks = t.toArray(new Tok[0]); g.to = t.size() - 1; g.asks = f.asks; g.th = f.th;
      g.body = new P(g.toks, 0, g.file).block();
      List<String> out = new ArrayList<>();
      new Flow(g, g.asks, true, out).run();
      if (out.isEmpty()) { not++; System.out.println("NOT NOTICED " + f.file + ":" + f.toks[i].line + " " + f.name + " word " + f.toks[j - 3] + " (" + (i - f.from) + ")"); } else found++;
    }
    System.out.println(found + " noticed, " + not + " not");
  }
  static int num(Node n) { return Integer.parseInt(((Lit) n).s); }

  public static void main(String[] a) throws Exception {
    Path dir = Paths.get(a[0]);
    verbose = List.of(a).contains("-v");
    long t0 = System.nanoTime();
    List<Path> files = new ArrayList<>(), runtime = new ArrayList<>();
    for (String d : new String[] {"src", "lib"}) try (Stream<Path> s = Files.walk(dir.resolve(d))) { s.filter(p -> p.toString().endsWith(".blood")).forEach(files::add); }
    try (Stream<Path> s = Files.list(dir.resolve("gen"))) { s.filter(p -> p.getFileName().toString().matches("(dispatch|members.*|reflect|absent)\\.blood")).forEach(files::add); }
    try (Stream<Path> s = Files.walk(dir.resolve("runtime"))) { s.filter(p -> p.toString().endsWith(".blood") && !p.toString().contains("tests")).forEach(runtime::add); }
    Collections.sort(files);
    for (Path p : runtime) new P(lex(Files.readString(p)), 0, dir.relativize(p).toString()).file(true);
    // Types first, so that names before a dot are clear.
    Map<Path, Tok[]> toks = new LinkedHashMap<>();
    for (Path p : files) toks.put(p, lex(Files.readString(p)));
    for (Tok[] t : toks.values()) for (int i = 0; i + 1 < t.length; i++) if (t[i].s.equals("struct") && t[i].kind == 'a') structs.add(t[i + 1].s);
    for (Map.Entry<Path, Tok[]> e : toks.entrySet()) new P(e.getValue(), 0, dir.relativize(e.getKey()).toString()).file(false);
    List<Fn> gen = all.stream().filter(f -> !f.runtime).toList();
    // Accessors: a function with one that sets the same place.
    for (Fn f : gen) if (f.name.endsWith("_") && f.to - f.from < 160) { String body = Arrays.stream(f.toks, f.from, f.to).map(t -> t.s).collect(Collectors.joining(" ")); if (body.contains("load (") || body.matches("\\{ vm \\. get\\wv .*")) { f.field = f.name; f.isStatic = f.params.size() == 1; } }
    int bad = 0;
    for (Fn f : gen) {
      if (f.field != null || f.name.matches(".*\\.(nn|keep|is|cast)") || f.name.endsWith("_set") || (f.name.endsWith("_init") || f.name.endsWith("_new")) && f.to - f.from < 160 || f.name.matches("serialData|description")) continue;
      P p = new P(f.toks, f.from, f.file);
      try { f.body = p.block(); } catch (RuntimeException x) { if (bad++ < 20) System.out.println("CANNOT READ " + f.name + ": " + x); }
    }
    makers(gen);
    int late = stays(dir.resolve("gen/classes.blood"), gen);
    // Who sets fields.
    List<Fn> work = gen.stream().filter(f -> f.body != null).toList();
    work.parallelStream().forEach(f -> { try { new Flow(f, false, null).run(); } catch (RuntimeException x) { } });
    setters = false;
    System.out.printf("%d functions, %d of the runtime, %d with code, %d fields that change, %.1f s%n", gen.size(), all.size() - gen.size(), work.size(), mutable.size(), (System.nanoTime() - t0) / 1e9);
    List<Fn> hand = all.stream().filter(f -> f.runtime && f.th).toList();
    for (Fn f : hand) if (f.name.contains(".") && !f.name.startsWith("Th.") && !f.name.startsWith("VM.")) byLast.computeIfAbsent(f.name.substring(f.name.lastIndexOf('.') + 1), k -> new ArrayList<>()).add(f);
    List<Fn> base = Stream.of("Th.stopped", "allocSlow", "Th.outside", "Th.inside").map(fns::get).toList();
    for (Fn f : base) f.gc = f.gcs = true;
    boolean first = true;
    for (int round = 1; ; round++) {
      int[] n = {0, 0};
      for (Fn f : hand) { boolean a0 = f.gc, a1 = f.gcs; runtime(f); if (f.gc != a0 || f.gcs != a1) n[0]++; }
      work.parallelStream().forEach(f -> {
        Flow w = new Flow(f, true, false, null);
        try { w.run(); } catch (RuntimeException x) { return; }
        boolean never = w.exit == null, gc = w.exit != null && w.exit.collected, tight = w.tight;
        boolean asks = f.asks;
        if (!asks) { Flow u = new Flow(f, false, false, null); u.run(); asks = u.lost; }
        if (never != f.never || w.relies && !f.relies || w.gcs && !f.gcs || gc != f.gc && gc || !tight && f.tight || !V.union(f.parts, w.from).equals(f.parts) || asks != f.asks) synchronized (n) { n[0]++; }
        f.asks = asks;
        if (never != f.never) synchronized (n) { n[1]++; }
        f.never = never; f.relies |= w.relies; f.gcs |= w.gcs; f.gc |= gc; f.tight &= tight; f.parts = V.union(f.parts, w.from);
      });
      if (verbose) System.out.println("round " + round + ": " + n[0]);
      // First which functions never come back: that decides about the rest.
      if (first && n[1] == 0) { first = false; for (Fn f : all) { f.gc = f.gcs = f.asks = f.relies = false; f.tight = true; f.parts = new BitSet(); } for (Fn f : base) f.gc = f.gcs = true; continue; }
      if (n[0] == 0) break;
      if (round > 300) { System.out.println("does not settle"); break; }
    }
    if (verbose) { System.out.println("of the runtime, only before an exception: " + hand.stream().filter(f -> f.gcs && !f.gc).map(f -> f.name).sorted().toList()); System.out.println("of the runtime, never: " + hand.stream().filter(f -> !f.gcs).map(f -> f.name).sorted().toList()); }
    List<String> out = new ArrayList<>();
    work.parallelStream().forEach(f -> { try { new Flow(f, f.asks, true, out).run(); } catch (RuntimeException x) { synchronized (out) { out.add(f.file + ": " + f.name + ": " + x); } } });
    // Only constructors may do that. The runtime's own code does not run any: nobody follows the objects there.
    for (Fn f : work) if (f.relies && !f.name.matches("\\w+\\.init(_.*)?")) out.add(f.file + ":" + f.line + ": " + f.name + ": does not ask whether its object is old, and is no constructor");
    for (Fn f : all) if (f.runtime) for (int i = f.from; i < f.to - 1; i++) if (f.toks[i].s.equals(".") && f.toks[i + 1].s.matches("init(_.*)?|.*_new")) out.add(f.file + ":" + f.toks[i].line + ": " + f.name + ": runs a constructor, or writes into an object without asking whether it is old");
    Collections.sort(out);
    out.stream().limit(Integer.getInteger("top", 60)).forEach(System.out::println);
    if (verbose) unknown.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(60).forEach(e -> System.out.println("unknown " + e.getKey() + " " + e.getValue()));
    System.out.printf("%d functions can collect and come back, %d collect only before an exception, %d never come back, %d need their arguments after a collection, %d return what their arguments hold%n", work.stream().filter(f -> f.gc).count(), work.stream().filter(f -> f.gcs && !f.gc).count(), work.stream().filter(f -> f.never).count(), work.stream().filter(f -> f.asks).count(), work.stream().filter(f -> f.tight && isRef(f.ret)).count());
    System.out.printf("%d functions write into the object that they get without asking whether it is old%n", work.stream().filter(f -> f.relies).count());
    System.out.printf("%d mistakes, %d functions could not be read, %.1f s%n", out.size() + late, bad, (System.nanoTime() - t0) / 1e9);
    if (System.getProperty("program") != null) stack(work, hand, System.getProperty("program"));
    if (Integer.getInteger("without") != null) without(work, Integer.getInteger("without"));
    System.exit(out.isEmpty() && bad == 0 && late == 0 ? 0 : 1);
  }
}
