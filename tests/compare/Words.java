package tla2sany.parser;

import java.util.*;
import util.UniqueString;

/**
 * Words SEED COUNT: whether the list of words that the lexer writes for the pieces of plain data of a file (`Plain.Words`) says for each piece what stands in it. This goes over each text once more with a simple loop, and compares: which words are there, in which order, which strings they have, which fields the records have, and whether one has a field twice.
 * Between the pieces there is text that begins like one and isn't: what the lexer has written down for that must be gone again. And the strings get their numbers in the order in which SANY's parser would have asked for them, each token once more with a simple loop.
 *
 * It's in the package of `Plain`, because nobody else can see the lexer's part: `javac -cp CLASSES:tla2tools.jar -d OUT Words.java`, then `java -cp OUT:CLASSES:tla2tools.jar tla2sany.parser.Words 1 3000`.
 */
public class Words {
  static Random r; static int turn;
  static int n(int k) { return r.nextInt(k); }
  static String one(String... l) { return l[n(l.length)]; }
  /** Some are there again and again, some have the same letters in another order, some have the same number as `String.hashCode`, and some are new. */
  static String word() { return n(12) == 0 ? one(SAME) : n(3) == 0 ? one("a", "b", "ab", "ba", "Aa", "BB", "AaBB", "BBAa", "x1", "value", "TRUEx", "k") : (char) ('a' + n(26)) + "" + n(1 << 1 + n(20)) + "w" + (n(3) == 0 ? turn : ""); }
  /** A name, and one that begins with it and has the same number: the letters behind `a` add up to nothing. */
  static final String[] SAME = {"a", "a" + nothing("a".hashCode())};
  static String nothing(final int h) {
    final Random r = new Random(1); final String l = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_";
    for (; ; ) { int x = h; final StringBuilder b = new StringBuilder(); for (int i = 0; i < 4; i++) { final char c = l.charAt(r.nextInt(l.length())); b.append(c); x = x * 31 + c; }
      // Seven more letters. Their numbers are the digits of what is missing, by 31.
      long left = (h - x * 1742810335) & 0xFFFFFFFFL; left += (long) r.nextInt(20) << 32; final char[] d = new char[7]; boolean ok = true; // 1742810335 is 31^7
      for (int i = 6; i >= 0 && ok; i--) { int c = -1; for (int k = 0; k < l.length(); k++) if ((left - l.charAt(k)) % 31 == 0 && left >= l.charAt(k)) c = l.charAt(k); ok = c >= 0; if (ok) { d[i] = (char) c; left = (left - c) / 31; } }
      if (ok && left == 0) return b.append(d).toString(); }
  }
  static String gap() { return n(4) == 0 ? "  ".substring(n(3)) : ""; }
  static String value(final int deep) {
    final int k = n(deep > 5 ? 5 : 10);
    if (k < 2) return n(9) == 0 ? "0" + n(20) : "" + n(1 << 1 + n(29)); if (k < 4) return '"' + (n(9) == 0 ? "" : n(20) == 0 ? "\u00e9\u4e2d" : n(9) == 0 ? "a b" : word()) + '"'; if (k < 5) return one("TRUE", "FALSE");
    final char c = k < 7 ? '<' : k < 8 ? '{' : '['; final int m = c == '[' ? 1 + n(4) : n(5); final StringBuilder b = new StringBuilder(c == '<' ? "<<" : "" + c);
    for (int i = 0; i < m; i++) { b.append(i > 0 ? "," : "").append(gap()); if (c == '[') { String f = word(); while (f.startsWith("TRUE") || f.equals("BB")) f = word(); b.append(f).append(gap()).append("|->").append(gap()); } b.append(value(deep + 1)).append(gap()); }
    return b.append(c == '<' ? ">>" : c == '{' ? "}" : "]").toString();
  }
  /** What the list should say: words in their order, all strings of the parser in theirs, the names of fields, and whether one of them is twice in a record. */
  static final class Want { final List<String> words = new ArrayList<>(), tokens = new ArrayList<>(); final Set<String> fields = new LinkedHashSet<>(); boolean twice; }
  static boolean letter(final char c) { return Character.isLetterOrDigit(c) || c == '_'; }
  static Want want(final String t, int p, final int q) {
    final Want w = new Want(); final ArrayDeque<Set<String>> open = new ArrayDeque<>(); String last = null;
    while (p < q) {
      final char c = t.charAt(p); int e = p + 1; if (c == ' ') { p++; continue; }
      if (c == '<' || c == '>') e = p + 2; else if (c == '|') e = p + 3; else if (c == '"') e = t.indexOf('"', p + 1) + 1; else if (letter(c)) while (letter(t.charAt(e))) e++;
      final String s = t.substring(p, e); w.tokens.add(s); if (c == '"' || letter(c) && !Character.isDigit(c)) w.words.add(s);
      if (c == '[') open.push(new HashSet<>()); if (c == ']') open.pop(); if (c == '|') { w.fields.add(last); if (!open.peek().add(last)) w.twice = true; } last = s; p = e;
    } return w;
  }
  /** How many nodes SANY makes of a piece: one for each value, and for each pair in a record one and another one for its name. */
  static int nodes(final List<String> tokens) { int n = 0; for (final String s : tokens) { final char c = s.charAt(0); if (c == '<' || c == '{' || c == '[' || c == '"' || letter(c)) n++; else if (c == '|') n++; } return n; }
  static int wrong; static void wrong(final String s) { if (wrong++ < 8) System.out.println(s.length() > 600 ? s.substring(0, 600) : s); }

  /** A checkpoint brings in its strings. If there are others already, one text can have two of them, and then nobody may count on it that it has one: the parser makes no pieces. If the table is empty, as at the beginning of TLC, it does. */
  static void twice(final boolean first) throws java.io.IOException {
    final java.nio.file.Path d = java.nio.file.Files.createTempDirectory("words"); final String f = d.toString(); if (first) util.InternTable.class.getName(); UniqueString.internTbl.beginChkpt(f); UniqueString.internTbl.commitChkpt(f); UniqueString.internTbl.recover(f);
    for (final java.io.File x : d.toFile().listFiles()) x.delete(); d.toFile().delete(); final boolean pieces = new TLAplusParser(new tla2sany.output.SilentSanyOutput(), "---- MODULE M ----\nA == <<1, 2, 3>>\n====\n".getBytes()).token_source.plain != null; if (pieces != first) wrong("pieces after a checkpoint " + (first ? "at the beginning: " : "behind other strings: ") + pieces);
  }

  public static void main(final String[] a) throws java.io.IOException {
    if (UniqueString.internTbl.names() == 0) twice(true); else wrong("there are strings already");
    // What the parser has asked for before it comes to the first piece. The last one only comes with the end of an expression.
    final UniqueString module = UniqueString.uniqueStringOf("M"); SyntaxTreeNode.class.getName(); new SyntaxTreeNode(module, 0, new SyntaxTreeNode[0]); Operator.VoidOperator();
    if (SAME[0].hashCode() != SAME[1].hashCode()) wrong(SAME[1] + " doesn't have the same number");
    final int count = Integer.parseInt(a[1]); long pieces = 0, none = 0, words = 0, twice = 0, fresh = 0;
    for (turn = 0; turn < count; turn++) {
      r = new Random(Long.parseLong(a[0]) * 1000003 + turn); final StringBuilder b = new StringBuilder(); final int m = 1 + n(40); final int[] at = new int[m];
      for (int i = 0; i < m; i++) { at[i] = b.length(); String v = value(0); if (n(4) == 0) { final int k = n(v.length() + 1); v = v.substring(0, k) + one("\n", "\t", "x", "\\", "_", "", "[", "1.5") + v.substring(k); } b.append(v).append(one(" ", "\n", "_", "", " /\\ ", ")")); }
      final String t = b.toString(); final char[] text = t.toCharArray(); final Plain.Scan s = new Plain.Scan(); final List<Plain> l = new ArrayList<>(); final List<Want> w = new ArrayList<>(); final List<String> order = new ArrayList<>();
      for (int i = 0; i < m; i++) {
        final char c = t.charAt(at[i]); if (c != '[' && c != '{' && c != '<') continue; final Plain.Piece p = s.at(text, t.length(), at[i]); if (p == null) { none++; continue; } if (p.to < t.length() && t.charAt(p.to) == '_') wrong("a piece in front of _: " + t.substring(p.from, p.to));
        final int before = util.UniqueString.internTbl.names(); l.add(new Plain(module, p)); final Want x = want(t, p.from, p.to); w.add(x); pieces++; words += x.words.size(); if (p.fresh) fresh++;
        // Each token has its string now, and the new ones have the next numbers, in the order of the text.
        int top = before; for (final String z : x.tokens) { final UniqueString u = UniqueString.internTbl.find(z); if (u == null) { wrong("no string for " + z + " in " + t.substring(p.from, p.to)); break; } if (u.getTok() > top) { if (u.getTok() > top + 1) { wrong("out of turn: " + z + " in " + t.substring(p.from, p.to)); break; } top = u.getTok(); } }
      }
      s.done();
      int end = 0; final Map<String, Plain.Word> once = new HashMap<>();
      for (int i = 0; i < l.size(); i++) {
        final Plain p = l.get(i); final Want x = w.get(i); final String z = t.substring(p.from, p.to); final List<String> got = new ArrayList<>(); final Set<UniqueString> f = new LinkedHashSet<>();
        if (p.nodes != nodes(x.tokens)) wrong(p.nodes + " nodes, not " + nodes(x.tokens) + " in " + z);
        if (p.first != end) wrong("something stands in front of the words of " + z); for (end = p.first; p.words.at(end) != null; end++) { } end++;
        for (int k = p.first; p.words.at(k) != null; k++) { final Plain.Word y = p.words.at(k); final String g = t.substring(y.at, y.at + y.size); final Plain.Word had = once.put(g, y); if (had != null && had != y) wrong(g + " is there twice"); if (y.kind == Plain.Word.NUMBER) continue; got.add(g); if (y.name() != UniqueString.uniqueStringOf(g)) wrong("another string for " + g); if (y.kind == Plain.Word.STRING && p.inside(y) != UniqueString.uniqueStringOf(g.substring(1, g.length() - 1))) wrong("another string in " + g); }
        if (!got.equals(x.words)) wrong("words " + got + ", not " + x.words + " in " + z); final boolean ok = p.strings(f); if (ok == x.twice) wrong("a field twice: " + x.twice + " in " + z); if (x.twice) { twice++; continue; }
        final Set<String> names = new LinkedHashSet<>(); for (final UniqueString u : f) names.add(u.toString()); if (!names.equals(x.fields)) wrong("fields " + names + ", not " + x.fields + " in " + z);
        for (final String y : new String[] {"a", "ab", "value", "nowhere"}) if (p.has(Set.of(UniqueString.uniqueStringOf(y))) != x.fields.contains(y)) wrong("has " + y + "? " + z);
      }
    }
    twice(false); System.out.println(count + " texts: " + pieces + " pieces with " + words + " words, in " + fresh + " of them a new one, in " + twice + " a field twice; " + none + " times no piece; " + wrong + " wrong"); if (wrong > 0 || twice == 0 || none == 0 || fresh == 0 || fresh == pieces) System.exit(1);
  }
}
