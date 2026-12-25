package java.util.regex;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

public final class Matcher implements MatchResult {
  private Pattern pattern;
  CharSequence text;
  int from, to, last, oldEnd = -1;
  boolean whole, hitEnd;
  /** Start and end of each group, -1 if it took no part. */
  int[] g;
  int[] opens, counts, starts;
  private int first = -1, appended;

  Matcher(Pattern parent, CharSequence s) { pattern = parent; text = s; room(); reset(); }
  private void room() { g = new int[2 * pattern.groups + 2]; opens = new int[pattern.groups + 1]; counts = new int[pattern.loops]; starts = new int[pattern.loops]; }
  int at(int i) { char c = text.charAt(i); return Character.isHighSurrogate(c) && i + 1 < to && Character.isLowSurrogate(text.charAt(i + 1)) ? Character.toCodePoint(c, text.charAt(i + 1)) : c; }

  public Pattern pattern() { return pattern; }
  public String toString() { return "java.util.regex.Matcher[pattern=" + pattern + " region=" + from + "," + to + " lastmatch=" + (first >= 0 && group() != null ? group() : "") + "]"; }
  public Matcher usePattern(Pattern newPattern) { if (newPattern == null) throw new IllegalArgumentException("Pattern cannot be null"); pattern = newPattern; room(); first = -1; return this; }
  public Matcher reset() { first = -1; last = 0; oldEnd = -1; appended = 0; from = 0; to = text.length(); Arrays.fill(g, -1); return this; }
  public Matcher reset(CharSequence input) { text = input; return reset(); }
  public Matcher region(int a, int b) { if (a < 0 || a > text.length()) throw new IndexOutOfBoundsException("start"); if (b < 0 || b > text.length()) throw new IndexOutOfBoundsException("end"); if (a > b) throw new IndexOutOfBoundsException("start > end"); reset(); from = a; to = b; return this; }

  private boolean run(int i, boolean all) {
    Arrays.fill(g, -1);
    whole = all;
    oldEnd = oldEnd < 0 ? i : oldEnd;
    boolean r = pattern.root.match(this, i);
    if (r) { first = i; g[0] = i; g[1] = last; } else first = -1;
    return r;
  }
  public boolean matches() { hitEnd = false; boolean r = run(from, true); oldEnd = last; return r; }
  public boolean lookingAt() { hitEnd = false; boolean r = run(from, false); oldEnd = last; return r; }
  public boolean find() {
    int i = last;
    if (first >= 0 && last == first) i++; // the last match was empty
    if (i < from) i = from;
    return search(i);
  }
  private boolean search(int i) {
    hitEnd = false;
    for (; i <= to; i++) {
      if (run(i, false)) { oldEnd = last; return true; }
      if (pattern.wide && i + 1 < to && Character.isHighSurrogate(text.charAt(i)) && Character.isLowSurrogate(text.charAt(i + 1))) i++;
    }
    first = -1;
    last = to + 1;
    return false;
  }
  public boolean find(int at) { if (at < 0 || at > text.length()) throw new IndexOutOfBoundsException("Illegal start index"); reset(); return search(at); }
  public boolean hitEnd() { return hitEnd; }

  private void check() { if (first < 0) throw new IllegalStateException("No match found"); }
  private void check(int i) { check(); if (i < 0 || i > groupCount()) throw new IndexOutOfBoundsException("No group " + i); }
  public int groupCount() { return pattern.groups; }
  public int start() { if (first < 0) throw new IllegalStateException("No match found"); return first; }
  public int end() { if (first < 0) throw new IllegalStateException("No match found"); return g[1]; }
  public int start(int i) { check(i); return g[2 * i]; }
  public int end(int i) { check(i); return g[2 * i + 1]; }
  public String group() { return group(0); }
  public String group(int i) { check(i); return g[2 * i] < 0 ? null : text.subSequence(g[2 * i], g[2 * i + 1]).toString(); }
  private int named(String n) { Integer i = pattern.names.get(n); if (i == null) throw new IllegalArgumentException("No group with name <" + n + ">"); return i; }
  public String group(String name) { Objects.requireNonNull(name, "Group name"); check(); return group(named(name)); }
  public int start(String name) { return start(named(name)); }
  public int end(String name) { return end(named(name)); }
  public MatchResult toMatchResult() { Matcher m = new Matcher(pattern, text.toString()); m.first = first; m.last = last; m.g = g.clone(); return m; }

  public static String quoteReplacement(String s) { return s.indexOf('\\') < 0 && s.indexOf('$') < 0 ? s : s.replace("\\", "\\\\").replace("$", "\\$"); }
  private void expand(String by, StringBuilder b) {
    for (int i = 0; i < by.length(); ) {
      char c = by.charAt(i++);
      if (c == '\\') { if (i == by.length()) throw new IllegalArgumentException("character to be escaped is missing"); b.append(by.charAt(i++)); }
      else if (c == '$') {
        if (i == by.length()) throw new IllegalArgumentException("Illegal group reference: group index is missing");
        int n;
        if (by.charAt(i) == '{') {
          int e = by.indexOf('}', i);
          if (e < 0) throw new IllegalArgumentException("named capturing group is missing trailing '}'");
          n = named(by.substring(i + 1, e));
          i = e + 1;
        } else {
          n = by.charAt(i++) - '0';
          if (n < 0 || n > 9) throw new IllegalArgumentException("Illegal group reference");
          if (n > groupCount()) throw new IndexOutOfBoundsException("No group " + n);
          while (i < by.length() && by.charAt(i) >= '0' && by.charAt(i) <= '9' && n * 10 + by.charAt(i) - '0' <= groupCount()) n = n * 10 + by.charAt(i++) - '0';
        }
        String s = group(n);
        if (s != null) b.append(s);
      } else b.append(c);
    }
  }
  public Matcher appendReplacement(StringBuilder sb, String replacement) { check(); StringBuilder t = new StringBuilder(); expand(replacement, t); sb.append(text, appended, first).append(t); appended = g[1]; return this; }
  public Matcher appendReplacement(StringBuffer sb, String replacement) { StringBuilder t = new StringBuilder(); appendReplacement(t, replacement); sb.append(t); return this; }
  public StringBuilder appendTail(StringBuilder sb) { return sb.append(text, appended, text.length()); }
  public StringBuffer appendTail(StringBuffer sb) { return sb.append(text, appended, text.length()); }
  public String replaceAll(String replacement) { reset(); if (!find()) return text.toString(); StringBuilder b = new StringBuilder(); do appendReplacement(b, replacement); while (find()); return appendTail(b).toString(); }
  public String replaceAll(Function<MatchResult, String> replacer) { reset(); if (!find()) return text.toString(); StringBuilder b = new StringBuilder(); do appendReplacement(b, replacer.apply(this)); while (find()); return appendTail(b).toString(); }
  public String replaceFirst(String replacement) { Objects.requireNonNull(replacement, "replacement"); reset(); if (!find()) return text.toString(); StringBuilder b = new StringBuilder(); appendReplacement(b, replacement); return appendTail(b).toString(); }
  public Stream<MatchResult> results() { reset(); List<MatchResult> l = new ArrayList<>(); while (find()) l.add(toMatchResult()); return l.stream(); }
}
