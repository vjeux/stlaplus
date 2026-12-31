package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/**
 * Writes a next state as a row: the words that {@link Shape#write} would make of its values, but from the words of the code and without the
 * values. The code may describe a value in another way than the row: a constant, a set with another list, a tuple whose length is known.
 * `of` answers false if the state has no place in the row; then somebody has to look at the state itself.
 */
final class Fit {
  static final int COPY = 0, CONST = 1, MAP = 2, MOST = 3, SAME = 4, BEHIND = 5, RANGE = 6, BOX = 7, SPREAD = 8, /** A place in another list. */ OTHER = 9, /** A number that has to be in a range. */ LIMIT = 10;
  private int[] p = new int[32]; private int n;
  private long[] consts = new long[8]; private int m;
  private final List<int[]> maps = new ArrayList<>();
  /** Values that become numbers, as descriptions on the words from 0 on. Only for rows that move to other forms: the code makes such numbers itself. */
  private final List<V> boxes = new ArrayList<>(); private final boolean box; private final Kept kept; private long[] part = new long[8];
  /** Words of the row. */
  final int words;

  /** Whether it makes numbers of values: then only one thread may use it. */ boolean makes() { return !boxes.isEmpty(); }
  /** Whether word `i` of the row is always a value that stands in `q` as it is, and there each one is the first form of its class. */
  boolean plain(int i, Pack q) { for (int j = 0; j < n; j += length(j)) if (p[j] == COPY && p[j + 2] == i) return q.plain(p[j + 1]); return false; }
  private int length(int j) { switch (p[j]) { case COPY: case CONST: case MOST: case SAME: case RANGE: return 3; case MAP: case LIMIT: return 4; case SPREAD: case OTHER: return 6; case BOX: return 7; default: return 5; } }
  /** Null if no state of this form can be written, or if a value would have to be kept as it is. */
  static Fit of(V[] state, Shape[] shapes, Kept kept) { return of(state, shapes, kept, false); }
  /** `box`: whether a value of any form can become a number. */
  static Fit of(V[] state, Shape[] shapes, Kept kept, boolean box) { try { return new Fit(state, shapes, kept, box); } catch (Code.Ask e) { return null; } }
  private Fit(V[] state, Shape[] shapes, Kept kept, boolean box) {
    this.kept = kept; this.box = box;
    int[] from = {0}, to = {0};
    for (int i = 0; i < state.length; i++) add(state[i], shapes[i], from, to, kept, -1, 0);
    words = to[0];
  }
  /** For a report: which variable it is that can't be written, and what the code and the row have for it. */
  static String why(V[] state, Shape[] shapes, Kept kept) {
    for (int i = 0; i < state.length; i++) { V[] v = {state[i]}; Shape[] s = {shapes[i]}; Fit f = of(v, s, kept); boolean good = f != null; if (good) try { f.steps(); } catch (Code.Ask x) { good = false; } if (!good) return "the code has " + show(state[i]) + " for " + tlc2.tool.TLCState.Empty.getVars()[i].getName() + ", and the row has " + show(shapes[i]); } return "a state that has no place in the row";
  }
  private static String show(V v) { StringBuilder b = new StringBuilder(); if (v instanceof V.Known) b.append(((V.Known) v).v); else { b.append(v.getClass().getSimpleName()); V[] l = v instanceof V.Fcn ? ((V.Fcn) v).vals : v instanceof V.Seq ? ((V.Seq) v).vals : v instanceof V.Few ? ((V.Few) v).vals : new V[0]; if (v instanceof V.Set) { b.append(((V.Set) v).list.length); if (((V.Set) v).list.length > 60) b.append(java.util.Arrays.toString(java.util.Arrays.copyOf(((V.Set) v).list, 5))); } String had = ""; b.append(l.length > 0 ? "(" : ""); for (int i = 0; i < l.length; i++) { String s = show(l[i]); if (!s.equals(had)) b.append(i > 0 ? ", " : "").append(s); had = s; } b.append(l.length > 0 ? ")" : ""); } return b.length() > 160 ? b.substring(0, 160) + "..." : b.toString(); }
  private static final String[] KINDS = {"Int", "Bool", "Str", "Mod", "Fcn", "Set", "Held", "Seq", "Range", "Any", "Place", "Few", "Each"};
  private static String show(Shape s) { if (s == null) return "nothing"; StringBuilder b = new StringBuilder(KINDS[s.kind]); if (s.list != null && s.kind != Shape.FCN) b.append(s.list.length); String had = ""; if (s.parts != null) { b.append("("); for (int i = 0; i < s.parts.length; i++) { String t = show(s.parts[i]); if (!t.equals(had)) b.append(i > 0 ? ", " : "").append(t); had = t; } b.append(")"); } return b.length() > 160 ? b.substring(0, 160) + "..." : b.toString(); }
  private void op(int... l) { if (n + l.length > p.length) p = Arrays.copyOf(p, p.length * 2); for (int x : l) p[n++] = x; }
  /** A constant, but 0 in an element behind the end of its sequence: `len` is the word with the length, `at` the place of the element. */
  private void constant(long k, int to, int len, int at) {
    if (m == consts.length) consts = Arrays.copyOf(consts, m * 2);
    consts[m] = k; if (len < 0) op(CONST, m++, to); else op(BEHIND, m++, to, len, at);
  }
  private static Code.Ask no() { return new Code.Ask("a value that has no place in the row"); }

  private void add(V v, Shape s, int[] from, int[] to, Kept kept, int len, int at) {
    if (s == null || s.holds() || v instanceof V.Held) throw no();
    if (v instanceof V.Any) { if (s.kind != Shape.ANY) throw no(); op(COPY, from[0]++, to[0]++); return; }
    if (v instanceof V.Known) {
      long[] r = new long[s.words()];
      if (!s.write(((V.Known) v).v, r, new int[1], kept)) throw no();
      for (long k : r) constant(k, to[0]++, len, at);
      return;
    }
    switch (s.kind) {
      case Shape.ONE: {
        if (!(v instanceof V.Place)) throw no(); Value[] l = ((V.Place) v).list; if (kept.terms.lists.same(l, s.list)) { op(COPY, from[0]++, to[0]++); return; }
        maps.add(kept.terms.lists.places(l, s.list)); op(OTHER, from[0]++, to[0]++, maps.size() - 1, len, at); return;
      }
      case Shape.INT: if (!(v instanceof V.Int)) throw no(); if (((V.Int) v).lo < s.lo || ((V.Int) v).hi > s.hi) op(LIMIT, from[0], (int) s.lo, (int) s.hi); op(COPY, from[0]++, to[0]++); return;
      case Shape.BOOL: if (!(v instanceof V.Bool)) throw no(); op(COPY, from[0]++, to[0]++); return;
      case Shape.STR: if (!(v instanceof V.Str)) throw no(); op(COPY, from[0]++, to[0]++); return;
      case Shape.MOD: if (!(v instanceof V.Mod) || ((V.Mod) v).type != s.type) throw no(); op(COPY, from[0]++, to[0]++); return;
      case Shape.ANY: { if (!box) throw no(); int k = V2.words(v); boxes.add(V2.renumber(v, new int[1])); if (part.length < k) part = new long[k]; op(BOX, from[0], to[0]++, boxes.size() - 1, k, len, at); from[0] += k; return; }
      case Shape.RANGE: if (!(v instanceof V.Range)) throw no(); op(RANGE, from[0], to[0]); from[0] += 2; to[0] += 2; return;
      case Shape.SET: {
        if (!(v instanceof V.Set)) throw no();
        Value[] l = ((V.Set) v).list;
        int wide = ((V.Set) v).w.length, room = s.words(); if (l == s.list || V2.same(l, s.list)) { for (int i = 0; i < room; i++) op(COPY, from[0]++, to[0]++); return; }
        maps.add(kept.terms.lists.places(l, s.list)); if (wide == 1 && room == 1) op(MAP, from[0]++, to[0]++, maps.size() - 1); else { op(SPREAD, from[0], wide, to[0], room, maps.size() - 1); from[0] += wide; to[0] += room; } return;
      }
      case Shape.SETS: {
        if (!(v instanceof V.Few) || !((V.Few) v).row() || len >= 0) throw no(); V[] l = ((V.Few) v).vals; int k = from[0]++; if (l.length > s.most) op(MOST, k, s.most); op(COPY, k, to[0]++);
        // In a longer list the bits stand in the same order, and so do the members. Behind the last one there are zeros, which stay zeros.
        for (int i = 0; i < l.length; i++) { if (i >= s.most) { from[0]++; continue; } if (!(l[i] instanceof V.Set)) throw no(); Value[] m = ((V.Set) l[i]).list; if (kept.terms.lists.same(m, s.list)) { op(COPY, from[0]++, to[0]++); continue; } maps.add(kept.terms.lists.places(m, s.list)); op(MAP, from[0]++, to[0]++, maps.size() - 1); }
        for (int i = l.length; i < s.most; i++) constant(0, to[0]++, -1, 0); return;
      }
      case Shape.SEQ: {
        int room = s.parts.length;
        if (v instanceof V.Seq) {
          V[] l = ((V.Seq) v).vals; int k = from[0]++; op(MOST, k, room); op(COPY, k, to[0]++);
          // Elements for which the row has no room: the length says that they are not there.
          for (int i = 0; i < l.length; i++) if (i < room && s.parts[i] != null) add(l[i], s.parts[i], from, to, kept, k, i); else { if (i < room) op(MOST, k, 0); from[0] += V2.words(l[i]); }
          for (int i = l.length; i < room; i++) zeros(s.parts[i], to);
          return;
        }
        if (!(v instanceof V.Fcn) || ((V.Fcn) v).kind != V.TUPLE) throw no();
        V[] l = ((V.Fcn) v).vals; if (l.length > room) throw no();
        constant(l.length, to[0]++, len, at);
        for (int i = 0; i < l.length; i++) add(l[i], s.parts[i], from, to, kept, len, at);
        for (int i = l.length; i < room; i++) zeros(s.parts[i], to);
        return;
      }
      default: {
        if (v instanceof V.Seq) {
          V[] l = ((V.Seq) v).vals; if (s.form != V.TUPLE || l.length < s.parts.length || len >= 0) throw no();
          int k = from[0]++; op(SAME, k, s.parts.length);
          for (int i = 0; i < l.length; i++) if (i < s.parts.length) add(l[i], s.parts[i], from, to, kept, -1, 0); else from[0] += V2.words(l[i]);
          return;
        }
        if (!(v instanceof V.Fcn)) throw no();
        V.Fcn f = (V.Fcn) v;
        if (f.kind != s.form || f.vals.length != s.parts.length || f.kind != V.TUPLE && !V2.same(f.dom, s.list)) throw no();
        for (int i = 0; i < f.vals.length; i++) add(f.vals[i], s.parts[i], from, to, kept, len, at);
      }
    }
  }
  private void zeros(Shape s, int[] to) { if (s != null) for (int i = s.words(); i > 0; i--) constant(0, to[0]++, -1, 0); }

  /** The steps one by one, for those who write code for them. `from` and `to` count the words of the state and of the row from 0; -1 for none. */
  static final class Step { int kind, from = -1, to = -1, limit, place, least; long k; int[] map; }
  List<Step> steps() {
    List<Step> l = new ArrayList<>();
    for (int i = 0; i < n; ) {
      Step s = new Step(); s.kind = p[i]; l.add(s);
      switch (p[i]) {
        case COPY: s.from = p[i + 1]; s.to = p[i + 2]; i += 3; break;
        case CONST: s.k = consts[p[i + 1]]; s.to = p[i + 2]; i += 3; break;
        case MAP: s.from = p[i + 1]; s.to = p[i + 2]; s.map = maps.get(p[i + 3]); i += 4; break;
        case MOST: case SAME: s.from = p[i + 1]; s.limit = p[i + 2]; i += 3; break;
        case RANGE: s.from = p[i + 1]; s.to = p[i + 2]; i += 3; break;
        case LIMIT: s.from = p[i + 1]; s.least = p[i + 2]; s.limit = p[i + 3]; i += 4; break;
        case BOX: case SPREAD: case OTHER: throw no();
        default: s.k = consts[p[i + 1]]; s.to = p[i + 2]; s.from = p[i + 3]; s.place = p[i + 4]; i += 5;
      }
    }
    return l;
  }

  /** The words of the state begin at `from`, those of the row at `to`. */
  boolean of(long[] w, int from, long[] row, int to) {
    for (int i = 0; i < n; ) switch (p[i]) {
      case COPY: row[to + p[i + 2]] = w[from + p[i + 1]]; i += 3; break;
      case CONST: row[to + p[i + 2]] = consts[p[i + 1]]; i += 3; break;
      case MAP: { int[] t = maps.get(p[i + 3]); long r = 0; for (long b = w[from + p[i + 1]]; b != 0; b &= b - 1) { int k = t[Long.numberOfTrailingZeros(b)]; if (k < 0) return false; r |= 1L << k; } row[to + p[i + 2]] = r; i += 4; break; }
      case SPREAD: {
        int[] t = maps.get(p[i + 5]); int q = to + p[i + 3]; for (int j = 0; j < p[i + 4]; j++) row[q + j] = 0;
        for (int j = 0; j < p[i + 2]; j++) for (long b = w[from + p[i + 1] + j]; b != 0; b &= b - 1) { int k = t[j * V.EACH + Long.numberOfTrailingZeros(b)]; if (k < 0) return false; row[q + k / V.EACH] |= 1L << k % V.EACH; }
        i += 6; break;
      }
      case OTHER: { int k = 0; if (p[i + 4] < 0 || p[i + 5] < w[from + p[i + 4]]) { k = maps.get(p[i + 3])[(int) w[from + p[i + 1]]]; if (k < 0) return false; } row[to + p[i + 2]] = k; i += 6; break; }
      case MOST: if (w[from + p[i + 1]] > p[i + 2]) return false; i += 3; break;
      case LIMIT: if (w[from + p[i + 1]] < p[i + 2] || w[from + p[i + 1]] > p[i + 3]) return false; i += 4; break;
      case SAME: if (w[from + p[i + 1]] != p[i + 2]) return false; i += 3; break;
      case RANGE: { long lo = w[from + p[i + 1]], hi = w[from + p[i + 1] + 1]; row[to + p[i + 2]] = lo > hi ? 1 : lo; row[to + p[i + 2] + 1] = lo > hi ? 0 : hi; i += 3; break; }
      case BOX: { long r = 0; if (p[i + 5] < 0 || p[i + 6] < w[from + p[i + 5]]) { System.arraycopy(w, from + p[i + 1], part, 0, p[i + 4]); r = kept.terms.of(V2.build(boxes.get(p[i + 3]), part, kept)); } row[to + p[i + 2]] = r; i += 7; break; }
      default: row[to + p[i + 2]] = p[i + 4] < w[from + p[i + 3]] ? consts[p[i + 1]] : 0; i += 5;
    }
    return true;
  }
}
