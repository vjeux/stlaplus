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
 * **Strings and names have the same numbers as always.** TLC orders strings by them, so by which one it has seen first. The node takes them for its parts when it is made, in the order in which the parser would have done it ({@link Names}).
 *
 * `-Dstla.plain=false`: there are no such nodes. For tests: `-Dstla.plain=open`: the parts are always there. `-Dstla.plain.check=true`: it's a mistake if a file is read once more and there is no error in it; without this, that would only take longer.
 */
public final class Plain extends SyntaxTreeNode {
  private static final String HOW = System.getProperty("stla.plain", "true");
  public static final boolean ON = !HOW.equals("false"), OPEN = HOW.equals("open");
  static final boolean CHECK = Boolean.getBoolean("stla.plain.check");

  /** What stands in it. */
  public static final int TRUE = 1, FALSE = 2, RECORD = 4, NUMBER = 8, STRING = 16;
  /** So many pieces can stand in each other. */
  private static final int DEEP = 50;
  /** With fewer nodes a piece isn't worth it. */
  private static final int FEW = 4;

  /** The text of the file, where the piece stands in it, how many nodes SANY makes of it, and what stands in it. Nobody may write into the text. */
  public final char[] text; public final int from, to, nodes, bits;
  /** SANY's own operators at the time when this was read: the parts of the node that the Generator makes have these symbols. Each new specification gets new ones. */
  public volatile tla2sany.semantic.Context symbols;
  /** The comments in front of it: they belong to its first token. */
  private final String[] before; private volatile SyntaxTreeNode[] heirs;

  Plain(final UniqueString module, final Piece p, final Names names) {
    super(module, kind(p.text[p.from]), p); text = p.text; from = p.from; to = p.to; nodes = p.nodes; bits = p.bits; before = comments(p); names.all(text, from, to); if (OPEN) heirsNow();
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

  /** The strings of the pieces that one thread has seen. The same few come again and again, and here nobody needs a lock or a new String to find them. */
  public static final class Names {
    private UniqueString[] l = new UniqueString[1 << 10]; private Object[] kept = new Object[1 << 10]; private int many, turn = util.InternTable.turn();
    /** The unique string for the text from `a` to `b`. */
    public UniqueString of(final char[] t, final int a, final int b) { final int i = find(t, a, b); return l[i]; } // `find` can take another table
    /** The same for its place in here, which is good until the next question. Whoever has this object can keep something there (`keep`, `kept`). */
    public int find(final char[] t, final int a, final int b) {
      if (turn != util.InternTable.turn() || 2 * many > l.length) { turn = util.InternTable.turn(); final int n = 2 * many > l.length ? 2 * l.length : l.length; l = new UniqueString[n]; kept = new Object[n]; many = 0; }
      int h = b - a; for (int i = a; i < b; i++) h = h * 31 + t[i]; h *= 0x9E3779B9; final int m = l.length - 1;
      for (int i = h >>> 8 & m; ; i = i + 1 & m) { final UniqueString u = l[i]; if (u != null) { if (same(u.toString(), t, a, b)) return i; continue; } l[i] = UniqueString.uniqueStringOf(new String(t, a, b - a)); many++; return i; }
    }
    public UniqueString at(final int i) { return l[i]; }
    public Object kept(final int i) { return kept[i]; }
    public void keep(final int i, final Object o) { kept[i] = o; }
    private static boolean same(final String s, final char[] t, final int a, final int b) { if (s.length() != b - a) return false; for (int i = a; i < b; i++) if (s.charAt(i - a) != t[i]) return false; return true; }
    /** Gives each token its number, one after the other as the parser does. For a string the parser also asks for the text without its backslashes. Here there are none, so that is the same one. */
    private void all(final char[] t, final int from, final int to) { for (int p = from; p < to; ) { if (t[p] == ' ') { p++; continue; } final int q = end(t, p); of(t, p, q); if (!begun && ends(t, p, q)) { begun = true; Operator.VoidOperator(); } p = q; } }
    /** Whether an expression has come to its end already. The first one of all makes an operator for the parser's stack there, and that has a name, too. */
    private boolean begun;
    private static boolean ends(final char[] t, final int p, final int q) { final char c = t[p]; return c == '"' || c == '>' || c == '}' || c == ']' || c >= '0' && c <= '9' || truth(t, p, q); }
  }

  /**
   * What the Generator does with the strings in it: each one gets a number for its text without the quotes, one after the other. For TRUE and FALSE it asks for three signs. The names of fields go into `fields`. False if a record has a field twice: that is an error, and then the parts have to be looked at one by one.
   */
  public boolean strings(final Names names, final java.util.Set<UniqueString> fields) {
    if ((bits & ~NUMBER) == 0) return true; final char[] t = text; UniqueString[] row = new UniqueString[8]; int n = 0, first = 0; final int[] up = new int[DEEP + 1]; int depth = 0; boolean signs = false, once = true;
    for (int p = from; p < to; ) {
      final char c = t[p]; final int q = c == ' ' ? p + 1 : end(t, p);
      switch (c) {
        case ' ': case '<': case '>': case '{': case '}': case ',': case '|': break;
        case '[': up[depth++] = first; first = n; break;
        case ']': n = first; first = up[--depth]; break;
        case '"': names.of(t, p + 1, q - 1); break;
        default: if (c >= '0' && c <= '9') break;
          if (truth(t, p, q)) { if (!signs) { signs = true; tla2sany.semantic.Generator.signs(); } break; }
          final UniqueString u = names.of(t, p, q); for (int i = first; i < n; i++) once &= row[i] != u; if (n == row.length) row = java.util.Arrays.copyOf(row, 2 * n); row[n++] = u; fields.add(u);
      } p = q;
    } return once;
  }

  /** Whether a record in it has one of these names as a field. */
  public boolean has(final Names names, final java.util.Set<UniqueString> some) {
    final char[] t = text; int a = 0, b = 0; for (int p = from; p < to; ) { final char c = t[p]; if (c == ' ') { p++; continue; } final int q = end(t, p); if (c == '|' && some.contains(names.of(t, a, b))) return true; a = p; b = q; p = q; } return false;
  }

  // ---------------------------------------------------------------- the heirs

  /** Makes the heirs if nobody has done that yet: the same nodes as from the parser. */
  @Override SyntaxTreeNode[] heirsNow() { SyntaxTreeNode[] h = heirs; if (h == null) synchronized (this) { h = heirs; if (h == null) { h = new Maker().inside(); mine(h); heirs = h; } } return h; }

  private final class Maker implements TLAplusParserConstants {
    private int p = from; private final UniqueString module = getFN();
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
    final char[] text; final int from, to, nodes, bits;
    Piece(final char[] t, final int a, final int b, final int n, final int s) { text = t; from = a; to = b; nodes = n; bits = s; kind = TLAplusParserConstants.STRING_LITERAL; image = t[a] == '<' ? "<<" : t[a] == '{' ? "{" : "["; }
    boolean tuple() { return text[from] == '<'; }
  }

  /** Goes over pieces. If one isn't plain, all brackets that are still open at that place aren't plain either: nobody looks at them again (`bad`), so no character is looked at more than twice. */
  static final class Scan {
    private final int[] open = new int[DEEP], bad = new int[DEEP]; private final char[] kinds = new char[DEEP]; private int many, seen, end, nodes, bits; private char[] t;

    /** The piece that begins at `at` with `<<`, `{` or `[`; null if there is none. `size`: so many characters count. */
    Piece at(final char[] text, final int size, final int at) {
      if (many > 0 && at <= seen) { for (int i = 0; i < many; i++) if (bad[i] == at) return null; } else many = 0;
      t = text; end = size; nodes = bits = 0; final int to = whole(at); if (to < 0 || nodes < FEW) return null;
      if (to < end && t[to] == '_') return null; // `>>_` and `]_` are other tokens
      return new Piece(text, at, to, nodes, bits);
    }
    /** It isn't plain, because of the character at `p`. */
    private int no(final int p, final int depth) { many = depth; System.arraycopy(open, 0, bad, 0, depth); seen = p; return -1; }
    private int skip(int p) { while (p < end && t[p] == ' ') p++; return p; }

    private int whole(int p) {
      int depth = 0; final char[] t = this.t; final int end = this.end;
      for (; ; ) {
        // A value begins at p.
        p = skip(p); if (p >= end) return no(p, depth); final char c = t[p]; int q;
        if (c == '<' || c == '{' || c == '[') {
          if (depth == DEEP || c == '<' && (p + 1 >= end || t[p + 1] != '<')) return no(p, depth); open[depth] = p; kinds[depth++] = c; nodes++; p += c == '<' ? 2 : 1;
          if (c == '[') { bits |= RECORD; q = field(p); if (q < 0) return no(p, depth); p = q; continue; }
          p = skip(p); q = close(p, c); if (q < 0) continue; depth--;
        } else {
          if (c >= '0' && c <= '9') { q = number(p); bits |= NUMBER; } else if (c == '"') { q = string(p); bits |= STRING; } else if (c == 'T') { q = truth(p, "TRUE"); bits |= TRUE; } else if (c == 'F') { q = truth(p, "FALSE"); bits |= FALSE; } else q = -1;
          if (q < 0) return no(p, depth); nodes++;
        }
        // A value has ended in front of q.
        for (p = q; ; ) {
          if (depth == 0) return p; p = skip(p); if (p >= end) return no(p, depth); final char k = kinds[depth - 1];
          if (t[p] == ',') { p++; if (k == '[') { q = field(p); if (q < 0) return no(p, depth); p = q; } break; }
          q = close(p, k); if (q < 0 || depth > 1 && q < end && t[q] == '_') return no(p, depth); p = q; depth--;
        }
      }
    }
    /** Behind the bracket that closes one of the kind `k`, or -1 if there is none at p. */
    private int close(final int p, final char k) { if (p >= end) return -1; if (k == '<') return t[p] == '>' && p + 1 < end && t[p + 1] == '>' ? p + 2 : -1; return t[p] == (k == '{' ? '}' : ']') ? p + 1 : -1; }
    /** Behind `name |->`, or -1. The nodes are those of the pair and of the name. */
    private int field(int p) { p = name(skip(p)); if (p < 0) return -1; p = skip(p); if (p + 2 >= end || t[p] != '|' || t[p + 1] != '-' || t[p + 2] != '>') return -1; nodes += 2; return p + 3; }
    /** Behind a name that is no word of the language, whatever that may be: those have no small letter, but for `WF_` and `SF_`, where anything can come behind. -1 if there is none. */
    private int name(int p) {
      final int a = p; boolean small = false; for (; p < end; p++) { final char c = t[p]; if (c >= 'a' && c <= 'z') small = true; else if (!word(c)) break; }
      return !small || t[a] >= '0' && t[a] <= '9' || t[a + 1] == 'F' && (t[a] == 'W' || t[a] == 'S') || !ends(p) ? -1 : p;
    }
    /** Behind a number that an int has room for, or -1: a name can begin with a digit, too. */
    private int number(int p) { final int a = p; while (p < end && t[p] >= '0' && t[p] <= '9') p++; return p - a > 9 || !ends(p) ? -1 : p; }
    /** Behind a string, or -1: with a backslash in it two texts belong to it, and behind a tab the columns go on differently. */
    private int string(int p) { for (p++; p < end; p++) { final char c = t[p]; if (c == '"') return ends(p + 1) ? p + 1 : -1; if (c == '\\' || c < ' ') return -1; } return -1; }
    private int truth(int p, final String s) { final int n = s.length(); if (p + n >= end) return -1; for (int i = 0; i < n; i++) if (t[p + i] != s.charAt(i)) return -1; return ends(p + n) ? p + n : -1; }
    /** Whether a value or a name can end in front of p: what stands there is one of the characters that a piece is made of. */
    private boolean ends(final int p) { if (p + 1 >= end) return false; final char c = t[p]; return c == ' ' || c == ',' || c == '}' || c == ']' || c == '>' && t[p + 1] == '>' || c == '|' && t[p + 1] == '-'; }
  }
}
