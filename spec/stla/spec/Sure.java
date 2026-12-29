package stla.spec;

import java.util.*;

/**
 * Which questions of a predicate about a step can't come any more once all next states of its first state have been made by code. A fair action is mostly a part of the next-state relation, so the code of the actions has made the same tests before, at the
 * same conditions. If it has not asked, nobody has to ask there again.
 *
 * Each value gets a number by what it is computed from, so the same value has the same number in all pieces of code. At a question of an action, the conditions on the way to it can't all hold together: that is a fact about each state that the code has done alone.
 * A question of a predicate that has all conditions of a fact on its way never comes.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: only what can ask is worked out while the next states are made, and only to ask there; what is known at that place decides most of it.
 */
final class Sure {
  /** Kinds of values that no instruction has: a word of the states, the number of a round, a cell in a loop, one of two values, a call and what it is about, a result of it, and that a loop is in one of its rounds. */
  private static final int INPUT = 100, INDEX = 101, FRESH = 102, EITHER = 103, CALLS = 104, RESULT = 105, ROUND = 106;
  /** With more values or facts than this, all other questions stay. */
  private static final int MOST = 1 << 20, FACTS = 1 << 16;
  private int n = 1; private int[] op = new int[1024], x = new int[1024], y = new int[1024], z = new int[1024]; private long[] k = new long[1024]; private boolean[] bool = new boolean[1024]; { op[0] = -1; } // 0 is no value
  private int[] table = new int[4096];
  private static int hash(int o, int a, int b, int c, long v) { long h = (((o * 31L + a) * 0x9e3779b97f4a7c15L ^ b) * 0x9e3779b97f4a7c15L ^ c) * 0x9e3779b97f4a7c15L ^ v * 0x9e3779b97f4a7c15L; return (int) (h ^ h >>> 32); }
  @SuppressWarnings("serial") private static final class Many extends RuntimeException { Many() { super(null, null, false, false); } }
  /** The number of a value. */
  private int id(int o, int a, int b, int c, long v) {
    if ((o == Code.ADD || o == Code.MUL || o == Code.AND || o == Code.OR || o == Code.XOR || o == Code.EQ) && a > b) { int t = a; a = b; b = t; }
    if (o == Code.ADD || o == Code.OR || o == Code.XOR) { if (zero(a)) return b; if (zero(b)) return a; } if ((o == Code.SUB || o == Code.SHL || o == Code.SHR) && zero(b)) return a; if ((o == Code.PICK || o == EITHER) && b == c) return b;
    if (o == Code.PICK) o = EITHER;
    int m = table.length - 1, q = hash(o, a, b, c, v) & m; for (int i; (i = table[q]) != 0; q = q + 1 & m) if (op[i] == o && x[i] == a && y[i] == b && z[i] == c && k[i] == v) return i;
    if (n >= MOST) throw new Many(); if (n == op.length) { int w = n * 2; op = Arrays.copyOf(op, w); x = Arrays.copyOf(x, w); y = Arrays.copyOf(y, w); z = Arrays.copyOf(z, w); k = Arrays.copyOf(k, w); bool = Arrays.copyOf(bool, w); }
    int r = n++; op[r] = o; x[r] = a; y[r] = b; z[r] = c; k[r] = v; table[q] = r;
    bool[r] = o == Code.EQ || o == Code.LT || o == CALLS || o == Code.CONST && (v == 0 || v == 1) || (o == Code.OR || o == Code.XOR) && bool[a] && bool[b] || o == Code.AND && (bool[a] || bool[b]) || o == EITHER && bool[b] && bool[c];
    if (n * 2 > table.length) { table = new int[table.length * 2]; m = table.length - 1; for (int i = 1; i < n; i++) { q = hash(op[i], x[i], y[i], z[i], k[i]) & m; while (table[q] != 0) q = q + 1 & m; table[q] = i; } }
    return r;
  }
  private boolean zero(int i) { return op[i] == Code.CONST && k[i] == 0; }
  private boolean one(int i) { return op[i] == Code.CONST && k[i] == 1; }
  private int fresh() { return id(FRESH, 0, 0, 0, n); }

  /**
   * What holds at the present place: twice the number of a value, and 1 more if it is not 0. `need`: that is so because the code has asked otherwise. A fact doesn't need these: where the conditions in front of such a question hold, and it has not come, this holds, too.
   */
  private int[] path = new int[256]; private boolean[] need = new boolean[256]; private int deep; /** Whether something is in `path`, by what stands there. */ private boolean[] has = new boolean[4096];
  /** How many places in `path` are against something in front of them: then nobody ever comes here. */
  private int against; private boolean[] no = new boolean[256];
  private void add(int i, boolean yes, boolean from) {
    boolean wrong = op[i] == Code.CONST && k[i] != 0 != yes; if (op[i] == Code.CONST && !wrong) return;
    if (!wrong) switch (op[i]) {
      case Code.XOR: if (one(y[i]) && bool[x[i]]) { add(x[i], !yes, from); return; } if (one(x[i]) && bool[y[i]]) { add(y[i], !yes, from); return; } break;
      case Code.EQ: if (zero(y[i]) && bool[x[i]]) { add(x[i], !yes, from); return; } if (zero(x[i]) && bool[y[i]]) { add(y[i], !yes, from); return; } break;
      case Code.AND: if (yes && bool[x[i]] && bool[y[i]]) { add(x[i], true, from); add(y[i], true, from); return; } break;
      case Code.OR: if (!yes) { add(x[i], false, from); add(y[i], false, from); return; } break;
      case EITHER: {
        int a = y[i], b = z[i]; if (yes ? zero(b) : op[b] == Code.CONST && !zero(b)) { add(x[i], true, from); add(a, yes, from); return; }
        if (yes ? zero(a) : op[a] == Code.CONST && !zero(a)) { add(x[i], false, from); add(b, yes, from); return; } break;
      }
      default:
    }
    put(i * 2 + (yes ? 1 : 0), from, wrong);
  }
  private void put(int l, boolean from, boolean wrong) {
    if (deep == path.length) { path = Arrays.copyOf(path, deep * 2); need = Arrays.copyOf(need, deep * 2); no = Arrays.copyOf(no, deep * 2); }
    if (l >= has.length) has = Arrays.copyOf(has, l * 2); if (has[l]) return; has[l] = true; path[deep] = l; need[deep] = from; if (no[deep++] = wrong || has[l ^ 1]) against++;
  }
  private void back(int d) { while (deep > d) { has[path[--deep]] = false; if (no[deep]) against--; } }

  /** The facts, by the last of their conditions. */
  private final Map<Integer, List<int[]>> never = new HashMap<>(); private int facts; private boolean full, making;
  /** What the questions of the last predicate that can still come are about: the numbers of those that TLC has to answer. */
  final Set<Long> open = new HashSet<>();
  /** The questions of the last predicate that never come. */
  private final Set<Code.Ins> gone = Collections.newSetFromMap(new IdentityHashMap<>());
  /** Number of the functions that are called. */ private final Map<Function, Integer> functions = new IdentityHashMap<>();
  /**
   * The code of an action, for a state with so many words. Where one code is for all members of a group (`Engine.Group`), one more input says which one it is. That is nothing that a predicate knows, so a fact that needs it never helps; any other fact holds, since there is at least one member.
   */
  void made(Code c, int words) { if (full || !seen.add(c)) return; making = true; try { run(c, words); } catch (Many e) { full = true; } }
  private final Set<Code> seen = Collections.newSetFromMap(new IdentityHashMap<>());
  /** For tests, `-Dstla.compile.sure=false`: every question stays. */ private static final boolean SURE = !"false".equals(System.getProperty("stla.compile.sure"));
  /**
   * What is left of a predicate if nobody needs its result, only the questions that can still come; null if there is none. The first inputs are the words of the state. What comes out may only run on a state that the code has done alone.
   */
  Code asks(Code c) {
    making = false; gone.clear(); open.clear(); if (SURE) try { run(c, c.inputs); } catch (Many e) { }
    Code r = new Code(c.inputs, Integer.MAX_VALUE); r.regs = c.regs; r.reasons.addAll(c.reasons); r.terms = c.terms; r.looks = c.looks; copy(c.all, r.all); Clean.drop(r); return any(r.all) ? r : null;
  }
  /** Whether something asks. A loop can stay where nothing does any more: it still finds out when it ends. */
  private static boolean any(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) if (i.op == Code.ASK || any(i.yes) || any(i.no)) return true; return false; }
  private void copy(Code.Text l, Code.Text to) {
    for (Code.Ins i = l.first; i != null; i = i.next) {
      if (i.op == Code.RESULT) continue;
      if (i.op == Code.IF) { if (over(i.yes)) { if (i.no != null) copy(i.no, to); continue; } if (over(i.no)) { if (i.yes != null) copy(i.yes, to); continue; } }
      Code.Ins n = new Code.Ins(i.op, i.to, i.a, i.b, i.c, i.k); n.in = i.in; n.f = i.f; if (i.yes != null) copy(i.yes, n.yes = new Code.Text()); if (i.no != null) copy(i.no, n.no = new Code.Text()); to.add(n);
    }
  }
  /** Whether nobody ever comes to this block: it ends with a question that never comes, and has no other one. */
  private boolean over(Code.Text l) { return l != null && Code.ends(l) && gone.contains(l.last) && all(l); }
  private boolean all(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) if (i.op == Code.ASK && !gone.contains(i) || !all(i.yes) || !all(i.no)) return false; return true; }

  private int rounds;
  private void run(Code c, int words) { int[] v = new int[c.regs]; for (int i = 1; i < c.inputs; i++) v[i] = i <= words ? id(INPUT, 0, 0, 0, i) : fresh(); rounds = 0; back(0); against = 0; walk(c.all, v); }
  /** Goes through a list; `v` has the number of the value in each register. False if it ends with a question. */
  private boolean walk(Code.Text l, int[] v) {
    if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) switch (i.op) {
      case Code.CONST: v[i.to] = id(Code.CONST, 0, 0, 0, i.k); break;
      case Code.ASK: ask(i); return false;
      case Code.EMIT: case Code.RESULT: case Code.RETURN: break;
      case Code.MOVE: v[(int) i.k] = v[i.a]; break;
      case Code.TRY: { int d = deep; walk(i.yes, v.clone()); back(d); break; }
      case Code.CALL: { Integer f = functions.get(i.f); if (f == null) functions.put(i.f, f = functions.size()); int h = 0; for (int r : i.in) h = id(CALLS, h, v[r], 1, 0); v[i.to] = id(CALLS, h, 0, 0, f); for (int j = 0; j < i.f.results; j++) v[i.a + j] = id(RESULT, v[i.to], 0, 0, j); break; }
      // A fact about one round is one about each of them, so the same number in another loop with as many rounds has it, too. What is written in the loop can be anything at its start and behind it. If the loop can end early, it says nothing about a round that may not have come: what ends it is a condition that no other loop has.
      case Code.LOOP: { int s = id(INDEX, v[i.a], 0, 0, rounds), d = deep; int[] m = writes(i.yes, null); for (int r : m) v[r] = fresh(); v[i.to] = s; put(id(ROUND, s, 0, 0, 0) * 2 + 1, false, false); if (i.b > 0) put((v[i.b] = fresh()) * 2, false, false); rounds++; walk(i.yes, v); rounds--; back(d); for (int r : m) v[r] = fresh(); break; }
      case Code.IF: {
        int c = v[i.a], d = deep; int[] r = writes(i.yes, i.no), was = new int[r.length], a = new int[r.length]; for (int j = 0; j < r.length; j++) was[j] = v[r[j]];
        add(c, true, false); boolean p = walk(i.yes, v); back(d); for (int j = 0; j < r.length; j++) { a[j] = v[r[j]]; v[r[j]] = was[j]; }
        add(c, false, false); boolean q = walk(i.no, v); back(d);
        for (int j = 0; j < r.length; j++) { int b = v[r[j]]; v[r[j]] = !p ? b : !q ? a[j] : a[j] == 0 || b == 0 ? 0 : id(EITHER, c, a[j], b, 0); }
        if (!p && !q) return false; if (!p) add(c, false, true); else if (!q) add(c, true, true); break;
      }
      case Code.PICK: v[i.to] = id(EITHER, v[i.a], v[i.b], v[i.c], 0); break;
      case Code.COUNT: v[i.to] = id(Code.COUNT, v[i.a], 0, 0, 0); break;
      case Code.AT: v[i.to] = id(Code.AT, v[i.a], 0, 0, i.k); break;
      default: v[i.to] = id(i.op, v[i.a], v[i.b], 0, i.op == Code.LOOK || i.op == Code.READ || i.op == Code.FIELD ? i.k : 0);
    }
    return true;
  }
  /** The registers that lists write to, in order. Each list is looked at once, however many others are around it: actions have more than a hundred thousand instructions, forty deep. */
  private final Map<Code.Text, int[]> moves = new IdentityHashMap<>(); private static final int[] NONE = {};
  private int[] writes(Code.Text a, Code.Text b) { return join(moves(a), moves(b)); }
  private int[] moves(Code.Text l) {
    if (l == null) return NONE; int[] r = moves.get(l); if (r != null) return r; r = NONE; int[] own = new int[4]; int n = 0;
    for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.MOVE) { if (n == own.length) own = Arrays.copyOf(own, n * 2); own[n++] = (int) i.k; } if (i.yes != null || i.no != null) r = join(r, writes(i.yes, i.no)); }
    if (n > 0) { Arrays.sort(own, 0, n); int k = 0; for (int i = 0; i < n; i++) if (i == 0 || own[i] != own[i - 1]) own[k++] = own[i]; r = join(r, Arrays.copyOf(own, k)); } moves.put(l, r); return r;
  }
  /** What is in one of two such lists. */
  private static int[] join(int[] a, int[] b) { if (a.length == 0) return b; if (b.length == 0) return a; int[] r = new int[a.length + b.length]; int i = 0, j = 0, n = 0; while (i < a.length || j < b.length) { int x = i < a.length ? a[i] : Integer.MAX_VALUE, y = j < b.length ? b[j] : Integer.MAX_VALUE; r[n++] = Math.min(x, y); if (x <= y) i++; if (y <= x) j++; } return n == r.length ? r : Arrays.copyOf(r, n); }
  private void ask(Code.Ins i) {
    if (making) {
      int c = 0; for (int j = 0; j < deep; j++) if (!need[j]) c++; if (against > 0 || c == 0) return; if (++facts > FACTS) throw new Many();
      int[] q = new int[c]; c = 0; for (int j = 0; j < deep; j++) if (!need[j]) q[c++] = path[j]; never.computeIfAbsent(q[c - 1], w -> new ArrayList<>()).add(q); return;
    }
    if (against > 0) { gone.add(i); return; }
    for (int j = 0; j < deep; j++) { List<int[]> l = never.get(path[j]); if (l != null) next: for (int[] q : l) { for (int w : q) if (!(w < has.length && has[w])) continue next; gone.add(i); return; } }
    if (deep > 0) { int c = path[deep - 1] >> 1, a = op[c] == Code.EQ ? op[x[c]] == Code.LOOK ? x[c] : op[y[c]] == Code.LOOK ? y[c] : 0 : 0; if (a != 0) open.add(k[a]); }
  }
}
