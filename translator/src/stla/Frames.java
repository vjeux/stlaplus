package stla;

import java.util.*;
import java.util.regex.*;
import stla.Model.*;

/**
 * Puts the frames into the code of a method. A frame is a part of the shadow stack, which the collector reads: the words `sf`, `sf + 1`, ... hold references that have to survive a
 * collection. Making a frame costs time, so a way through the method that keeps nothing has none, and one that keeps little has a small one:
 *
 * - A block gets its frame before the first statement that keeps something, with as many words as this statement and those after it need. What only one branch of an `if` or a
 *   `match` needs is not counted: the frame grows where this branch begins, and is as before where it ends. The words are cleared when the frame gets them.
 * - A loop does not make its frame anew in every round.
 * - Each way out of the method gives the frame back, and each way out of a block what the block added. After an exception, the one who handles it does.
 */
final class Frames {
  /** A statement: a line, or lines that open blocks with their blocks, and the line that ends the last one. */
  private static final class Stm {
    final List<String> heads = new ArrayList<>();
    final List<List<Stm>> blocks = new ArrayList<>();
    String end;
    /** Words that its own lines need, and with its blocks. */
    int own, all;
    boolean loop() { String t = heads.get(0).strip(); return !blocks.isEmpty() && (t.startsWith("while ") || t.startsWith("loop ")); }
    /** A loop that runs once, so that something can leave the code in it. */
    boolean once() { return heads.get(0).strip().charAt(0) == Body.ONCE; }
    boolean attempt() { return !blocks.isEmpty() && heads.get(0).strip().equals("try {"); }
    /** What a block has to have when this statement begins. */
    int need() { return loop() ? all : own; }
  }

  final String text;
  /** Whether the method has any frame. */
  boolean some;
  private final Body body;
  private final List<String> lines;
  private int at, bases;
  private final StringBuilder out = new StringBuilder();
  private static final Pattern PLACE = Pattern.compile("\\bsf\\b(?: \\+ (\\d+)|, (\\d+), vm\\))?");

  /** `opener`: the function that makes a frame for the whole method, or null. `head`: lines that come right after it. */
  Frames(Body body, String code, String opener, String head) {
    this.body = body;
    lines = code.lines().toList();
    List<Stm> l = block();
    if (at < lines.size()) throw new IllegalStateException("blocks do not fit in " + body.m);
    for (Stm s : l) count(s);
    later(l);
    if (opener == null) { write(l, 0, false, 0, 1, "th.enter"); text = out.toString(); return; }
    int first = need(l, 0);
    for (Matcher x = PLACE.matcher(head); x.find(); ) first = Math.max(first, words(x));
    first = Math.max(first, 1);
    some = true;
    if (opener.equals("th.begin")) first = Math.max(first, most(l, 0));
    out.append("    let sf = ").append(open(opener, first, Math.max(first, most(l, 0)))).append('\n').append(head);
    write(l, first, true, first, 1, null);
    text = out.toString();
  }

  // ---------------------------------------------------------------- reading

  private static boolean remark(String l) { return l.strip().startsWith("//"); }
  private List<Stm> block() {
    List<Stm> r = new ArrayList<>();
    while (at < lines.size()) {
      String l = lines.get(at);
      if (l.strip().startsWith("}")) return r;
      at++;
      Stm s = new Stm();
      s.heads.add(l);
      r.add(s);
      if (remark(l) || !l.endsWith("{")) continue;
      while (true) {
        s.blocks.add(block());
        String e = lines.get(at++);
        if (e.endsWith("{")) s.heads.add(e); else { s.end = e; break; }
      }
    }
    return r;
  }
  private static int words(Matcher x) { String s = x.group(1) != null ? x.group(1) : x.group(2); return s == null ? 1 : Integer.parseInt(s) + 1; }
  private void count(Stm s) {
    for (String l : s.heads) if (!remark(l)) for (Matcher x = PLACE.matcher(l); x.find(); ) s.own = Math.max(s.own, words(x));
    s.all = s.own;
    for (List<Stm> b : s.blocks) for (Stm k : b) { count(k); s.all = Math.max(s.all, k.all); }
  }

  private static final Pattern LATER = Pattern.compile("let (\\w+): .*" + Body.LATER + "(\\d+)$");
  /** A local that gets a value to keep only later has its place from there to the last use. */
  private static void later(List<Stm> l) {
    for (int i = 0; i < l.size(); i++) {
      Matcher x = LATER.matcher(l.get(i).heads.get(0));
      if (x.find()) later(l, i + 1, Pattern.compile("\\b" + x.group(1) + "\\b"), Integer.parseInt(x.group(2)));
      for (List<Stm> b : l.get(i).blocks) later(b);
    }
  }
  private static void later(List<Stm> l, int from, Pattern name, int place) {
    Pattern word = Pattern.compile(place == 0 ? "\\bsf\\b(?! \\+|, [1-9])" : "\\bsf(?: \\+|,) " + place + "\\b");
    for (int i = from; i < l.size(); i++) {
      Stm s = l.get(i);
      if (!says(s, word)) continue;
      boolean used = false;
      // Of the arms of a `match` only one runs.
      if (!s.heads.get(0).endsWith("=> {")) for (int k = i + 1; k < l.size() && !used; k++) used = says(l.get(k), name);
      // Catch clauses run after what is in the `try`.
      if (s.attempt() && s.blocks.get(0).stream().anyMatch(k -> says(k, word))) for (Stm k : s.blocks.get(1)) used |= says(k, name);
      if (used) { s.own = Math.max(s.own, place + 1); s.all = Math.max(s.all, s.own); } else for (List<Stm> b : s.blocks) later(b, 0, name, place);
    }
  }
  private static boolean says(Stm s, Pattern p) {
    for (String l : s.heads) if (!remark(l) && p.matcher(l).find()) return true;
    for (List<Stm> b : s.blocks) for (Stm k : b) if (says(k, p)) return true;
    return false;
  }
  private static int need(List<Stm> l, int from) { int n = 0; for (Stm s : l.subList(from, l.size())) n = Math.max(n, s.need()); return n; }
  private static int most(List<Stm> l, int from) { int n = 0; for (Stm s : l.subList(from, l.size())) n = Math.max(n, s.all); return n; }

  // ---------------------------------------------------------------- writing

  private static String indent(String l) { return l.substring(0, l.length() - l.stripLeading().length()); }

  /** Makes a frame. `th.begin` gives it all words at once. */
  private static String open(String opener, int n, int most) { return opener.equals("th.begin") ? opener + "(" + n + ", vm)" : opener + "(" + n + ", " + most + ", vm)?"; }

  /** `has`: words of the frame here. `in`: whether there is one. `loop`: words that it has around the loop that the code is in. `opener`: how to make a frame. This
   *  is where a thread stops if another one wants to collect. But the code can hold references by then that nothing keeps, so it must not stop there: `th.open`. In a catch clause
   *  that is the exception, and looking for the end of the stack has to wait too, until the clause runs: `th.begin`. */
  private void write(List<Stm> l, int has, boolean in, int loop, int depth, String opener) {
    Set<String> empty = new HashSet<>(names);
    int had = has;
    boolean was = in;
    for (int i = 0; i < l.size(); i++) {
      Stm s = l.get(i);
      if (s.need() > has) {
        int n = !in && opener.equals("th.begin") ? most(l, i) : need(l, i);
        if (in) line(depth, "th.more(sf, " + has + ", " + n + ", vm)");
        else { line(depth, "let sf = " + open(opener, n, most(l, i))); in = some = true; }
        has = n;
      }
      write(s, has, in, loop, depth, opener);
      if (opener != null && opener.equals("th.enter") && holds(s)) opener = "th.open";
    }
    names.clear(); names.addAll(empty);
    if (has > had && goesOn(l)) line(depth, was ? "th.sp = sf + " + had : "th.sp = sf");
  }
  private static final Pattern MARK = Pattern.compile(Body.LATER + "\\d+");
  /** Locals without a value, or with that of an argument. */
  private final Set<String> names = new HashSet<>();
  private static final Pattern LET = Pattern.compile("let (\\w+): (\\w+) = (.*?)(?:" + Body.LATER + "\\d+)?"),
    /** A local gets a value, wherever that stands in the line: `a = f()`, or `if ({ a = f(); a }).r == 0 {` for `if ((a = f()) == null)`. A text in quotes can look like that, too: then the frame is only made in the other way. */ SET = Pattern.compile("(?<![\\w.])(\\w+) = ");
  private static final Set<String> NUMBERS = Set.of("i32", "i64", "bool", "u16", "i8", "i16", "f32", "f64", "u32");
  /** Whether a local can have a reference after a statement that it did not have before. */
  private boolean holds(Stm s) {
    for (List<Stm> b : s.blocks) for (Stm k : b) if (holds(k)) return true;
    for (String l : s.heads) if (holds(l)) return true;
    return false;
  }
  private boolean holds(String l) {
    if (remark(l)) return false;
    String t = l.strip();
    Matcher x = LET.matcher(t);
    if (x.matches() && !NUMBERS.contains(x.group(2))) {
      if (!x.group(3).equals(x.group(2) + ".null") && !x.group(3).equals(x.group(1))) return true;
      names.add(x.group(1));
      return false;
    }
    for (x = SET.matcher(t); x.find(); ) if (names.contains(x.group(1))) return true;
    return false;
  }
  private void line(int depth, String s) { out.append("    ".repeat(depth)).append(s).append('\n'); }
  /** Whether what comes after a block can run: false only where that is plain to see. */
  private static boolean goesOn(List<Stm> l) {
    for (int i = l.size() - 1; i >= 0; i--) {
      String t = l.get(i).heads.get(0).strip();
      if (remark(t)) continue;
      return !(t.startsWith("return ") || t.charAt(0) == Body.POP || t.startsWith("fail ") || t.equals("break") || t.equals("continue"));
    }
    return true;
  }
  private void write(Stm s, int has, boolean in, int loop, int depth, String opener) {
    String base = null;
    if (s.attempt() && !in && unwinds(s)) { base = "base" + ++bases; line(depth, "let " + base + ": u32 = th.sp"); }
    for (int i = 0; i < s.heads.size(); i++) {
      plain(s.heads.get(i), has, in, loop, depth, base, opener);
      // `if ((a = f()) != null) { ... }`: the block can make a frame, too, and so can the ones behind it, and nothing keeps `a` by then.
      if ("th.enter".equals(opener) && holds(s.heads.get(i))) opener = "th.open";
      if (i >= s.blocks.size()) continue;
      List<Stm> b = s.blocks.get(i);
      if (base != null && i > 0) { bases_.push(base); write(b, has, in, loop, depth + 1, "th.begin"); bases_.pop(); } else write(b, has, in, s.loop() || s.once() ? has : loop, depth + 1, opener);
    }
    if (s.end != null) plain(s.end, has, in, loop, depth, base, opener);
  }
  private final Deque<String> bases_ = new ArrayDeque<>();
  private static boolean unwinds(Stm s) { for (Stm k : s.blocks.get(1)) if (k.heads.get(0).strip().charAt(0) == Body.UNWIND) return true; return false; }

  /** One line. */
  private void plain(String l, int has, boolean in, int loop, int depth, String base, String opener) {
    if (remark(l)) { out.append(l).append('\n'); return; }
    String t = l.strip();
    if (t.charAt(0) == Body.UNWIND) {
      int k = Integer.parseInt(t.substring(1));
      if (!in) { line(depth, "th.sp = " + bases_.peek()); return; }
      if ("th.begin".equals(opener)) { line(depth, "th.again(sf, " + k + ", " + has + ", vm)"); return; }
      line(depth, "th.sp = sf + " + has);
      if (k < has) line(depth, "vm.drop(" + (k == 0 ? "sf" : "sf + " + k) + ", sf + " + has + ")");
      return;
    }
    // What a block added is given back before the code leaves the loop around it.
    if ((t.equals("break") || t.equals("continue")) && has > loop) line(depth, loop == 0 ? "th.sp = sf" : "th.sp = sf + " + loop);
    // A frame of `th.begin` does not look at the end of the stacks, so it does not stop an endless recursion.
    if (!in || "th.begin".equals(opener)) body.b.called(l, body.bare);
    out.append(MARK.matcher(l).replaceAll("").replace(String.valueOf(Body.ONCE), "").replace(String.valueOf(Body.LEAVE), in ? "leave(" : "").replace(String.valueOf(Body.LEFT), in ? ", sf, mut th)" : "").replace(String.valueOf(Body.POP), in ? "th.sp = sf; " : "")).append('\n');
  }
}
