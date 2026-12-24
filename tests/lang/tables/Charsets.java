import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Writes resources/tables/charsets.txt: how the character sets of Java 21 read and write. Nothing is taken from the source of Java. This
 * program asks the decoder what it does with every byte after every beginning of a character, and the encoder what it does with every
 * character. Where the answer depends on what came before, as with escape sequences, it finds out how many such states there are.
 *
 *   javac -d /tmp/tables tests/lang/tables/Charsets.java
 *   java -Xmx28g -Xss16m -cp /tmp/tables Charsets resources/tables/charsets.txt
 *
 * The file has a line for each set: its name, the name that readers and writers give, the part of Java that has it (`base`: it can be used
 * while Java starts), the bytes that stand for a character that it does not have (`-` if it can't write), the most bytes for a character, and its other names in the order of its set. Then come `rules` and `nodes`, each packed with gzip
 * and Base64, in lines of 200 characters. UTF-8, UTF-16, UTF-32, CESU-8, US-ASCII, ISO-8859-1 and x-JISAutoDetect have only the first line.
 *
 * Reading: a node has 256 numbers, one for each byte. A number is a character, or NODE and the number of the next node, or BROKEN and the
 * length of a part that is broken (and 16 if its bytes are right, but stand for no character), or RULE and the number of a rule. `numbers`
 * below says how the nodes are packed. LINE stands for the codes of four bytes in GB18030.
 *
 * `rules` has first a line for each rule: characters, the next state, and for a broken part its length. After an empty line come the nodes
 * whose characters lead to another state. After another one come the sets: name, what `room` below gives, the first node of each state, and what `writing` below
 * gives. GB18030 has at the end where a row of characters begins in the codes of four bytes, in order.
 */
public class Charsets {
  static final int NODE = 0x200000, BROKEN = 0x400000, RULE = 0x600000, LINE = NODE + 0x1fffff;
  static void sure(boolean b, Object... what) { if (!b) throw new Error(Arrays.toString(what)); }
  static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
  static byte[] join(byte[] a, byte... b) { byte[] r = Arrays.copyOf(a, a.length + b.length); System.arraycopy(b, 0, r, a.length, b.length); return r; }
  static byte[] pack(byte[] b) throws IOException { ByteArrayOutputStream z = new ByteArrayOutputStream(); try (java.util.zip.GZIPOutputStream g = new java.util.zip.GZIPOutputStream(z) { { def.setLevel(9); } }) { g.write(b); } return z.toByteArray(); }

  /** A decoder. */
  static final class Dec {
    CharsetDecoder d;
    CharBuffer out = CharBuffer.allocate(64);
    /** After some steps, each of which ends with its bytes or with the first broken part. */
    Dec(Charset c, byte[][] steps) { d = c.newDecoder(); for (byte[] b : steps) { out.clear(); d.decode(ByteBuffer.wrap(b), out, false); } }
    String text; // what the bytes gave
    int kind, length, at, left; // kind of the error: 0 none, 1 malformed, 2 unmappable; its length and place; how many bytes wait for more
    void ask(byte[] b) {
      ByteBuffer in = ByteBuffer.wrap(b);
      out.clear();
      CoderResult r = d.decode(in, out, false);
      sure(!r.isOverflow());
      out.flip();
      text = out.toString();
      kind = r.isMalformed() ? 1 : r.isUnmappable() ? 2 : 0;
      length = r.isError() ? r.length() : 0;
      at = in.position();
      left = in.remaining();
    }
    boolean one() { return text.length() == 1 && !Character.isSurrogate(text.charAt(0)) || text.length() == 2 && Character.isSurrogatePair(text.charAt(0), text.charAt(1)); }
    String end() { out.clear(); d.decode(ByteBuffer.allocate(0), out, true); d.flush(out); out.flip(); return out.toString(); }
    void free() { d = null; out = null; }
  }
  /** Bytes whose answers tell states apart. */
  static final byte[][] PROBES; static {
    List<byte[]> l = new ArrayList<>();
    for (int x = 0; x < 256; x++) l.add(new byte[] {(byte) x});
    for (int x : new int[] {0x21, 0x24, 0x28, 0x30, 0x35, 0x41, 0x45, 0x4f, 0x55, 0x60, 0x6f, 0x7e, 0x81, 0x90, 0xa1, 0xb0, 0xc1, 0xd5, 0xe9, 0xfa})
      for (int y : new int[] {0x21, 0x40, 0x4c, 0x7e, 0xa1, 0xb3, 0xe9}) l.add(new byte[] {(byte) x, (byte) y});
    for (String s : "0e2121 0e3021 0e4a21 0e4c21 1b4e2121 1b4e3021 1b4f2121 1b4f3021 8ea2a1a1 0a0e2121 0a3021 0f41 0f 0e 1b2842 1b284a5c".split(" ")) l.add(HexFormat.of().parseHex(s));
    PROBES = l.toArray(new byte[0][]);
  }

  /** A character set and what is known about it. */
  static final class Set_ {
    final Charset c;
    Set_(Charset c) { this.c = c; }

    // Reading.
    final List<byte[][]> states = new ArrayList<>(); // what leads to them
    final Map<String, Integer> stateOf = new HashMap<>();
    boolean many;
    final List<Integer> roots = new ArrayList<>(), afters = new ArrayList<>();
    final List<int[]> nodes = new ArrayList<>();
    final Map<String, Integer> nodeOf = new HashMap<>();
    final List<String> rules = new ArrayList<>();
    static byte[][] and(byte[][] a, byte[] b) { byte[][] r = Arrays.copyOf(a, a.length + 1); r[a.length] = b; return r; }
    int state(String sign, byte[][] steps) {
      Integer i = stateOf.get(sign);
      if (i == null) { i = states.size(); stateOf.put(sign, i); states.add(steps); sure(i < 80 && new Dec(c, steps).end().isEmpty(), c, "reading"); }
      return i;
    }
    String sign(byte[][] steps) {
      long h = 0;
      int n = 0;
      for (byte[] p : PROBES) { Dec d = new Dec(c, steps); d.ask(p); String s = d.text + d.kind + d.length + d.at + d.left + " "; n += s.length(); for (char x : s.toCharArray()) h = h * 1000003 + x; }
      return h + " " + n;
    }
    int rule(String s) { int i = rules.indexOf(s); if (i < 0) { i = rules.size(); rules.add(s); } return RULE + i; }
    int node(int[] n, int after) { String k = after + Arrays.toString(n); Integer i = nodeOf.get(k); if (i == null) { i = nodes.size(); nodes.add(n); afters.add(after); nodeOf.put(k, i); } return i; }
    void read() {
      if (c.name().equals("x-ISCII91")) {
        // This one keeps some characters back to join them with the next one. `Charset` does that; here are the characters alone.
        int[] n = new int[256];
        for (int x = 0; x < 256; x++) { Dec d = new Dec(c, new byte[0][]); d.ask(new byte[] {(byte) x}); String s = d.text + d.end(); n[x] = d.kind == 0 ? s.charAt(0) : BROKEN + (d.kind - 1) * 16 + d.length; sure(d.kind != 0 || s.length() == 1); }
        roots.add(node(n, -1));
        return;
      }
      many = c.name().contains("2022") || c.name().contains("5022") || IntStream.range(0, 256).anyMatch(x -> { Dec d = new Dec(c, new byte[0][]); d.ask(new byte[] {(byte) x}); return d.kind == 0 && d.left == 0 && d.text.isEmpty(); });
      state(many ? sign(new byte[0][]) : "", new byte[0][]);
      for (int i = 0; i < states.size(); i++) roots.add(number(i, new byte[0], explore(states.get(i), new byte[0])));
    }
    /** What a decoder looks at first if there is no room: 0 the bytes, 1 the room, 2 the room unless there is an escape or a shift. */
    int room() {
      if (many && c.name().matches(".*(2022|5022).*")) return 2;
      for (int k = 0; k < 256 + 65536; k++) {
        byte[] b = k < 256 ? new byte[] {(byte) k} : new byte[] {(byte) (k - 256 >> 8), (byte) (k - 256)};
        Dec d = new Dec(c, new byte[0][]);
        d.ask(b);
        if (d.kind == 0 || d.at > 0) continue;
        CoderResult r = c.newDecoder().decode(ByteBuffer.wrap(b), CharBuffer.allocate(0), false);
        return r.isOverflow() ? 1 : 0;
      }
      return 0;
    }
    /** What happens to each byte after a beginning of a character: the answers, the states after them, and what follows where more is needed. */
    static final class Tree { final Dec[] d = new Dec[256]; final String[] next = new String[256]; final Tree[] more = new Tree[256]; }
    static final Tree FOUR = new Tree();
    Tree explore(byte[][] before, byte[] begin) {
      Tree t = new Tree();
      (begin.length < 3 ? IntStream.range(0, 256).parallel() : IntStream.range(0, 256)).forEach(x -> {
        byte[] b = join(begin, (byte) x);
        Dec d = new Dec(c, before);
        d.ask(b);
        d.free();
        t.d[x] = d;
        if (d.kind == 0 && d.left > 0) {
          sure(d.left == b.length && d.text.isEmpty() && b.length < 5, c, hex(b), d.left, d.text);
          t.more[x] = c.name().equals("GB18030") && b.length == 2 ? FOUR : explore(before, b);
        } else if (many) t.next[x] = sign(and(before, b));
      });
      return t;
    }
    int number(int state, byte[] begin, Tree t) {
      int[] r = new int[256], to = new int[256];
      int after = -1; // the state after all of the characters of a node, if it is another one
      for (int x = 0; x < 256; x++) if (t.more[x] == null) { to[x] = many ? state(t.next[x], and(states.get(state), join(begin, (byte) x))) : state; if (t.d[x].kind == 0 && t.d[x].one()) after = after < 0 || after == to[x] ? to[x] : 1000; }
      if (after == state || after == 1000) after = -1;
      for (int x = 0; x < 256; x++) {
        Dec d = t.d[x];
        if (t.more[x] == FOUR) r[x] = LINE;
        else if (t.more[x] != null) r[x] = NODE + number(state, join(begin, (byte) x), t.more[x]);
        else if (d.kind == 0 && d.one() && to[x] == (after < 0 ? state : after)) r[x] = d.text.codePointAt(0);
        else if (d.kind != 0 && d.text.isEmpty() && to[x] == state) { sure(d.at == 0); r[x] = BROKEN + (d.kind - 1) * 16 + d.length; }
        // Several characters, or another state.
        else { sure(d.kind == 0 || d.text.isEmpty() && d.at == 0, c, d.text); r[x] = rule(d.text.chars().mapToObj(Integer::toHexString).collect(Collectors.joining(",")) + ":" + to[x] + (d.kind == 0 ? "" : ":" + ((d.kind - 1) * 16 + d.length))); }
      }
      return node(r, after);
    }

    // Writing. A step is a character, and MARK if a `?` takes its place where it can't be written.
    static final int MARK = 0x1000000;
    static final int[] ASK; static {
      List<Integer> l = new ArrayList<>();
      for (int x = 0; x < 256; x += 5) l.add(x);
      for (int x = 0x300; x < 0x10000; x += 397) if (x < 0xd800 || x >= 0xe000) l.add(x);
      for (int x : new int[] {10, 13, 65, 0x5c, 0x7e, 0xa5, 0x203e, 0x3b1, 0x4e00, 0x4e8c, 0x4e8d, 0xac00, 0xac02, 0xff71, 0x3042, 0x304b, 0x309a, 0x2010, 0x4e28, 0x20ac, 0xe000, 0x2000b, 0x20089, 0x300, 0x301, 0x93c, 0x915, 0x964}) l.add(x);
      ASK = l.stream().mapToInt(i -> i).toArray();
    }
    final class Enc {
      final CharsetEncoder e = c.newEncoder();
      final ByteBuffer out = ByteBuffer.allocate(64);
      boolean failed;
      Enc(int[] steps) { for (int x : steps) ask(x); }
      byte[] ask(int x) {
        CodingErrorAction a = (x & MARK) != 0 ? CodingErrorAction.REPLACE : CodingErrorAction.REPORT;
        e.onMalformedInput(a).onUnmappableCharacter(a);
        x &= ~MARK;
        out.clear();
        CoderResult r = e.encode(CharBuffer.wrap(Character.toChars(x)), out, false);
        failed = r.isError();
        sure(!failed || r.length() == Character.charCount(x) && r.isMalformed() == (x >= 0xd800 && x < 0xe000), c, x, r);
        return Arrays.copyOf(out.array(), out.position());
      }
      byte[] end() { out.clear(); e.encode(CharBuffer.allocate(0), out, true); e.flush(out); return Arrays.copyOf(out.array(), out.position()); }
    }
    final List<int[]> before = new ArrayList<>(); // what leads to the states
    final Map<String, Integer> writerOf = new HashMap<>();
    static int[] and(int[] a, int x) { int[] r = Arrays.copyOf(a, a.length + 1); r[a.length] = x; return r; }
    int writer(int[] steps) {
      StringBuilder s = new StringBuilder(hex(new Enc(steps).end()));
      for (int x : ASK) { Enc e = new Enc(steps); byte[] b = e.ask(x); s.append(' ').append(hex(b)).append(e.failed ? "-" : "/").append(hex(e.end())); }
      Integer i = writerOf.get(s.toString());
      if (i == null) { i = before.size(); writerOf.put(s.toString(), i); before.add(steps); sure(i < 100, c, "writing"); }
      return i;
    }
    /** For each state and character the bytes, or null, and the next state. */
    final List<byte[][]> bytes = new ArrayList<>();
    final List<byte[]> nexts = new ArrayList<>();
    /** For each state what ends the text; what comes out and the next state for a character that the set does not have if the encoder says so, if a mark takes its place, and for half a pair with a mark. */
    final List<String> closes = new ArrayList<>(), firsts = new ArrayList<>(), marks = new ArrayList<>(), halves = new ArrayList<>();
    /** The state after a character. The first character with the same bytes before its own ones says it for the others, except for small ranges where each one could be special. */
    final Map<String, Integer> quick = new HashMap<>();
    static boolean plain(int x) { return (x >= 0x4e00 && x < 0x9fa6 || x >= 0xac00 && x < 0xd7a4 || x >= 0xe000 && x < 0xf900) && x % 64 != 0 || x >= 0x20000; }
    void write() {
      writer(new int[0]);
      // Without states it says the same after any character, and writes nothing at the end.
      boolean one = true;
      for (int x : ASK) if (one && writer(new int[] {x}) != 0) one = false;
      for (int x = 0; x < 0x30000 && one; x++) if (x < 0xd800 || x >= 0xe000) { Enc e = new Enc(new int[0]); byte[] b = e.ask(x); if (!e.failed && (b.length == 0 || e.end().length > 0)) one = false; }
      int none = -1; // a character that it does not have
      for (int x = 0x100; x < 0x110000 && none < 0; x++) if (x < 0xd800 || x >= 0xe000) { Enc e = new Enc(new int[0]); e.ask(x); if (e.failed) none = x; }
      for (int i = 0; i < before.size(); i++) {
        int[] steps = before.get(i);
        byte[][] b = new byte[0x110000][];
        byte[] n = new byte[0x110000];
        Enc same = new Enc(steps);
        String first = null;
        for (int x = 0; x < 0x110000; x++) {
          if (x >= 0xd800 && x < 0xe000) continue;
          Enc e = one ? same : new Enc(steps);
          byte[] r = e.ask(x);
          n[x] = (byte) i;
          if (e.failed) { if (first == null) first = hex(r); sure(first.equals(hex(r)), c, i, x); continue; }
          b[x] = r;
          if (one) continue;
          String h = hex(r), k = i + " " + r.length + " " + h.substring(0, Math.max(0, h.length() - 4)) + "/" + hex(e.end());
          Integer to = quick.get(k);
          if (to == null || !plain(x)) { to = writer(and(steps, x)); quick.put(k, to); }
          n[x] = (byte) (int) to;
        }
        bytes.add(b);
        nexts.add(n);
        closes.add(hex(new Enc(steps).end()));
        firsts.add(none < 0 ? ">" + i : first + ">" + writer(and(steps, none)));
        marks.add(none < 0 ? ">" + i : hex(new Enc(steps).ask(none | MARK)) + ">" + writer(and(steps, none | MARK)));
        halves.add(hex(new Enc(steps).ask(0xdc00 | MARK)) + ">" + writer(and(steps, 0xdc00 | MARK)));
      }
    }
  }

  public static void main(String[] a) throws Exception {
    Map<String, Set_> sets = new ConcurrentSkipListMap<>();
    List<Charset> todo = Charset.availableCharsets().values().stream().filter(c -> !c.name().matches("UTF-.*|.*-UTF-.*|CESU-8|US-ASCII|ISO-8859-1|x-JISAutoDetect")).collect(Collectors.toList());
    java.util.function.Consumer<Charset> ask = c -> { Set_ s = new Set_(c); s.read(); if (c.canEncode()) s.write(); sets.put(c.name(), s); };
    // As soon as a program uses x-Big5-Solaris, Java puts its additional characters into the table of Big5 too. Here Big5 is what it is without that.
    ask.accept(Charset.forName("Big5"));
    todo.remove(Charset.forName("Big5"));
    new ForkJoinPool(100).submit(() -> todo.parallelStream().forEach(ask)).get();

    // The nodes of all sets, each one once. Those with a byte for each character come first.
    List<int[]> nodes = new ArrayList<>();
    List<Integer> afters = new ArrayList<>();
    Map<String, Integer> known = new HashMap<>();
    List<String> rules = new ArrayList<>(), names = new ArrayList<>(sets.keySet());
    names.sort(Comparator.comparing((String n) -> sets.get(n).nodes.size() == 1 ? 0 : 1).thenComparing(n -> n));
    StringBuilder more = new StringBuilder();
    for (String name : names) {
      Set_ s = sets.get(name);
      int[] id = new int[s.nodes.size()];
      for (int i = 0; i < id.length; i++) {
        int[] n = s.nodes.get(i).clone();
        for (int x = 0; x < 256; x++) {
          if (n[x] >= RULE) { String r = s.rules.get(n[x] - RULE); int k = rules.indexOf(r); if (k < 0) { k = rules.size(); rules.add(r); } n[x] = RULE + k; }
          else if (n[x] >= NODE && n[x] < BROKEN && n[x] != LINE) { sure(n[x] - NODE < i); n[x] = NODE + id[n[x] - NODE]; }
        }
        String key = s.afters.get(i) + Arrays.toString(n);
        Integer k = known.get(key);
        if (k == null) { k = nodes.size(); known.put(key, k); nodes.add(n); afters.add(s.afters.get(i)); }
        id[i] = k;
      }
      more.append(name).append('\t').append(s.room()).append('\t').append(s.roots.stream().map(r -> "" + id[r]).collect(Collectors.joining(" ")));
      if (s.c.canEncode()) more.append('\t').append(writing(s));
      if (name.equals("GB18030")) more.append('\t').append(line(s.c));
      more.append('\n');
    }
    StringBuilder text = new StringBuilder();
    for (String r : rules) text.append(r).append('\n');
    text.append('\n').append(IntStream.range(0, afters.size()).filter(i -> afters.get(i) >= 0).mapToObj(i -> i + "=" + afters.get(i)).collect(Collectors.joining(" "))).append("\n\n").append(more);
    byte[] numbers = numbers(nodes);

    StringBuilder o = new StringBuilder("# How the character sets of Java 21 read and write. Written by tests/lang/tables/Charsets.java, which says what the columns are.\n");
    for (Charset c : Charset.availableCharsets().values())
      o.append(String.join("\t", c.name(), new InputStreamReader(new ByteArrayInputStream(new byte[0]), c).getEncoding(), c.getClass().getModule().getName().equals("java.base") ? "base" : "more", c.canEncode() ? hex(c.newEncoder().replacement()) : "-", c.canEncode() ? "" + Math.round(c.newEncoder().maxBytesPerChar()) : "0", String.join(" ", c.aliases()))).append('\n');
    byte[] z1 = pack(text.toString().getBytes("UTF-8")), z2 = pack(numbers);
    o.append("\nrules\n").append(lines(z1)).append("\nnodes\n").append(lines(z2));
    Files.write(Paths.get(a[0]), o.toString().getBytes("UTF-8"));
    System.out.println(nodes.size() + " nodes, " + numbers.length + " bytes as tokens, " + z2.length + " packed; rules " + text.length() + " characters, " + z1.length + " packed; file " + o.length());
  }
  static String lines(byte[] z) { return Base64.getEncoder().encodeToString(z).replaceAll("(.{1,200})", "$1\n"); }

  /**
   * What the encoder writes, in columns: `closes`, `firsts`, `marks` and `halves` for each state; the kinds of characters; and what `others` below gives.
   * A kind says for each state what comes before the bytes of the character and the next state, with `=` if that is all of it, or `-` if the character can't be written there.
   */
  static String writing(Set_ s) {
    int n = s.before.size();
    List<String> kinds = new ArrayList<>();
    int[] kind = new int[0x110000];
    byte[][] raw = new byte[0x110000][];
    for (int x = 0; x < 0x110000; x++) {
      byte[] least = null;
      for (int i = 0; i < n; i++) { byte[] b = s.bytes.get(i)[x]; if (b != null && (least == null || b.length < least.length)) least = b; }
      if (least == null) continue;
      sure(least.length < 2 || least[0] != 0, s.c, x);
      raw[x] = least;
      StringBuilder k = new StringBuilder();
      for (int i = 0; i < n; i++) {
        k.append(i > 0 ? " " : "");
        if (s.bytes.get(i)[x] == null) { k.append('-'); continue; }
        String b = hex(s.bytes.get(i)[x]), e = hex(least);
        k.append(least.length > 0 && b.endsWith(e) ? b.substring(0, b.length() - e.length()) : "=" + b).append('>').append(s.nexts.get(i)[x]);
      }
      int i = kinds.indexOf(k.toString());
      if (i < 0) { i = kinds.size(); kinds.add(k.toString()); }
      kind[x] = i;
    }
    String best = null;
    for (int way = 0; way < 4; way++) { String t = others(s, way, kinds.size(), kind, raw); if (best == null || t.length() < best.length()) best = t; }
    return String.join("\t", String.join(" ", s.closes), String.join(" ", s.firsts), String.join(" ", s.marks), String.join(" ", s.halves), String.join("|", kinds), best);
  }
  /**
   * Most characters are written with the bytes from which they are read, and in the usual way for the state where that happens. Columns: how to look for these
   * bytes (1: the last ones and not the first ones count, 2: the states backwards), the usual kind for each state, and the other characters: the distance to the one before
   * in base 36, then `-` if it can't be written, or `+` if its bytes are one more than the ones before, or `:` and its bytes, then `.` and the kind if it is not the one before. For
   * GB18030 this leaves out the characters with four bytes.
   */
  static String others(Set_ s, int way, int kinds, int[] kind, byte[][] raw) {
    byte[][] guess = new byte[0x110000][];
    int[] from = new int[0x110000];
    for (int r = 0; r < s.roots.size(); r++) { int q = (way & 2) != 0 ? s.roots.size() - 1 - r : r; walk(s, s.roots.get(q), new byte[0], q, (way & 1) != 0, guess, from); }
    int[] usual = new int[s.roots.size()];
    for (int r = 0; r < usual.length; r++) {
      int[] count = new int[kinds + 1];
      for (int x = 0; x < 0x110000; x++) if (guess[x] != null && from[x] == r && raw[x] != null && Arrays.equals(guess[x], raw[x])) count[kind[x]]++;
      for (int k = 0; k < count.length; k++) if (count[k] > count[usual[r]]) usual[r] = k;
    }
    StringBuilder b = new StringBuilder();
    int last = 0, was = 0;
    long code = 0;
    for (int x = 0; x < 0x110000; x++) {
      if (raw[x] == null ? guess[x] == null : guess[x] != null && Arrays.equals(raw[x], guess[x]) && kind[x] == usual[from[x]]) continue;
      if (s.c.name().equals("GB18030") && raw[x] != null && raw[x].length == 4) { sure(guess[x] == null); continue; }
      b.append(b.length() > 0 ? " " : "").append(Integer.toString(x - last, 36));
      last = x;
      if (raw[x] == null) { b.append('-'); continue; }
      long v = Long.parseLong("0" + hex(raw[x]), 16);
      b.append(v == code + 1 && hex(raw[x]).equals(Long.toHexString(v)) ? "+" : ":" + hex(raw[x]));
      code = v;
      if (kind[x] != was) b.append('.').append(kind[x]);
      was = kind[x];
    }
    return way + "\t" + Arrays.stream(usual).mapToObj(u -> "" + u).collect(Collectors.joining(" ")) + "\t" + b;
  }
  static void walk(Set_ s, int node, byte[] b, int root, boolean last, byte[][] guess, int[] from) {
    int[] n = s.nodes.get(node);
    for (int x = 0; x < 256; x++) if (n[x] < NODE) { if (guess[n[x]] == null || last && from[n[x]] == root) { guess[n[x]] = join(b, (byte) x); from[n[x]] = root; } } else if (n[x] < BROKEN && n[x] != LINE) walk(s, n[x] - NODE, join(b, (byte) x), root, last, guess, from);
  }

  /** The codes of four bytes in GB18030, counted from 0: where a row of characters begins, and with which one; `-` for a row without characters. */
  static String line(Charset c) {
    StringBuilder b = new StringBuilder();
    int was = Integer.MIN_VALUE;
    for (int i = 0; i < 126 * 10 * 126 * 10; i++) {
      Dec d = new Dec(c, new byte[0][]);
      byte[] q = {(byte) (0x81 + i / 12600), (byte) (0x30 + i / 1260 % 10), (byte) (0x81 + i / 10 % 126), (byte) (0x30 + i % 10)};
      d.ask(q);
      sure(d.kind == 0 ? d.one() : d.kind == 1 && d.length == 4);
      int x = d.kind == 0 ? d.text.codePointAt(0) - i : -0x1000000;
      if (d.kind == 0) sure(Arrays.equals(new String(Character.toChars(x + i)).getBytes(c), q), i);
      if (x != was) b.append(i > 0 ? " " : "").append(i).append(d.kind == 0 ? ":" + Integer.toHexString(x + i) : "-");
      was = x;
    }
    return b.toString();
  }

  static void number(ByteArrayOutputStream o, int v) { while (v > 127) { o.write(v & 127 | 128); v >>>= 7; } o.write(v); }
  /**
   * The nodes as one row of tokens. 0 to 127: so many and one more numbers below 0x10000 follow, two bytes each. 128: numbers that came before; how many and how far back, seven bits in
   * a byte, the low ones first. 129: a number of three bytes. 130: a row that rises by one; how many, and the first one in three bytes.
   */
  static byte[] numbers(List<int[]> nodes) {
    int[] v = nodes.stream().flatMapToInt(Arrays::stream).toArray();
    ByteArrayOutputStream o = new ByteArrayOutputStream(), plain = new ByteArrayOutputStream();
    Runnable flush = () -> { if (plain.size() > 0) { o.write(plain.size() / 2 - 1); o.writeBytes(plain.toByteArray()); plain.reset(); } };
    Map<Long, List<Integer>> seen = new HashMap<>();
    for (int i = 0; i < v.length; ) {
      int row = 1, len = 0, back = 0, take = 1;
      while (i + row < v.length && v[i + row] == v[i] + row) row++;
      List<Integer> l = i + 2 < v.length ? seen.get(key(v, i)) : null;
      if (l != null) for (int k = l.size() - 1; k >= Math.max(0, l.size() - 300); k--) { int p = l.get(k), m = 0; while (i + m < v.length && v[p + m] == v[i + m]) m++; if (m > len) { len = m; back = i - p; } }
      if (len >= 4 && len >= row) { flush.run(); o.write(128); number(o, len); number(o, back); take = len; }
      else if (row >= 4) { flush.run(); o.write(130); number(o, row); o.write(v[i] >> 16); o.write(v[i] >> 8); o.write(v[i]); take = row; }
      else if (v[i] < 0x10000) { plain.write(v[i] >> 8); plain.write(v[i]); if (plain.size() == 256) flush.run(); }
      else { flush.run(); o.write(129); o.write(v[i] >> 16); o.write(v[i] >> 8); o.write(v[i]); }
      for (int k = 0; k < take; k++, i++) if (i + 2 < v.length) seen.computeIfAbsent(key(v, i), x -> new ArrayList<>()).add(i);
    }
    flush.run();
    return o.toByteArray();
  }
  static long key(int[] v, int i) { return ((long) v[i] * 0x1000003L ^ v[i + 1]) * 0x1000003L ^ v[i + 2]; }
}
