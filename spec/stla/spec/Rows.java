package stla.spec;

/**
 * The rows of the states, the number of the row that each of them came from, and the table that finds them: see {@link Store}. All of it stands in {@link Blocks} outside of the heap, and {@link Loop} works on it by the addresses here.
 *
 * A row has `width` words, and the first `key` ones of them are compared. If that is not all of them, the others stand in a block of their own: nobody goes on from a state that is done, and then only what is compared is needed. So their memory can go back while the search goes on.
 *
 * What nobody has written yet is 0. For a source, that stands for a row without a state: so nothing has to be written down for rows that several workers leave free.
 */
final class Rows {
  /** So many rows there can be: each number has 32 bits, and one bit less for what else has to fit into it. */ static final long MOST = 1 << 30;
  private long limit; final int width, key; private final Blocks first, rest, from; private Blocks table; private long places; private int shift; private long rooms;
  private Rows(int width, int key, Blocks f, Blocks r, Blocks p) { this.width = width; this.key = key; first = f; rest = r; from = p; }
  /** Room for no rows yet, and a table with so many places. `most`: the bytes that all of it may have at most. Null if there is no memory for that. */
  static Rows of(int width, int key, long places, long most) {
    // One of the kinds could take nearly all of it. That is only a number of addresses.
    for (long n = Math.min(MOST, most / (8L * key + 4) + Store.PART); ; n /= 4) {
      Blocks f = Blocks.of(n * 8 * key), r = width == key ? null : Blocks.of(n * 8 * (width - key)), p = Blocks.of(n * 4); Rows x = new Rows(width, key, f, r, p); x.limit = n; if (f != null && p != null && (width == key || r != null)) { if (x.table(places)) return x; n = 0; }
      // Somebody can have told the system to give out few addresses (`ulimit -v`).
      x.leave(); if (n < Store.PART) return null;
    }
  }
  /** Gives everything back; once is enough. */
  void leave() { if (first != null) first.leave(); if (rest != null) rest.leave(); if (from != null) from.leave(); if (table != null) table.leave(); }

  // ---------------------------------------------------------------- memory

  /** How many rows there is memory for. */ long rooms() { return rooms; }
  /** What `n` rows need, and a table with so many places, in bytes. */
  static long needs(long n, int width, long places) { return n * (8L * width + 4) + places * 8; }
  /** Memory for `n` rows; false if there is not so much. */
  boolean room(long n) {
    if (n <= rooms) return true; if (n > limit) return false; if (!first.upto(n * 8 * key) || rest != null && !rest.upto(n * 8 * (width - key)) || !from.upto(n * 4)) return false; rooms = n; return true;
  }
  /** The words that are not compared go for the rows from `a` to `b`, as far as they have not gone before: each time `b` is larger. */
  void less(long a, long b) { if (rest == null) return; long from = Blocks.units(Math.max(less, a * 8 * (width - key))), n = rest.drop(from, b * 8 * (width - key)); gone += n; less = from + n; }
  private long less, gone; /** So many bytes have gone in this way. */ long gone() { return gone; }
  /** Nobody needs the rows from `a` to `b` any more. Nobody may say that twice of a row: then more memory would go back than there is. */
  void drop(long a, long b) { first.drop(a * 8 * key, b * 8 * key); if (rest != null) rest.drop(Math.max(less, a * 8 * (width - key)), b * 8 * (width - key)); }

  /** Writes the words that are not compared of `n` rows, from row `k` on, into `to`. */
  interface Rest { void write(int k, int n, long[] to); }
  /** So many rows are read and written at once there. */ static final int SOME = 1024;
  /** How many bytes of a row's other words nobody needs, with rows of so many words, if those from `fat` to `thin` have none of them any more. */
  long none(int width, int fat, int thin) { return Math.max(0, (thin * 8L * (width - key) & -Blocks.UNIT) - Blocks.units(fat * 8L * (width - key))); }
  /**
   * Rows with `width` words, more than now, for the first `size` ones. What is compared, where each row came from and the table are the same as here, and stay where they are; `m` writes the other words. These move into a longer block, some rows at a time, and the memory of the old ones goes back at once.
   * So this takes hardly more than what the longer rows need in the end. The rows from `fat` to `thin` have no such words. Null if there is not so much memory: then nothing has changed. After that, nobody may use this object any more.
   */
  Rows longer(int width, int size, int fat, int thin, Rest m) {
    int had = this.width - key, now = width - key; long[] w = new long[SOME * now]; long most = limit; Blocks b; while ((b = Blocks.of(most * 8 * now)) == null) { most /= 4; if (most < rooms) return null; }
    long end = Blocks.units(rooms * 8 * now), none = none(width, fat, thin), more = end - none - (rest == null ? 0 : rest.counted()), beside = Blocks.PIECE + 2 * Blocks.UNIT + 8L * w.length;
    // All of it is there and counts before anything has moved: from then on there is no way back.
    Rows r = new Rows(width, key, first, b, from); if (!Blocks.take(more + beside)) { b.leave(); return null; } b.counted(end, none); r.limit = most; r.table = table; r.places = places; r.shift = shift; r.rooms = rooms; r.gone = none; if (none > 0) r.less = thin * 8L * now & -Blocks.UNIT; long done = 0;
    for (int k = 0; k < size; ) {
      if (k >= fat && k < thin) { k = thin; continue; } int n = Math.min(SOME, (k < fat ? Math.min(fat, size) : size) - k); m.write(k, n, w); r.rest(w, k, n); k += n;
      long to = k * 8L * had & -Blocks.UNIT; if (to - done >= Blocks.PIECE) { rest.lose(done, to); done = to; }
    }
    if (rest != null) rest.lose(); Blocks.back(beside); return r;
  }

  // ---------------------------------------------------------------- rows

  /** Where they stand, for the code. */
  void tell(long[] w) { w[Loop.TABLE] = table.at; w[Loop.ROWS] = first.at; w[Loop.REST] = rest == null ? 0 : rest.at; w[Loop.FROMS] = from.at; w[Loop.SHIFT] = shift; w[Loop.MASK] = places - 1; }
  int from(int k) { return Machine.get32(from.at + 4L * k) + NONE; }
  void from(int k, int row) { Machine.put32(from.at + 4L * k, row - NONE); }
  /** The source of a row without a state. In memory, all of them are so much larger. */ static final int NONE = -3;
  /** The words of a row, to an array and from it. */
  void get(int k, long[] to, int at) { Machine.load(first.at + 8L * key * k, to, at, key); if (rest != null) Machine.load(rest.at + 8L * (width - key) * k, to, at + key, width - key); }
  void key(int k, long[] to, int at) { Machine.load(first.at + 8L * key * k, to, at, key); }
  /** The words of `n` rows that are compared, one row behind the other. */
  void keys(int k, int n, long[] to) { Machine.load(first.at + 8L * key * k, to, 0, n * key); }
  void put(int k, long[] w, int at) { Machine.save(w, at, first.at + 8L * key * k, key); if (rest != null) Machine.save(w, at + key, rest.at + 8L * (width - key) * k, width - key); }
  /** The words of `n` rows that are not compared, one row behind the other: to an array, and from it. There have to be such words. */
  void rest(int k, int n, long[] to) { Machine.load(rest.at + 8L * (width - key) * k, to, 0, n * (width - key)); }
  void rest(long[] w, int k, int n) { Machine.save(w, 0, rest.at + 8L * (width - key) * k, n * (width - key)); }
  /** The first word of a row. */ long word(int k) { return Machine.get(first.at + 8L * key * k); }
  /** Whether what is compared is the same as here. */
  boolean same(int k, long[] w, int at) { long a = first.at + 8L * key * k; for (int j = 0; j < key; j++) if (Machine.get(a + 8L * j) != w[at + j]) return false; return true; }

  // ---------------------------------------------------------------- the table

  long places() { return places; } int shift() { return shift; }
  /** An empty table with so many places, a power of 2. False if there is no memory for it; then the old one is still there. */
  private boolean table(long n) { Blocks b = Blocks.of(n * 8); if (b == null) return false; if (!b.upto(n * 8)) { b.leave(); return false; } table = b; places = n; shift = 64 - Long.numberOfTrailingZeros(n); return true; }
  /** The same, and `move` brings what stands in the old one into the new one: their addresses, and where the new one is less. */
  interface Move { void move(long from, long places, long to, int shift); }
  boolean larger(long n, Move m) { Blocks old = table; long had = places; if (!table(n)) return false; m.move(old.at, had, table.at, shift); old.leave(); return true; }
  /** Nobody looks for a state any more. */
  void blind() { if (table != null) table.leave(); table = null; places = 0; }
  boolean sees() { return table != null; }
  long place(long q) { return Machine.get(table.at + 8 * q); }
  /** What stands at the first place for this hash; 0 if it is empty. */
  long start(long h) { return h >>> shift; }
  long next(long q) { return q + 1 & places - 1; }
  /** Puts an entry at its place, or behind it. */
  void enter(long h, long x) { enter(table.at, places, shift, h, x); }
  static void enter(long t, long places, int shift, long h, long x) { long q = h >>> shift; while (Machine.get(t + 8 * q) != 0) q = q + 1 & places - 1; Machine.put(t + 8 * q, x); }
}
