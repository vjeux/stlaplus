package java.nio.charset;

import java.io.*;
import java.util.*;

/**
 * How a character set reads and writes. This comes from resources/tables/charsets.txt, which tests/lang/tables/Charsets.java writes. The
 * comments there say what the numbers and columns mean.
 */
final class Table {
  private static final int NODE = 0x200000, BROKEN = 0x400000, RULE = 0x600000, LINE = NODE + 0x1fffff, NONE = -1;

  /** Bytes or characters, and the state behind them. */
  private static final class Step {
    final byte[] bytes;
    final boolean whole;
    final int next;
    /** `HEX>NEXT`, with `=` in front if the bytes of the character do not follow. */
    Step(String s) { whole = s.startsWith("="); int i = s.indexOf('>'); bytes = hex(s.substring(whole ? 1 : 0, i)); next = Integer.parseInt(s.substring(i + 1)); }
    Step(byte[] b, int n) { bytes = b; whole = false; next = n; }
  }
  private static final class Rule { char[] chars; int next, broken; }

  // Reading: the first node for each state, the nodes, the state behind each of them or -1.
  private int[] roots, after;
  private int[][] nodes;
  private Rule[] rules;
  private int room; // what comes first if there is no room: 0 the bytes, 1 the room, 2 the room unless there is an escape or a shift
  // Writing: for each 256 characters their bytes as numbers, and their kinds; for each kind and state what else to write.
  private final int[][] codes = new int[0x1100][];
  private byte[][] kindOf;
  private Step[][] kinds;
  private byte[][] closes;
  private Step[] firsts, marks, halves, breaks;
  private int mark; // the bytes that stand for a character that can't be written: their number
  // The codes of four bytes in GB18030: where rows begin, and their first characters or -1.
  private int[] from, begin;

  private static byte[] hex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }

  /** The lines about all sets, or none in a program without this file. */
  static String[] names() {
    byte[] b = file();
    if (b == null) return new String[0];
    int from = 0, to = 0;
    while (b[from++] != '\n');
    while (b[to] != '\n' || b[to + 1] != '\n') to++;
    return new String(b, from, to - from, StandardCharsets.ISO_8859_1).split("\n");
  }
  private static byte[] file() { try (InputStream in = Resources.table("charsets.txt")) { return in == null ? null : in.readAllBytes(); } catch (IOException e) { return null; } }
  private static byte[] unpack(String s) throws IOException { return new java.util.zip.GZIPInputStream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(s))).readAllBytes(); }

  Table(String name, byte[] mark) {
    String s = new String(file(), StandardCharsets.ISO_8859_1);
    int r = s.indexOf("\nrules\n"), n = s.indexOf("\nnodes\n");
    try {
      String t = new String(unpack(s.substring(r + 7, n)), StandardCharsets.ISO_8859_1);
      int second = t.indexOf("\n\n"), third = t.indexOf("\n\n", second + 2);
      String[] rs = t.substring(0, second).split("\n"), line = null;
      rules = new Rule[rs.length];
      for (int i = 0; i < rs.length; i++) {
        String[] p = rs[i].split(":"), c = p[0].isEmpty() ? new String[0] : p[0].split(",");
        rules[i] = new Rule();
        rules[i].chars = new char[c.length];
        for (int k = 0; k < c.length; k++) rules[i].chars[k] = (char) Integer.parseInt(c[k], 16);
        rules[i].next = Integer.parseInt(p[1]);
        if (p.length > 2) rules[i].broken = Integer.parseInt(p[2]);
      }
      int at = t.indexOf("\n" + name + "\t", third) + 1, end = t.indexOf('\n', at);
      line = t.substring(at, end < 0 ? t.length() : end).split("\t", -1);
      room = Integer.parseInt(line[1]);
      reading(line[2].split(" "), unpack(s.substring(n + 7)), t.substring(second + 2, third));
      if (line.length > 3) writing(line, mark.length);
    } catch (IOException e) { throw new InternalError(e); }
  }

  private void reading(String[] first, byte[] z, String behind) {
    int most = 0;
    roots = new int[first.length];
    for (int i = 0; i < roots.length; i++) { roots[i] = Integer.parseInt(first[i]); most = Math.max(most, roots[i] + 1); }
    int[] all = numbers(z, most * 256), number = new int[most], states = new int[most];
    Arrays.fill(states, -1);
    for (String p : behind.split(" ")) { int i = p.indexOf('='), k = Integer.parseInt(p.substring(0, i)); if (k < most) states[k] = Integer.parseInt(p.substring(i + 1)); }
    List<int[]> l = new ArrayList<>();
    // A node comes behind the ones that it leads to.
    boolean[] used = new boolean[most];
    for (int i : roots) used[i] = true;
    for (int i = most - 1; i >= 0; i--) if (used[i]) for (int k = i * 256; k < i * 256 + 256; k++) if (all[k] >= NODE && all[k] < BROKEN && all[k] != LINE) used[all[k] - NODE] = true;
    int[] next = new int[most];
    for (int i = 0; i < most; i++) if (used[i]) {
      int[] v = Arrays.copyOfRange(all, i * 256, i * 256 + 256);
      for (int k = 0; k < 256; k++) if (v[k] >= NODE && v[k] < BROKEN && v[k] != LINE) v[k] = NODE + number[v[k] - NODE];
      number[i] = l.size();
      next[l.size()] = states[i];
      l.add(v);
    }
    nodes = l.toArray(new int[0][]);
    after = Arrays.copyOf(next, nodes.length);
    for (int i = 0; i < roots.length; i++) roots[i] = number[roots[i]];
  }
  private static int[] numbers(byte[] z, int most) {
    int[] v = new int[most];
    for (int n = 0, i = 0; n < most; ) {
      int t = z[i++] & 0xff;
      if (t < 128) for (; t >= 0; t--, i += 2) { if (n < most) v[n++] = (z[i] & 0xff) << 8 | z[i + 1] & 0xff; }
      else if (t == 128) {
        int count = 0, back = 0, s = 0;
        do { count |= (z[i] & 127) << s; s += 7; } while (z[i++] < 0);
        s = 0;
        do { back |= (z[i] & 127) << s; s += 7; } while (z[i++] < 0);
        for (; count > 0 && n < most; count--, n++) v[n] = v[n - back];
      } else {
        int count = 1, s = 0;
        if (t == 130) { count = 0; do { count |= (z[i] & 127) << s; s += 7; } while (z[i++] < 0); }
        int x = (z[i] & 0xff) << 16 | (z[i + 1] & 0xff) << 8 | z[i + 2] & 0xff;
        i += 3;
        for (; count > 0 && n < most; count--) v[n++] = x++;
      }
    }
    return v;
  }

  private static Step[] steps(String s) { String[] p = s.split(" "); Step[] r = new Step[p.length]; for (int i = 0; i < r.length; i++) r[i] = p[i].equals("-") ? null : new Step(p[i]); return r; }
  private void writing(String[] p, int mark) {
    String[] c = p[3].split(" ", -1), k = p[7].split("\\|"), u = p[9].split(" ");
    this.mark = mark;
    closes = new byte[c.length][];
    for (int i = 0; i < c.length; i++) closes[i] = hex(c[i]);
    firsts = steps(p[4]);
    marks = steps(p[5]);
    halves = steps(p[6]);
    breaks = new Step[halves.length];
    for (int i = 0; i < breaks.length; i++) breaks[i] = new Step(Arrays.copyOf(halves[i].bytes, halves[i].bytes.length - mark), halves[i].next);
    kinds = new Step[k.length][];
    for (int i = 0; i < k.length; i++) kinds[i] = steps(k[i]);
    if (k.length > 1) kindOf = new byte[0x1100][];
    int way = Integer.parseInt(p[8]);
    for (int i = 0; i < roots.length; i++) { int r = (way & 2) != 0 ? roots.length - 1 - i : i; walk(roots[r], 0, r, (way & 1) != 0); }
    if (kindOf != null) for (int i = 0; i < codes.length; i++) if (codes[i] != null) for (int x = 0; x < 256; x++) if (codes[i][x] != NONE) kindOf[i][x] = (byte) Integer.parseInt(u[kindOf[i][x]]);
    others(p[10]);
    if (p.length > 11) {
      String[] q = p[11].split(" ");
      from = new int[q.length];
      begin = new int[q.length];
      for (int i = 0; i < q.length; i++) { int t = q[i].indexOf(':'); from[i] = Integer.parseInt(q[i].substring(0, t < 0 ? q[i].length() - 1 : t)); begin[i] = t < 0 ? -1 : Integer.parseInt(q[i].substring(t + 1), 16); }
    }
  }
  private void set(int x, int code, int kind) {
    int p = x >> 8;
    if (codes[p] == null) { codes[p] = new int[256]; Arrays.fill(codes[p], NONE); if (kindOf != null) kindOf[p] = new byte[256]; }
    codes[p][x & 255] = code;
    if (kindOf != null) kindOf[p][x & 255] = (byte) kind;
  }
  private void walk(int node, int code, int root, boolean last) {
    int[] n = nodes[node];
    for (int b = 0; b < 256; b++) {
      int x = n[b], c = code << 8 | b;
      if (x < NODE) { if (code(x) == NONE || last && (kindOf == null || kindOf[x >> 8][x & 255] == root)) set(x, c, root); } else if (x < BROKEN && x != LINE) walk(x - NODE, c, root, last);
    }
  }
  private void others(String s) {
    int x = 0, code = 0, kind = 0;
    for (int i = 0; i < s.length(); i++) {
      int d = 0;
      for (; "-+:".indexOf(s.charAt(i)) < 0; i++) d = d * 36 + Character.digit(s.charAt(i), 36);
      x += d;
      char how = s.charAt(i++);
      if (how == '-') { set(x, NONE, 0); continue; }
      if (how == '+') code++;
      else for (code = 0; i < s.length() && s.charAt(i) != '.' && s.charAt(i) != ' '; i++) code = code << 4 | Character.digit(s.charAt(i), 16);
      if (i < s.length() && s.charAt(i) == '.') for (kind = 0, i++; i < s.length() && s.charAt(i) != ' '; i++) kind = kind * 10 + s.charAt(i) - '0';
      set(x, code, kind);
    }
  }

  /** What the first byte gives. */
  int[] first() { return nodes[roots[0]]; }

  private int code(int x) { int[] p = codes[x >> 8]; return p == null ? NONE : p[x & 255]; }
  /** The code of four bytes in GB18030 as a number that counts from 0. */
  private int line(int x) {
    for (int i = 0; i < from.length - 1; i++) if (begin[i] >= 0 && x >= begin[i] && x - begin[i] < from[i + 1] - from[i]) return from[i] + x - begin[i];
    return -1;
  }
  boolean has(int x) { int c = code(x); return c != NONE ? kinds[kindOf == null ? 0 : kindOf[x >> 8][x & 255] & 0xff][0] != null : from != null && line(x) >= 0; }

  /** As `Charset.encode`. `at[1]` is the state. With `close` the end of the text gets what belongs there, if there is room for it. */
  int encode(char[] c, int start, int to, byte[] b, int[] at, boolean last, boolean close, int bad, int none) {
    int i = start, n = at[0], state = at[1], end = b.length;
    at[2] = 0;
    while (i < to) {
      int x = c[i], k = 1, code = NONE;
      boolean broken = false;
      if (x >= 0xd800 && x < 0xe000) {
        if (x >= 0xdc00) broken = true;
        else if (i + 1 == to) {
          Step s = firsts[state]; // what waits for the next character does not wait for this one
          if (!last) { if (s.bytes.length <= end - n) { for (byte y : s.bytes) b[n++] = y; state = s.next; } break; }
          broken = true;
        }
        else if (Character.isLowSurrogate(c[i + 1])) { x = Character.toCodePoint(c[i], c[i + 1]); k = 2; }
        else broken = true;
      }
      Step s = null;
      Step[] steps = null;
      if (!broken && (code = code(x)) != NONE) s = (steps = kinds[kindOf == null ? 0 : kindOf[x >> 8][x & 255] & 0xff])[state];
      else if (!broken && from != null) {
        int v = line(x);
        if (v >= 0) { if (end - n < 4) break; b[n++] = (byte) (0x81 + v / 12600); b[n++] = (byte) (0x30 + v / 1260 % 10); b[n++] = (byte) (0x81 + v / 10 % 126); b[n++] = (byte) (0x30 + v % 10); i += k; continue; }
      }
      int how = Charset.REPLACE;
      if (s == null) { how = broken ? bad : none; steps = how == Charset.REPLACE ? broken ? halves : marks : broken ? breaks : firsts; s = steps[state]; code = NONE; }
      int size = code == NONE || s.whole ? 0 : code >>> 24 != 0 ? 4 : code >>> 16 != 0 ? 3 : code >>> 8 != 0 ? 2 : 1;
      if (end - n < s.bytes.length + size) {
        // What leads to another state goes out alone if there is only room for that.
        int own = code == NONE && how == Charset.REPLACE ? mark : 0, first = s.bytes.length - own;
        if (first > 0 && end - n >= first && steps[s.next] != null && steps[s.next].bytes.length == own) { for (int j = 0; j < first; j++) b[n++] = s.bytes[j]; state = s.next; }
        break;
      }
      for (byte y : s.bytes) b[n++] = y;
      for (int j = size - 1; j >= 0; j--) b[n++] = (byte) (code >> 8 * j);
      state = s.next;
      if (how == Charset.REPORT) { at[2] = broken ? k : -k; break; }
      i += k;
    }
    if (close && i == to && end - n >= closes[state].length) { for (byte y : closes[state]) b[n++] = y; state = 0; }
    at[0] = n;
    at[1] = state;
    return i - start;
  }
  /** Whether the end of a text needs more bytes in this state. */
  boolean unfinished(int state) { return closes[state].length > 0; }

  /** As `Charset.decode`. `at[2]` is the state. */
  int decode(byte[] b, int to, char[] c, int end, int[] at, boolean last, int bad, int none) {
    int i = at[0], n = at[1], state = at[2], length = 0;
    while (i < to) {
      if (n == end && room > 0 && (room == 1 || b[i] != 0x1b && b[i] != 14 && b[i] != 15 && (b[i] > 0 || nodes[roots[state]][b[i] & 0xff] < BROKEN))) { length = -1; break; }
      int node = roots[state], k = 0, v, next = state;
      while (true) { v = nodes[node][b[i + k++] & 0xff]; if (v < NODE || v >= BROKEN || v == LINE || i + k == to) break; node = v - NODE; }
      if (v == LINE && to - i >= 4) { v = line(b, i); k = 4; }
      if (v >= NODE && v < BROKEN) { if (!last) break; v = BROKEN + to - i; }
      if (v < NODE) {
        if (end - n < (v < 0x10000 ? 1 : 2)) { length = -1; break; }
        if (v < 0x10000) c[n++] = (char) v; else { c[n++] = Character.highSurrogate(v); c[n++] = Character.lowSurrogate(v); }
        i += k;
        if (after[node] >= 0) state = after[node];
        continue;
      }
      if (v >= RULE) {
        Rule r = rules[v - RULE];
        next = r.next;
        v = r.broken + BROKEN;
        if (r.broken == 0) {
          if (end - n < r.chars.length) { length = -1; break; }
          for (char x : r.chars) c[n++] = x;
          i += k;
          state = next;
          continue;
        }
      }
      int how = (v & 16) != 0 ? none : bad;
      if (room == 2 && n == end && (v & 16) != 0) { length = -1; break; }
      if (how == Charset.REPLACE) { if (n == end) { length = -1; break; } c[n++] = '\ufffd'; }
      state = next;
      if (how == Charset.REPORT) { length = v & 31; break; }
      i += v & 15;
    }
    at[0] = i;
    at[1] = n;
    at[2] = state;
    return length;
  }
  /** Four bytes of GB18030. The first two are right. */
  private int line(byte[] b, int i) {
    int z = (b[i + 2] & 0xff) - 0x81, w = b[i + 3] - 0x30;
    if (z < 0 || z >= 126) return BROKEN + 3;
    if (w < 0 || w > 9) return BROKEN + 4;
    int v = (((b[i] & 0xff) - 0x81) * 10 + b[i + 1] - 0x30) * 1260 + z * 10 + w, k = Arrays.binarySearch(from, v);
    if (k < 0) k = -k - 2;
    return begin[k] < 0 ? BROKEN + 4 : begin[k] + v - from[k];
  }
}
