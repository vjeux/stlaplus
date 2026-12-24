package java.util.regex;

import java.util.*;
import java.util.regex.Pattern.*;

/** Reads the text of a regular expression and links the nodes that match it. */
final class Parser {
  private final String s;
  private int flags, at, loops;
  int groups;
  final Map<String, Integer> names = new HashMap<>();

  Parser(String s, int flags) { this.s = s; this.flags = flags; }
  private PatternSyntaxException bad(String m) { return new PatternSyntaxException(m, s, Math.min(at, s.length()) - (at >= s.length() && !s.isEmpty() ? 1 : 0)); }
  private boolean on(int f) { return (flags & f) != 0; }
  private boolean more() { return at < s.length(); }
  private char peek() { return at < s.length() ? s.charAt(at) : 0; }
  private boolean eat(String t) { if (!s.startsWith(t, at)) return false; at += t.length(); return true; }
  int loops() { return loops; }

  /** A piece of the program: what comes after it is linked to `last`. */
  private static final class Part {
    Node first, last; int min, max;
    Part(Node n, int min, int max) { first = last = n; this.min = min; this.max = max; }
    Part then(Part o) { last.next = o.first; last = o.last; min += o.min; max = max + o.max < 0 ? Integer.MAX_VALUE : max + o.max; return this; }
  }

  Node parse() {
    Part p;
    if (on(Pattern.LITERAL)) { p = new Part(new Empty(), 0, 0); for (int i = 0; i < s.length(); i += Character.charCount(s.codePointAt(i))) p.then(single(one(s.codePointAt(i)))); }
    else { p = choice(); if (more()) throw bad("Unmatched closing ')'"); }
    p.last.next = new End();
    return p.first;
  }
  /** Such a pattern can match halves of a pair of surrogates, or whole ones. Java then goes by whole characters when it searches. */
  boolean wide;
  private static boolean basic(int c) { return c < 0xd800 || c > 0xdfff && c < 0x10000; }
  private static boolean basic(Chars c) {
    if (c instanceof One) return basic(((One) c).c);
    if (c instanceof OneFold) return basic(((OneFold) c).a);
    if (c instanceof Range) return ((Range) c).b < 0xd800 || ((Range) c).a > 0xdfff && ((Range) c).b < 0x10000;
    if (c instanceof Fold) return basic(((Fold) c).s);
    if (c instanceof Union) { for (Chars k : ((Union) c).l) if (!basic(k)) return false; return true; }
    if (c instanceof Both) return basic(((Both) c).a) || basic(((Both) c).b);
    return c instanceof Kind && ".aLU".indexOf(((Kind) c).k) < 0;
  }
  private Part single(Chars c) {
    int n = c instanceof One ? Character.charCount(((One) c).c) : c instanceof OneFold ? Character.charCount(((OneFold) c).a) : 1;
    wide |= !basic(c);
    return new Part(c, n, n);
  }
  private Chars one(int c) { return on(Pattern.CASE_INSENSITIVE) && Character.toLowerCase(c) != Character.toUpperCase(c) ? new OneFold(c) : new One(c); }

  private Part choice() {
    Part p = sequence();
    if (peek() != '|' || !more()) return p;
    Choice c = new Choice();
    Empty end = new Empty();
    int min = Integer.MAX_VALUE, max = 0;
    while (true) {
      p.last.next = end;
      c.l.add(p.first);
      min = Math.min(min, p.min);
      max = Math.max(max, p.max);
      if (!more() || peek() != '|') break;
      at++;
      p = sequence();
    }
    Part r = new Part(c, min, max);
    r.last = end;
    return r;
  }

  private void blanks() {
    if (!on(Pattern.COMMENTS)) return;
    while (more()) {
      if (Character.isWhitespace(peek())) at++;
      else if (peek() == '#') { while (more() && peek() != '\n') at++; } else return;
    }
  }
  private Part sequence() {
    Part p = new Part(new Empty(), 0, 0);
    for (blanks(); more() && peek() != '|' && peek() != ')'; blanks()) {
      if (eat("\\Q")) {
        int e = s.indexOf("\\E", at);
        String t = e < 0 ? s.substring(at) : s.substring(at, e);
        at = e < 0 ? s.length() : e + 2;
        for (int i = 0; i < t.length(); ) { Part o = single(one(t.codePointAt(i))); i += Character.charCount(t.codePointAt(i)); p.then(i == t.length() ? repeated(o) : o); }
        continue;
      }
      Part a = atom();
      if (a != null) p.then(repeated(a));
    }
    return p;
  }

  private Part repeated(Part a) {
    while (true) {
      blanks();
      char c = peek();
      int min, max;
      if (!more()) return a;
      if (c == '*') { min = 0; max = Integer.MAX_VALUE; at++; }
      else if (c == '+') { min = 1; max = Integer.MAX_VALUE; at++; }
      else if (c == '?') { min = 0; max = 1; at++; }
      else if (c == '{') {
        at++;
        if (!Character.isDigit(peek())) throw bad("Illegal repetition");
        min = number();
        max = min;
        if (peek() == ',') { at++; max = peek() == '}' ? Integer.MAX_VALUE : number(); }
        if (peek() != '}') throw bad("Unclosed counted closure");
        at++;
        if (max < min) throw bad("Illegal repetition range");
      } else return a;
      char how = 'g';
      if (peek() == '?') { how = 'l'; at++; } else if (peek() == '+') { how = 'p'; at++; }
      int lo = (int) Math.min((long) a.min * min, Integer.MAX_VALUE), hi = (int) Math.min((long) a.max * max, Integer.MAX_VALUE);
      if (a.first == a.last && a.first instanceof Chars) { a = new Part(new Repeat((Chars) a.first, min, max, how), lo, hi); continue; }
      Loop l = new Loop(min, max, how == 'p' ? 'g' : how, loops++);
      l.body = a.first;
      a.last.next = new Again(l);
      a = new Part(l, lo, hi);
      if (how == 'p') { l.next = new End(); a = new Part(new Look(l, 'p', false, lo, hi), lo, hi); }
    }
  }
  private int number() { int n = 0; while (Character.isDigit(peek())) { n = n * 10 + peek() - '0'; at++; } return n; }

  private String name() { int e = s.indexOf('>', at); if (e < 0) throw bad("named capturing group is missing trailing '>'"); String n = s.substring(at, e); at = e + 1; return n; }
  private void close() { if (!more() || peek() != ')') throw bad("Unclosed group"); at++; }
  private Part look(char how, boolean not) { Part p = choice(); close(); p.last.next = new End(); int z = how == 'p' ? 1 : 0; return new Part(new Look(p.first, how, not, p.min, p.max), p.min * z, p.max * z); }

  private Part group() {
    int saved = flags;
    Part r;
    if (eat("?")) {
      if (eat(":")) { r = choice(); close(); }
      else if (eat("=")) r = look('a', false);
      else if (eat("!")) r = look('a', true);
      else if (eat("<=")) r = look('b', false);
      else if (eat("<!")) r = look('b', true);
      else if (eat(">")) r = look('p', false);
      else if (eat("<")) { String n = name(); names.put(n, groups + 1); return capture(saved); }
      else {
        boolean set = true;
        for (; more() && peek() != ')' && peek() != ':'; at++) {
          int f = "dixmsu".indexOf(peek());
          if (peek() == '-') { set = false; continue; }
          if (f < 0) throw bad("Unknown inline modifier");
          int bit = new int[] {Pattern.UNIX_LINES, Pattern.CASE_INSENSITIVE, Pattern.COMMENTS, Pattern.MULTILINE, Pattern.DOTALL, Pattern.UNICODE_CASE}[f];
          flags = set ? flags | bit : flags & ~bit;
        }
        if (eat(")")) return null; // the flags hold until the end of the group around it
        if (!eat(":")) throw bad("Unknown inline modifier");
        r = choice();
        close();
      }
      flags = saved;
      return r;
    }
    return capture(saved);
  }
  private Part capture(int saved) {
    int g = ++groups;
    Part r = new Part(new Open(g), 0, 0).then(choice());
    close();
    flags = saved;
    return r.then(new Part(new Close(g), 0, 0));
  }

  private Part atom() {
    char c = s.charAt(at++);
    switch (c) {
      case '(': return group();
      case '[': return single(set());
      case '.': return single(new Kind(on(Pattern.DOTALL) ? 'a' : '.'));
      case '^': return new Part(new Edge(on(Pattern.MULTILINE) ? '^' : 'A'), 0, 0);
      case '$': return new Part(new Edge(on(Pattern.MULTILINE) ? '$' : 'Z'), 0, 0);
      case '*': case '+': case '?': at--; throw bad("Dangling meta character '" + c + "'");
      case '{': at--; throw bad("Illegal repetition");
      case '\\': return escape();
      default: {
        int cp = c;
        if (Character.isHighSurrogate(c) && more() && Character.isLowSurrogate(peek())) cp = Character.toCodePoint(c, s.charAt(at++));
        return single(one(cp));
      }
    }
  }
  private Part escape() {
    if (!more()) throw new PatternSyntaxException("Unescaped trailing backslash", s, s.length());
    char c = peek();
    if (c >= '1' && c <= '9') {
      int g = c - '0';
      at++;
      while (Character.isDigit(peek()) && g * 10 + peek() - '0' <= groups) g = g * 10 + s.charAt(at++) - '0';
      return new Part(new Back(g, on(Pattern.CASE_INSENSITIVE)), 0, Integer.MAX_VALUE);
    }
    if ("bBAzZG".indexOf(c) >= 0) { at++; return new Part(new Edge(c), 0, 0); }
    if (c == 'k') { at++; if (!eat("<")) throw bad("\\k is not followed by '<' for named capturing group"); String n = name(); if (!names.containsKey(n)) throw bad("named capturing group <" + n + "> does not exist"); return new Part(new Back(names.get(n), on(Pattern.CASE_INSENSITIVE)), 0, Integer.MAX_VALUE); }
    if (c == 'R') {
      at++;
      Choice r = new Choice();
      Empty end = new Empty();
      Text crlf = new Text("\r\n");
      Kind v = new Kind('v');
      crlf.next = v.next = end;
      r.l.add(crlf);
      r.l.add(v);
      Part p = new Part(r, 1, 2);
      p.last = end;
      return p;
    }
    return single(charEscape());
  }
  private int hex(int n) { if (at + n > s.length()) throw bad("Illegal hexadecimal escape sequence"); int v = 0; for (int i = 0; i < n; i++) { int d = Character.digit(s.charAt(at++), 16); if (d < 0) throw bad("Illegal hexadecimal escape sequence"); v = v * 16 + d; } return v; }
  /** The character or set after a backslash, also inside of brackets. */
  private Chars charEscape() {
    char c = s.charAt(at++);
    switch (c) {
      case 'd': case 'w': case 's': case 'h': case 'v': return new Kind(c);
      case 'D': case 'W': case 'S': case 'H': case 'V': return new Not(new Kind(Character.toLowerCase(c)));
      case 'p': case 'P': { Chars k = property(); return c == 'p' ? k : new Not(k); }
      case 'n': return new One('\n');
      case 't': return new One('\t');
      case 'r': return new One('\r');
      case 'f': return new One('\f');
      case 'a': return new One(7);
      case 'e': return new One(27);
      case '0': { int v = 0, n = 0; while (n < 3 && peek() >= '0' && peek() <= '7' && v * 8 + peek() - '0' < 256) { v = v * 8 + s.charAt(at++) - '0'; n++; } if (n == 0) throw bad("Illegal octal escape sequence"); return one(v); }
      case 'x': if (eat("{")) { int e = s.indexOf('}', at); int v = Integer.parseInt(s.substring(at, e), 16); at = e + 1; return one(v); } return one(hex(2));
      case 'u': return one(hex(4));
      case 'c': return one(s.charAt(at++) ^ 64);
      default: if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') { at--; throw bad("Illegal/unsupported escape sequence"); } return one(c);
    }
  }
  private Chars property() {
    String n;
    if (eat("{")) { int e = s.indexOf('}', at); if (e < 0) throw bad("Unclosed character family"); n = s.substring(at, e); at = e + 1; } else n = String.valueOf(s.charAt(at++));
    if (n.startsWith("In")) return block(n.substring(2));
    if (n.startsWith("Is")) n = n.substring(2);
    switch (n) {
      case "Lower": return new Kind('l');
      case "Upper": return new Kind('u');
      case "ASCII": return new Kind('A');
      case "Alpha": { Union u = new Union(); u.l.add(new Kind('l')); u.l.add(new Kind('u')); return u; }
      case "Digit": case "Nd": return new Kind('d');
      case "Alnum": { Union u = new Union(); u.l.add(new Kind('l')); u.l.add(new Kind('u')); u.l.add(new Kind('d')); return u; }
      case "Punct": return new Kind('P');
      case "Space": return new Kind('s');
      case "Blank": return new Kind('h');
      case "Cntrl": return new Kind('c');
      case "XDigit": { Union u = new Union(); u.l.add(new Range('0', '9')); u.l.add(new Range('a', 'f')); u.l.add(new Range('A', 'F')); return u; }
      case "L": case "Alphabetic": return new Kind('L');
      case "Lu": case "Uppercase": return new Kind('U');
      case "Print": return new Range(32, 126);
      case "Graph": return new Range(33, 126);
      default: throw bad("Unknown character property name {" + n + "}");
    }
  }

  /** Lines with a name, the first and the last character. */
  private static String[] blocks;
  private Chars block(String n) {
    if (blocks == null) try (java.io.InputStream in = Resources.library("unicode-blocks.txt")) { blocks = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).split("\n"); } catch (java.io.IOException e) { throw new InternalError(e); }
    String k = n.toUpperCase(java.util.Locale.ROOT).replaceAll("[ _-]", "");
    for (String b : blocks) { String[] x = b.split(" "); if (x[0].equals(k)) return new Range(Integer.parseInt(x[1], 16), Integer.parseInt(x[2], 16)); }
    throw bad("Unknown character property name {In" + n + "}");
  }

  /** What is between brackets, after the first one. */
  private Chars set() {
    boolean not = eat("^");
    Union u = new Union();
    Chars r = null; // left side of &&
    for (boolean first = true; ; first = false) {
      if (!more()) throw bad("Unclosed character class");
      char c = s.charAt(at++);
      if (c == ']' && !first) break;
      if (c == '[') { u.l.add(set()); continue; }
      if (c == '&' && peek() == '&') { at++; r = r == null ? u : new Both(r, u); u = new Union(); continue; }
      if (c == '\\' && peek() == 'Q') { at++; while (more() && !s.startsWith("\\E", at)) u.l.add(one(s.charAt(at++))); eat("\\E"); continue; }
      int cp = c;
      if (c == '\\') { Chars k = charEscape(); if (k instanceof One) cp = ((One) k).c; else if (k instanceof OneFold) cp = ((OneFold) k).a; else { u.l.add(k); continue; } }
      else if (Character.isHighSurrogate(c) && Character.isLowSurrogate(peek())) cp = Character.toCodePoint(c, s.charAt(at++));
      if (peek() == '-' && at + 1 < s.length() && s.charAt(at + 1) != ']' && s.charAt(at + 1) != '[') {
        at++;
        int hi = s.charAt(at++);
        if (hi == '\\') { Chars k = charEscape(); hi = k instanceof One ? ((One) k).c : ((OneFold) k).a; }
        else if (Character.isHighSurrogate((char) hi) && Character.isLowSurrogate(peek())) hi = Character.toCodePoint((char) hi, s.charAt(at++));
        if (hi < cp) throw bad("Illegal character range");
        Range g = new Range(cp, hi);
        u.l.add(on(Pattern.CASE_INSENSITIVE) ? new Fold(g) : g);
      } else u.l.add(one(cp));
    }
    Chars all = r == null ? u : new Both(r, u);
    return not ? new Not(all) : all;
  }
}
