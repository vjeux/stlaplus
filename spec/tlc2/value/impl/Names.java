package tlc2.value.impl;

import java.util.*;
import util.UniqueString;

/**
 * The names of a record as they stand in the text of a specification: `[b |-> 1, a |-> 2]` has b and a. TLC makes the record like that and sorts it where it stands as soon as somebody compares it. Until then everybody can see the order of the text: in what is printed, in the members of its DOMAIN, and in which of its values fails first.
 *
 * Here such a record has its names and values in TLC's order from the beginning, and only its mark says that nobody has sorted it yet (`RecordValue.written`). Nothing in its lists ever moves, so nobody needs a lock to read a field while another worker sorts it. Whoever wants the order of the text asks for `RecordValue.snapshot`, which puts it back.
 *
 * All places with the same names in the same order have the same object. Those with the same names in any order have the same list `sorted`.
 *
 * `-Dstla.names=false`, for tests: all records are as TLC makes them. So are those of a specification with operators in Java that the user has brought, and with CommunityModules from an older release: these read both lists where they are (`Claims.brings`, `Claims.reads`).
 */
public final class Names {
  /** In the order of the text, and in TLC's. */ final UniqueString[] written, sorted; /** Where each one of the text stands in TLC's order. */ public final int[] to; /** Whether both are the same. */ public final boolean order; /** A number of its own. */ public final int number;
  private static final boolean ON = !"false".equals(System.getProperty("stla.names")); private static final Map<List<UniqueString>, Names> all = new HashMap<>(); private static final Map<List<UniqueString>, UniqueString[]> lists = new HashMap<>();
  private Names(final UniqueString[] n, final int[] to, final int number) {
    written = n; this.to = to; this.number = number; final UniqueString[] l = new UniqueString[n.length]; boolean b = true; for (int i = 0; i < n.length; i++) { l[to[i]] = n[i]; b &= to[i] == i; } order = b; final UniqueString[] had = lists.putIfAbsent(Arrays.asList(l), l); sorted = had != null ? had : l;
  }
  /** For the names of an expression. Null if one of them stands there twice: TLC fails while it sorts such a record, so it stays as TLC makes it. */
  public static synchronized Names of(final UniqueString[] n) {
    if (!ON || Claims.brings || Claims.reads) return null; Names x = all.get(Arrays.asList(n)); if (x != null) return x; final int[] to = new int[n.length]; for (int i = 0; i < n.length; i++) for (int j = 0; j < n.length; j++) { final int c = n[j].compareTo(n[i]); if (c < 0) to[i]++; else if (c == 0 && i != j) return null; }
    final UniqueString[] w = n.clone(); all.put(Arrays.asList(w), x = new Names(w, to, all.size() + 1)); return x;
  }
  /** The values as they stand in the text. */
  Value[] back(final Value[] l) { final Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = l[to[i]]; return r; }
  /** Whether nobody can see a difference between two records that nobody has sorted yet, if they have the same names and values. Null stands for a record that TLC has made with its names in order. */
  public static boolean alike(final Names a, final Names b) { return a == b || (a == null || a.order) && (b == null || b.order); }
}
