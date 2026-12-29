// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
package tla2sany.semantic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

class SetOfLevelConstraints extends HashMap<SymbolNode, Integer> implements LevelConstants {
  // Implements a map mapping parameters to levels. An entry <p,x> in
  // the set means that p must have a level <= x.
  /*************************************************************************
  * In other words, this is a HashMap of elements whose key is a           *
  * SymbolNode and whose value is an int.  An entry in this table means    *
  * that the key/parameter must have a level <= the value/int.             *
  *************************************************************************/

  public SetOfLevelConstraints() { l = null; levels = null; number = 0; }

  /**
   * sTLA+: if this has a list, several nodes can have it, and nobody can change it. As in LevelNode.Params, the parameters stand in the list in the order in which they came, each with its level, and the map is only filled if somebody asks for more than that.
   */
  private final SymbolNode[] l; private final byte[] levels; private volatile boolean full; private static int last; private final int number;
  static final SetOfLevelConstraints NONE = new SetOfLevelConstraints(new SymbolNode[0], new byte[0]);
  private SetOfLevelConstraints(SymbolNode[] n, byte[] v) { l = n; levels = v; number = ++last; }
  final boolean shut() { return l != null; }
  private void open() { if (l != null) throw new IllegalStateException("constraints that several nodes have"); }
  private void fill() { if (l != null && !full) synchronized (this) { if (!full) { for (int i = 0; i < l.length; i++) super.put(l[i], Integer.valueOf(levels[i])); full = true; } } }
  @Override public Integer remove(Object param) { open(); return super.remove(param); }
  @Override public void clear() { open(); super.clear(); }
  @Override public int size() { return l != null ? l.length : super.size(); }
  @Override public boolean isEmpty() { return size() == 0; }
  @Override public Integer get(Object n) { fill(); return super.get(n); }
  @Override public boolean containsKey(Object n) { fill(); return super.containsKey(n); }
  @Override public java.util.Set<SymbolNode> keySet() { fill(); return super.keySet(); }
  @Override public java.util.Collection<Integer> values() { fill(); return super.values(); }
  @Override public java.util.Set<Map.Entry<SymbolNode, Integer>> entrySet() { fill(); return super.entrySet(); }
  /** Where a parameter stands, -1 if nowhere. */
  private static int at(SymbolNode[] l, int n, SymbolNode x) { for (int i = 0; i < n; i++) if (l[i] == x) return i; return -1; }
  static SetOfLevelConstraints of(SetOfLevelConstraints s) {
    if (s.l != null) return s; if (s.isEmpty()) return NONE; SymbolNode[] n = new SymbolNode[s.size()]; byte[] v = new byte[n.length]; int i = 0; for (Map.Entry<SymbolNode, Integer> e : s.entrySet()) { n[i] = e.getKey(); v[i++] = e.getValue().byteValue(); } return new SetOfLevelConstraints(n, v);
  }
  /** For two with a list: this one after `putAll`, or itself if nothing is new. */
  SetOfLevelConstraints with(SetOfLevelConstraints s) {
    if (s == this || s.l.length == 0) return this; if (l.length == 0) return s;
    final int at = LevelNode.Two.at(number, s.number, 0); final LevelNode.Two t = LevelNode.Two.ALL[at]; if (t != null && t.a == this && t.b == s) return (SetOfLevelConstraints) t.both;
    final SetOfLevelConstraints r = with(s.l, s.levels, 0); LevelNode.Two.ALL[at] = new LevelNode.Two(this, s, 0, r); return r;
  }
  /** This one after `put(n, level)` for each `n` in `s`. */
  SetOfLevelConstraints with(LevelNode.Params s, int level) {
    if (s.l.length == 0) return this;
    final int at = LevelNode.Two.at(number, s.number, level + 1); final LevelNode.Two t = LevelNode.Two.ALL[at]; if (t != null && t.a == this && t.b == s && t.level == level + 1) return (SetOfLevelConstraints) t.both;
    final SetOfLevelConstraints r = with(s.l, null, level); LevelNode.Two.ALL[at] = new LevelNode.Two(this, s, level + 1, r); return r;
  }
  private SetOfLevelConstraints with(SymbolNode[] s, byte[] v, int level) {
    final int k = l.length; SymbolNode[] n = null; byte[] w = null; int m = k; final boolean many = k > 8;
    for (int i = 0; i < s.length; i++) {
      final int x = v == null ? level : v[i]; int at = many && !containsKey(s[i]) ? -1 : at(l, k, s[i]);
      if (at >= 0) { if ((w == null ? levels[at] : w[at]) <= x) continue; if (w == null) w = Arrays.copyOf(levels, k + s.length); w[at] = (byte) x; continue; }
      if (n == null) n = Arrays.copyOf(l, k + s.length); if (w == null) w = Arrays.copyOf(levels, k + s.length); n[m] = s[i]; w[m++] = (byte) x;
    }
    return n == null && w == null ? this : new SetOfLevelConstraints(n == null ? l : m == n.length ? n : Arrays.copyOf(n, m), m == w.length ? w : Arrays.copyOf(w, m));
  }

  public SetOfLevelConstraints(Map<? extends SymbolNode, ? extends Integer> m) {
    super(m); l = null; levels = null; number = 0;
  }

  /**
   * This method adds <param, level> into this map. It subsumes
   * any existing one. 
   */
  @Override
  public final Integer put(SymbolNode param, Integer level) {
    open();
    int newLevel = level.intValue();
    Integer old = this.get(param);

    int oldLevel = (old == null) ? MaxLevel : old.intValue();
    super.put(param, Math.min(newLevel, oldLevel));
    return old;
  }
  
  /**
   * This method adds all of the elements of its argument "s" to this
   * map, in each case "subsuming" it with any constraint already
   * present for the same parameter if one is there.
   */
  @Override
  public final void putAll(Map<? extends SymbolNode, ? extends Integer> s) {
    for (Iterator<? extends SymbolNode> iter = s.keySet().iterator(); iter.hasNext(); ) {
      SymbolNode key = iter.next();
      this.put(key, s.get(key));
    }
  }
  
  @Override
  public final String toString() {
    StringBuffer sb = new StringBuffer("{ ");
    for (Iterator<SymbolNode> iter = this.keySet().iterator(); iter.hasNext(); ) {
      SymbolNode param = iter.next();
      sb.append(param.getName() + " -> " + this.get(param));
      if (iter.hasNext()) sb.append(", ");
    }
    sb.append("}");
    return sb.toString();
  }
}
