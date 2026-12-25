package java.util.regex;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Regular expressions, matched by backtracking in the order Java tries things. */
public final class Pattern implements java.io.Serializable {
  public static final int UNIX_LINES = 1, CASE_INSENSITIVE = 2, COMMENTS = 4, MULTILINE = 8, LITERAL = 16, DOTALL = 32, UNICODE_CASE = 64, CANON_EQ = 128;

  private final String pattern;
  private final int flags;
  final Node root;
  final int groups, loops;
  final boolean wide;
  final Map<String, Integer> names;

  private Pattern(String p, int flags) {
    pattern = p;
    this.flags = flags;
    if (pattern.isEmpty()) { root = new End(); groups = loops = 0; wide = false; names = new HashMap<>(); return; }
    Parser x = new Parser(p, flags);
    root = x.parse();
    groups = x.groups;
    loops = x.loops();
    wide = x.wide;
    names = x.names;
  }
  public static Pattern compile(String regex) { return new Pattern(regex, 0); }
  public static Pattern compile(String regex, int flags) { if ((flags & ~0x1ff) != 0) throw new IllegalArgumentException("Unknown flag 0x" + Integer.toHexString(flags)); return new Pattern(regex, flags); }
  public static boolean matches(String regex, CharSequence input) { return compile(regex).matcher(input).matches(); }
  public static String quote(String s) { if (s.indexOf("\\E") < 0) return "\\Q" + s + "\\E"; return "\\Q" + s.replace("\\E", "\\E\\\\E\\Q") + "\\E"; }
  public String pattern() { return pattern; }
  public String toString() { return pattern; }
  public int flags() { return flags; }
  public Matcher matcher(CharSequence input) { return new Matcher(this, input); }
  public Predicate<String> asPredicate() { return s -> matcher(s).find(); }
  public Predicate<String> asMatchPredicate() { return s -> matcher(s).matches(); }
  public Stream<String> splitAsStream(CharSequence input) { return Arrays.stream(split(input)); }
  public String[] split(CharSequence input) { return split(input, 0); }
  public String[] split(CharSequence input, int limit) {
    List<String> l = new ArrayList<>();
    int at = 0;
    for (Matcher m = matcher(input); m.find() && (limit <= 0 || l.size() < limit - 1); at = m.end()) {
      // A match of nothing at the start gives no empty first part.
      if (at == 0 && m.start() == 0 && m.end() == 0) continue;
      l.add(input.subSequence(at, m.start()).toString());
    }
    if (at == 0 && l.isEmpty()) return new String[] {input.toString()};
    l.add(input.subSequence(at, input.length()).toString());
    int n = l.size();
    if (limit == 0) while (n > 0 && l.get(n - 1).isEmpty()) n--;
    return l.subList(0, n).toArray(new String[0]);
  }

  // ---------------------------------------------------------------- the program: each node matches, then asks the next one

  static abstract class Node { Node next; abstract boolean match(Matcher m, int i); }
  static final class End extends Node { boolean match(Matcher m, int i) { if (m.whole && i != m.to) return false; m.last = i; return true; } }
  static final class Empty extends Node { boolean match(Matcher m, int i) { return next.match(m, i); } }

  /** A set of characters. */
  static abstract class Chars extends Node {
    abstract boolean has(int c);
    boolean match(Matcher m, int i) { if (i >= m.to) { m.hitEnd = true; return false; } int c = m.at(i); return has(c) && next.match(m, i + Character.charCount(c)); }
  }
  static final class One extends Chars { final int c; One(int c) { this.c = c; } boolean has(int x) { return x == c; } }
  static final class OneFold extends Chars { final int a, b; OneFold(int c) { a = Character.toLowerCase(c); b = Character.toUpperCase(c); } boolean has(int x) { return x == a || x == b; } }
  static final class Range extends Chars { final int a, b; Range(int a, int b) { this.a = a; this.b = b; } boolean has(int x) { return x >= a && x <= b; } }
  static final class Fold extends Chars { final Chars s; Fold(Chars s) { this.s = s; } boolean has(int x) { return s.has(x) || s.has(Character.toUpperCase(x)) || s.has(Character.toLowerCase(x)); } }
  static final class Union extends Chars { final List<Chars> l = new ArrayList<>(); boolean has(int x) { for (Chars c : l) if (c.has(x)) return true; return false; } }
  static final class Both extends Chars { final Chars a, b; Both(Chars a, Chars b) { this.a = a; this.b = b; } boolean has(int x) { return a.has(x) && b.has(x); } }
  static final class Not extends Chars { final Chars s; Not(Chars s) { this.s = s; } boolean has(int x) { return !s.has(x); } }
  static final class Kind extends Chars {
    final char k;
    Kind(char k) { this.k = k; }
    boolean has(int c) {
      switch (k) {
        case 'd': return c >= '0' && c <= '9';
        case 'w': return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
        case 's': return c == ' ' || c >= 9 && c <= 13;
        case 'h': return c == ' ' || c == 9 || c == 0xa0 || c == 0x1680 || c == 0x180e || c >= 0x2000 && c <= 0x200a || c == 0x202f || c == 0x205f || c == 0x3000;
        case 'v': return c >= 10 && c <= 13 || c == 0x85 || c == 0x2028 || c == 0x2029;
        case '.': return c != '\n' && c != '\r' && c != 0x85 && c != 0x2028 && c != 0x2029;
        case 'a': return true;
        case 'L': return Character.isLetter(c);
        case 'l': return c >= 'a' && c <= 'z';
        case 'u': return c >= 'A' && c <= 'Z';
        case 'U': return Character.isUpperCase(c);
        case 'P': return c > 32 && c < 127 && !Character.isLetterOrDigit(c);
        case 'c': return c < 32 || c == 127;
        default: return c < 128;
      }
    }
  }

  static final class Text extends Node {
    final String s;
    Text(String s) { this.s = s; }
    boolean match(Matcher m, int i) {
      for (int k = 0; k < s.length(); k++) { if (i + k >= m.to) { m.hitEnd = true; return false; } if (m.text.charAt(i + k) != s.charAt(k)) return false; }
      return next.match(m, i + s.length());
    }
  }
  /** `x*` and the like, where x is a single character: no recursion. */
  static final class Repeat extends Node {
    final Chars c; final int min, max; final char how; // g greedy, l lazy, p possessive
    Repeat(Chars c, int min, int max, char how) { this.c = c; this.min = min; this.max = max; this.how = how; }
    boolean match(Matcher m, int i) {
      int n = 0;
      if (how == 'l') {
        while (n < min) { if (i >= m.to) { m.hitEnd = true; return false; } int x = m.at(i); if (!c.has(x)) return false; i += Character.charCount(x); n++; }
        while (true) {
          if (next.match(m, i)) return true;
          if (n >= max) return false;
          if (i >= m.to) { m.hitEnd = true; return false; }
          int x = m.at(i);
          if (!c.has(x)) return false;
          i += Character.charCount(x);
          n++;
        }
      }
      int from = i;
      while (n < max) { if (i >= m.to) { m.hitEnd = true; break; } int x = m.at(i); if (!c.has(x)) break; i += Character.charCount(x); n++; }
      if (n < min) return false;
      if (how == 'p') return next.match(m, i);
      while (true) {
        if (next.match(m, i)) return true;
        if (n-- <= min) return false;
        i--;
        if (i > from && Character.isLowSurrogate(m.text.charAt(i)) && Character.isHighSurrogate(m.text.charAt(i - 1))) i--;
      }
    }
  }
  /** Repeats a group. `body` ends in a [[Again]] that comes back here. */
  static final class Loop extends Node {
    Node body; final int min, max, slot; final char how;
    Loop(int min, int max, char how, int slot) { this.min = min; this.max = max; this.how = how; this.slot = slot; }
    boolean match(Matcher m, int i) {
      int n = m.counts[slot], s = m.starts[slot];
      m.counts[slot] = 0;
      m.starts[slot] = -1;
      boolean r = step(m, i);
      m.counts[slot] = n;
      m.starts[slot] = s;
      return r;
    }
    boolean step(Matcher m, int i) {
      int n = m.counts[slot], s = m.starts[slot];
      // A round that matched nothing ends the loop.
      if (n >= min && i == s) return next.match(m, i);
      if (n < min || how == 'g' && n < max) { if (round(m, i, n, s)) return true; if (n < min) return false; return next.match(m, i); }
      if (how == 'l') return next.match(m, i) || n < max && round(m, i, n, s);
      return next.match(m, i);
    }
    private boolean round(Matcher m, int i, int n, int s) {
      m.counts[slot] = n + 1;
      m.starts[slot] = i;
      if (body.match(m, i)) return true;
      m.counts[slot] = n;
      m.starts[slot] = s;
      return false;
    }
  }
  static final class Again extends Node { final Loop l; Again(Loop l) { this.l = l; } boolean match(Matcher m, int i) { return l.step(m, i); } }
  static final class Open extends Node {
    final int g;
    Open(int g) { this.g = g; }
    boolean match(Matcher m, int i) { int o = m.opens[g]; m.opens[g] = i; if (next.match(m, i)) return true; m.opens[g] = o; return false; }
  }
  static final class Close extends Node {
    final int g;
    Close(int g) { this.g = g; }
    boolean match(Matcher m, int i) {
      int a = m.g[2 * g], b = m.g[2 * g + 1];
      m.g[2 * g] = m.opens[g];
      m.g[2 * g + 1] = i;
      if (next.match(m, i)) return true;
      m.g[2 * g] = a;
      m.g[2 * g + 1] = b;
      return false;
    }
  }
  static final class Choice extends Node { final List<Node> l = new ArrayList<>(); boolean match(Matcher m, int i) { for (Node n : l) if (n.match(m, i)) return true; return false; } }
  static final class Back extends Node {
    final int g; final boolean fold;
    Back(int g, boolean fold) { this.g = g; this.fold = fold; }
    boolean match(Matcher m, int i) {
      int a = m.g[2 * g], n = m.g[2 * g + 1] - a;
      if (a < 0) return false;
      if (i + n > m.to) { m.hitEnd = true; return false; }
      for (int k = 0; k < n; k++) { char x = m.text.charAt(a + k), y = m.text.charAt(i + k); if (x != y && !(fold && Character.toLowerCase(x) == Character.toLowerCase(y))) return false; }
      return next.match(m, i + n);
    }
  }
  /** Lookahead, lookbehind and atomic groups: `body` ends in its own [[End]]. */
  static final class Look extends Node {
    final Node body; final char how; // a ahead, b behind, p atomic
    final boolean not; final int min, max;
    Look(Node body, char how, boolean not, int min, int max) { this.body = body; this.how = how; this.not = not; this.min = min; this.max = max; }
    boolean match(Matcher m, int i) {
      boolean whole = m.whole, r = false;
      int to = m.to, end = i;
      int[] saved = m.g.clone();
      m.whole = how == 'b';
      if (how == 'b') { m.to = i; for (int k = i - min; !r && k >= Math.max(0, i - (long) max); k--) r = body.match(m, k); m.to = to; }
      else { r = body.match(m, i); end = m.last; }
      m.whole = whole;
      if (r != not && next.match(m, how == 'p' ? end : i)) return true;
      System.arraycopy(saved, 0, m.g, 0, saved.length);
      return false;
    }
  }
  /** ^ $ \b \B \A \z \Z \G */
  static final class Edge extends Node {
    final char k;
    Edge(char k) { this.k = k; }
    private static boolean word(Matcher m, int i) { return i >= m.from && i < m.to && (Character.isLetterOrDigit(m.text.charAt(i)) || m.text.charAt(i) == '_'); }
    private static boolean lineEnd(char c) { return c == '\n' || c == '\r' || c == 0x85 || c == 0x2028 || c == 0x2029; }
    boolean match(Matcher m, int i) {
      boolean r;
      CharSequence s = m.text;
      switch (k) {
        case 'A': r = i == m.from; break;
        case 'z': r = i == m.to; if (r) m.hitEnd = true; break;
        case 'Z':
          r = i == m.to || i == m.to - 1 && lineEnd(s.charAt(i)) && !(s.charAt(i) == '\n' && i > m.from && s.charAt(i - 1) == '\r') || i == m.to - 2 && s.charAt(i) == '\r' && s.charAt(i + 1) == '\n';
          if (r) m.hitEnd = true;
          break;
        case '^': r = i == m.from || i < m.to && lineEnd(s.charAt(i - 1)) && !(s.charAt(i - 1) == '\r' && s.charAt(i) == '\n'); break;
        case '$': r = i == m.to || lineEnd(s.charAt(i)) && !(s.charAt(i) == '\n' && i > m.from && s.charAt(i - 1) == '\r'); break;
        case 'G': r = i == m.oldEnd; break;
        default: r = word(m, i - 1) != word(m, i) == (k == 'b');
      }
      return r && next.match(m, i);
    }
  }
}
