package tla2sany.parser;

import util.UniqueString;

/**
 * sTLA+: `<<1, "a", [k |-> TRUE]>>` in one node. A tuple, a set or a record with nothing in it but numbers, strings, TRUE, FALSE and more of these says all by itself what it is, whatever stands around it, and hardly anybody ever asks for its parts. Programs that write specifications put large tables into them: in one of 3.7 MB
 * from TypeScript, 64 % of all tokens stood in such pieces. So the lexer goes over a whole piece at once ({@link Scan}), and the parser makes one node for it. Whoever asks for the heirs gets the same nodes as always: they are made then, from the text ({@link #heirsNow}).
 *
 * Who else knows about pieces, and why: `DESIGN.md`, "Plain data in a large specification".
 *
 * **What the parser does as before:** pieces with a line break, a tab, a comment or anything else that isn't clearly plain, those with fewer than four nodes, and those with an error in them. After any error in a file the parser reads all of it once more without pieces, so nobody sees one in a message.
 *
 * **Strings and names have the same numbers as always.** TLC orders strings by them, so by which one it has seen first. The node takes them for its parts when it is made, in the order in which the parser would have done it ({@link Words}).
 *
 * `-Dstla.plain=false`: there are no such nodes. For tests: `-Dstla.plain=open`: the parts are always there. `-Dstla.plain.check=true`: it's a mistake if a file is read once more and there is no error in it; without this, that would only take longer.
 */
public final class Plain extends SyntaxTreeNode {
  private static final String HOW = System.getProperty("stla.plain", "true");
  public static final boolean ON = !HOW.equals("false"), OPEN = HOW.equals("open");
  static final boolean CHECK = Boolean.getBoolean("stla.plain.check");

  /** What stands in it. */
  public static final int TRUE = 1, FALSE = 2, RECORD = 4, NUMBER = 8, STRING = 16;
  /** Nobody can say anything about its value before it's there: a set in it has members that are not certainly of one kind, so TLC can fail when it sorts them; or there are more than `SHALLOW` brackets in each other, or a character of more than eight bits, and then the compiler doesn't take it. See `tlc2.tool.impl.Later`. */
  public static final int HARD = 32; private static final int SHALLOW = 8;
  /** A record in it has a field twice. */ private static final int TWICE = 64;
  /** Which signs are in it: `<<` and `>>`, `{` and `}`, commas; and with `RECORD` `[`, `]` and `|->`. */ private static final int TUPLE = 128, SET = 256, COMMAS = 512, SIGNS = TUPLE | SET | COMMAS | RECORD;
  /** So many pieces can stand in each other. */
  private static final int DEEP = 50;
  /** With fewer nodes a piece isn't worth it. */
  private static final int FEW = 4;

  /** The text of the file and all words in its pieces; where this piece stands in the text, where its words stand in their list, how many nodes SANY makes of it, and what stands in it. Nobody may write into the text. */
  public final Words words; public final int from, to, first, nodes, bits;
  /** SANY's own operators at the time when this was read: the parts of the node that the Generator makes have these symbols. Each new specification gets new ones. */
  public volatile tla2sany.semantic.Context symbols;
  /** The comments in front of it: they belong to its first token. */
  private final String[] before; private volatile SyntaxTreeNode[] heirs;

  Plain(final UniqueString module, final Piece p) {
    super(module, kind(p.words.text[p.from]), p); words = p.words; from = p.from; to = p.to; first = p.first; nodes = p.nodes; bits = p.bits; before = comments(p); words.parsed(p); if (OPEN) heirsNow();
  }
  private static int kind(final char c) { return c == '<' ? N_Tuple : c == '{' ? N_SetEnumerate : N_RcdConstructor; }

  /** Where the token that begins at `p` ends. */
  public static int end(final char[] t, int p) {
    final char c = t[p++];
    switch (c) {
      case '<': case '>': return p + 1; case '|': return p + 2; case '{': case '}': case '[': case ']': case ',': return p;
      case '"': while (t[p] != '"') p++; return p + 1;
      default: while (word(t[p])) p++; return p;
    }
  }
  /** Whether TRUE or FALSE stands there. */
  private static boolean truth(final char[] t, final int p, final int q) { return q - p == 4 && t[p] == 'T' && t[p + 1] == 'R' && t[p + 2] == 'U' && t[p + 3] == 'E' || q - p == 5 && t[p] == 'F' && t[p + 1] == 'A' && t[p + 2] == 'L' && t[p + 3] == 'S' && t[p + 4] == 'E'; }
  private static boolean word(final char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_'; }

  // ---------------------------------------------------------------- strings and names

  /** A string, a name, a number, TRUE or FALSE: where it stands in the text first, and what is known about it. */
  public static final class Word {
    public static final byte STRING = 1, NAME = 2, TRUTH = 3, NUMBER = 4;
    public final byte kind; public final int at, size; private final int number, hash; private Word(final byte k, final int a, final int n, final int i, final int h) { kind = k; at = a; size = n; number = i; hash = h; }
    /** The string for the whole word, and for what stands between the quotes. Null as long as nobody has needed it. */ private UniqueString whole, inside;
    /** The last set of names that this one was put into. */ private Object in;
    /** For `tlc2.tool.impl.Pieces`. */ public Object value;
    /** A name. */ public UniqueString name() { return whole; }
  }

  /**
   * The words in the pieces of one file. A program writes the same few again and again: in one of 3.7 MB there were 300,000 of them, and 30,000 different ones. So the lexer looks each of them up once, when it goes over its characters anyway, and everybody else finds it in a list, without a look at the text.
   */
  public static final class Words {
    public final char[] text; private Word[] table = new Word[1 << 9], all = new Word[1 << 8]; private int many = 1;
    /** For each piece its words in the order of the text, by their numbers, with 0 behind the last one. All strings, names, TRUE and FALSE are there. A number is only there as long as it has no string yet: the parser is the only one who needs it from here. */
    private int[] list = new int[1 << 10]; private int size;
    /** Numbers below this, by their value. */ private Word[] low = new Word[1 << 12];
    /** Whose signs have their strings already, see `SIGNS`. */ private int signs;
    /** Whether an expression has come to its end already. The first one of all makes an operator for the parser's stack there, and that has a name, too. */ private boolean begun;
    public Words(final char[] t) { text = t; }

    /** The word at the place `k` of the list. */
    public Word at(final int k) { return all[list[k]]; }

    /** The one that stands from `a` to `b`; `h` is made from its characters, see `hash`. */
    Word find(final byte kind, final int a, final int b, final int h) {
      final Word[] l = table; final int m = l.length - 1, n = b - a;
      for (int i = h * 0x9E3779B9 >>> 8 & m; ; i = i + 1 & m) {
        final Word w = l[i]; if (w == null) { final Word x = new Word(kind, a, n, many, h); l[i] = x; if (many == all.length) all = java.util.Arrays.copyOf(all, 2 * many); all[many++] = x; if (2 * many > l.length) larger(); return x; }
        if (w.hash == h && w.size == n && same(w.at, a, n)) return w;
      }
    }
    private boolean same(final int p, final int q, final int n) { final char[] t = text; for (int i = 0; i < n; i++) if (t[p + i] != t[q + i]) return false; return true; }
    private void larger() { final Word[] l = new Word[2 * table.length]; final int m = l.length - 1; for (int k = 1; k < many; k++) { int i = all[k].hash * 0x9E3779B9 >>> 8 & m; while (l[i] != null) i = i + 1 & m; l[i] = all[k]; } table = l; }
    /** A number. `n` is its value, if it's below `low`. */
    private Word number(final int a, final int b, final int n) {
      if (n >= low.length || text[a] == '0' && b > a + 1) return find(Word.NUMBER, a, b, hash(a, b)); // 7 and 07 are two words
      final Word w = low[n]; return w != null ? w : (low[n] = find(Word.NUMBER, a, b, hash(a, b)));
    }
    private int hash(final int a, final int b) { int h = 0; for (int i = a; i < b; i++) h = h * 31 + text[i]; return h; }
    private void add(final Word w) { if (size == list.length) list = java.util.Arrays.copyOf(list, 2 * size); list[size++] = w == null ? 0 : w.number; }

    private UniqueString unique(final int a, final int n) { return UniqueString.uniqueStringOf(new String(text, a, n)); }
    private void whole(final Word w) { if (w.whole == null) w.whole = unique(w.at, w.size); }
    /** The parser makes a node of this piece. Each token gets its string, one after the other as the parser does it. For a string the parser also asks for the text without its backslashes. Here there are none, so that is the same one. */
    private void parsed(final Piece p) {
      if ((p.bits & SIGNS & ~signs) == 0) { if (p.fresh) for (int k = p.first, i; (i = list[k]) != 0; k++) whole(all[i]); return; }
      final char[] t = text; signs |= p.bits & SIGNS;
      for (int a = p.from; a < p.to; ) {
        final char c = t[a]; if (c == ' ') { a++; continue; } final int b = end(t, a); final boolean sign = c != '"' && !word(c), ends = sign ? c == '>' || c == '}' || c == ']' : c == '"' || c >= '0' && c <= '9' || truth(t, a, b);
        if (sign) unique(a, b - a); else { final int q = c == '"' ? 1 : 0; whole(find((byte) 0, a, b, hash(a + q, b - q))); } // it's there
        if (ends && !begun) { begun = true; Operator.VoidOperator(); } a = b;
      }
    }
    /** The file has been read. */
    void done() { table = low = null; all = java.util.Arrays.copyOf(all, many); list = java.util.Arrays.copyOf(list, size); }
  }

  /**
   * What the Generator does with the strings in it: each one gets a number for its text without the quotes, one after the other. For TRUE and FALSE it asks for three signs. The names of fields go into `fields`. False if a record has a field twice: that is an error, and then the parts have to be looked at one by one.
   */
  public boolean strings(final java.util.Set<UniqueString> fields) {
    if ((bits & TWICE) != 0) return false; if ((bits & (TRUE | FALSE | RECORD | STRING)) == 0) return true; boolean signs = false; final Words l = words;
    for (int k = first, i; (i = l.list[k]) != 0; k++) {
      final Word w = l.all[i];
      switch (w.kind) {
        case Word.STRING: inside(w); break;
        case Word.NAME: if (w.in != fields) { w.in = fields; fields.add(w.whole); } break;
        case Word.TRUTH: if (!signs) { signs = true; tla2sany.semantic.Generator.signs(); } break;
        default: break;
      }
    } return true;
  }
  /** The text of a string. */
  public UniqueString inside(final Word w) { UniqueString u = w.inside; if (u == null) w.inside = u = words.unique(w.at + 1, w.size - 2); return u; }

  /** Whether a record in it has one of these names as a field. */
  public boolean has(final java.util.Set<UniqueString> some) { final Words l = words; for (int k = first, i; (i = l.list[k]) != 0; k++) if (some.contains(l.all[i].whole)) return true; return false; }

  // ---------------------------------------------------------------- the heirs

  /** Makes the heirs if nobody has done that yet: the same nodes as from the parser. */
  @Override SyntaxTreeNode[] heirsNow() { SyntaxTreeNode[] h = heirs; if (h == null) synchronized (this) { h = heirs; if (h == null) { h = new Maker().inside(); mine(h); heirs = h; } } return h; }

  private final class Maker implements TLAplusParserConstants {
    private final char[] text = words.text; private int p = from; private final UniqueString module = getFN();
    private Token token(final int kind) {
      while (text[p] == ' ') p++; final int a = p; p = end(text, a); final Token t = new Token(); t.kind = kind; t.image = new String(text, a, p - a); t.beginLine = t.endLine = beginLine; t.beginColumn = beginColumn + a - from; t.endColumn = t.beginColumn + p - a - 1; return t;
    }
    private SyntaxTreeNode leaf(final int kind) { return new SyntaxTreeNode(module, token(kind)); }
    private char next() { while (text[p] == ' ') p++; return text[p]; }
    /** The heirs of the piece that begins at p. */
    SyntaxTreeNode[] inside() {
      final char c = next(); final boolean first = p == from; final java.util.ArrayList<SyntaxTreeNode> l = new java.util.ArrayList<>(); final Token t = token(c == '<' ? LAB : c == '{' ? LBC : LSB);
      final SyntaxTreeNode open = new SyntaxTreeNode(module, t); if (first) open.comes(before); l.add(open); final char last = c == '<' ? '>' : c == '{' ? '}' : ']';
      while (next() != last) { if (text[p] == ',') l.add(leaf(COMMA)); else l.add(c == '[' ? new SyntaxTreeNode(module, N_FieldVal, new SyntaxTreeNode[] {leaf(IDENTIFIER), leaf(MAPTO), value()}) : value()); }
      l.add(leaf(c == '<' ? RAB : c == '{' ? RBC : RSB)); return l.toArray(new SyntaxTreeNode[0]);
    }
    private SyntaxTreeNode value() {
      final char c = next(); if (c == '"') return new SyntaxTreeNode(module, N_String, token(STRING_LITERAL)); if (c >= '0' && c <= '9') return new SyntaxTreeNode(module, N_Number, new SyntaxTreeNode[] {leaf(NUMBER_LITERAL)});
      if (c == 'T' || c == 'F') return new SyntaxTreeNode(module, N_GeneralId, new SyntaxTreeNode[] {new SyntaxTreeNode(module, N_IdPrefix, new SyntaxTreeNode[0]), leaf(IDENTIFIER)}); final int k = kind(c); return new SyntaxTreeNode(module, k, inside());
    }
  }

  // ---------------------------------------------------------------- the lexer's part

  /** What the lexer has found: the text from `from` to `to`, how many nodes SANY makes of it, and what stands in it. For the parser it is a string: that can stand exactly where a whole value can. */
  static final class Piece extends Token {
    final Words words; final int from, to, first, nodes, bits; /** Whether a word in it had no string yet when the lexer came by. */ final boolean fresh;
    Piece(final Words w, final int a, final int b, final int f, final int n, final int s, final boolean x) { words = w; from = a; to = b; first = f; nodes = n; bits = s; fresh = x; final char c = w.text[a]; kind = TLAplusParserConstants.STRING_LITERAL; image = c == '<' ? "<<" : c == '{' ? "{" : "["; }
    boolean tuple() { return words.text[from] == '<'; }
    boolean record() { return words.text[from] == '['; }
  }

  /** Goes over pieces. If one isn't plain, all brackets that are still open at that place aren't plain either: nobody looks at them again (`bad`), so no character is looked at more than twice. */
  static final class Scan {
    private final int[] open = new int[DEEP], bad = new int[DEEP], like = new int[DEEP]; private final char[] kinds = new char[DEEP]; private int many, seen, end, nodes, bits; private char[] t;
    private Words words; private boolean fresh; /** The fields of the records that are open: for each bracket, where its own begin. */ private int[] fields = new int[16]; private final int[] own = new int[DEEP]; private int names;

    /** The piece that begins at `at` with `<<`, `{` or `[`; null if there is none. `size`: so many characters count. */
    Piece at(final char[] text, final int size, final int at) {
      if (many > 0 && at <= seen) { for (int i = 0; i < many; i++) if (bad[i] == at) return null; } else many = 0;
      if (words == null) words = new Words(text); final int first = words.size; t = text; end = size; nodes = bits = names = 0; fresh = false; final int to = whole(at);
      if (to < 0 || nodes < FEW || to < end && t[to] == '_') { words.size = first; return null; } // `>>_` and `]_` are other tokens
      words.add(null); return new Piece(words, at, to, first, nodes, bits, fresh);
    }
    void done() { if (words != null) words.done(); }
    /** One more word for the list. */
    private Word put(final Word w) { words.add(w); fresh |= w.whole == null; return w; }
    /** It isn't plain, because of the character at `p`. */
    private int no(final int p, final int depth) { many = depth; System.arraycopy(open, 0, bad, 0, depth); seen = p; return -1; }
    private int skip(int p) { while (p < end && t[p] == ' ') p++; return p; }

    private int whole(int p) {
      int depth = 0, kind; final char[] t = this.t; final int end = this.end;
      for (; ; ) {
        // A value begins at p.
        p = skip(p); if (p >= end) return no(p, depth); final char c = t[p]; int q;
        if (c == '<' || c == '{' || c == '[') {
          if (depth == DEEP || c == '<' && (p + 1 >= end || t[p + 1] != '<')) return no(p, depth); open[depth] = p; like[depth] = 0; own[depth] = names; kinds[depth++] = c; if (depth > SHALLOW) bits |= HARD; bits |= c == '<' ? TUPLE : c == '{' ? SET : RECORD; nodes++; p += c == '<' ? 2 : 1;
          if (c == '[') { q = field(p, depth); if (q < 0) return no(p, depth); p = q; continue; }
          p = skip(p); q = close(p, c); if (q < 0) continue; depth--; kind = kind(c, 0);
        } else {
          kind = 3; if (c >= '0' && c <= '9') { q = number(p); bits |= NUMBER; kind = 1; } else if (c == '"') { q = string(p); bits |= STRING; kind = 2; } else if (c == 'T') { q = truth(p, "TRUE"); bits |= TRUE; } else if (c == 'F') { q = truth(p, "FALSE"); bits |= FALSE; } else q = -1;
          if (q < 0) return no(p, depth); nodes++;
        }
        // A value has ended in front of q.
        for (p = q; ; ) {
          if (depth == 0) return p; p = skip(p); if (p >= end) return no(p, depth); final char k = kinds[depth - 1]; final int had = like[depth - 1];
          if (had == 0) like[depth - 1] = kind; else if (had != kind || kind == OTHER) { like[depth - 1] = OTHER; if (k == '{') bits |= HARD; }
          if (t[p] == ',') { p++; bits |= COMMAS; if (k == '[') { q = field(p, depth); if (q < 0) return no(p, depth); p = q; } break; }
          q = close(p, k); if (q < 0 || depth > 1 && q < end && t[q] == '_') return no(p, depth); p = q; depth--; kind = kind(k, like[depth]); names = own[depth];
        }
      }
    }
    /**
     * The kind of a value, if all that is in it is of one kind, too: 1 a number, 2 a string, 3 TRUE or FALSE; for a list or a set that of its members, and three more bits, which is enough for `SHALLOW` brackets. Any two values of the same kind can be compared, so a set of them can be sorted. `OTHER`: nobody knows here. That are all records, too.
     */
    private static int kind(final char k, final int like) { return k == '[' || like == OTHER ? OTHER : like << 3 | (k == '<' ? 4 : 5); }
    private static final int OTHER = 7;
    /** Behind the bracket that closes one of the kind `k`, or -1 if there is none at p. */
    private int close(final int p, final char k) { if (p >= end) return -1; if (k == '<') return t[p] == '>' && p + 1 < end && t[p + 1] == '>' ? p + 2 : -1; return t[p] == (k == '{' ? '}' : ']') ? p + 1 : -1; }
    /** Behind `name |->`, or -1. The nodes are those of the pair and of the name. */
    private int field(int p, final int depth) {
      p = name(skip(p)); if (p < 0) return -1; p = skip(p); if (p + 2 >= end || t[p] != '|' || t[p + 1] != '-' || t[p + 2] != '>') return -1; nodes += 2;
      final int w = words.list[words.size - 1]; for (int i = own[depth - 1]; i < names; i++) if (fields[i] == w) bits |= TWICE; if (names == fields.length) fields = java.util.Arrays.copyOf(fields, 2 * names); fields[names++] = w; return p + 3;
    }
    /** Behind a name that is no word of the language, whatever that may be: those have no small letter, but for `WF_` and `SF_`, where anything can come behind. -1 if there is none. */
    private int name(int p) {
      final int a = p; int h = 0; boolean small = false; for (; p < end; p++) { final char c = t[p]; if (c >= 'a' && c <= 'z') small = true; else if (!word(c)) break; h = h * 31 + c; }
      if (!small || t[a] >= '0' && t[a] <= '9' || t[a + 1] == 'F' && (t[a] == 'W' || t[a] == 'S') || !ends(p)) return -1; put(words.find(Word.NAME, a, p, h)); return p;
    }
    /** Behind a number that an int has room for, or -1: a name can begin with a digit, too. */
    private int number(int p) { final int a = p; int n = 0; while (p < end && t[p] >= '0' && t[p] <= '9') n = n * 10 + t[p++] - '0'; if (p - a > 9 || !ends(p)) return -1; final Word w = words.number(a, p, n); if (w.whole == null) put(w); return p; }
    /** Behind a string, or -1: with a backslash in it two texts belong to it, and behind a tab the columns go on differently. */
    private int string(int p) { final int a = p; int h = 0; for (p++; p < end; p++) { final char c = t[p]; if (c == '"') { if (!ends(p + 1)) return -1; put(words.find(Word.STRING, a, p + 1, h)); return p + 1; } if (c == '\\' || c < ' ') return -1; if (c > 255) bits |= HARD; h = h * 31 + c; } return -1; }
    private int truth(int p, final String s) { final int n = s.length(); if (p + n >= end) return -1; for (int i = 0; i < n; i++) if (t[p + i] != s.charAt(i)) return -1; if (!ends(p + n)) return -1; put(words.find(Word.TRUTH, p, p + n, words.hash(p, p + n))); return p + n; }
    /** Whether a value or a name can end in front of p: what stands there is one of the characters that a piece is made of. */
    private boolean ends(final int p) { if (p + 1 >= end) return false; final char c = t[p]; return c == ' ' || c == ',' || c == '}' || c == ']' || c == '>' && t[p + 1] == '>' || c == '|' && t[p + 1] == '-'; }
  }
}
