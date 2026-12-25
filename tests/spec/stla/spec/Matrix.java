package stla.spec;

import java.nio.file.*;
import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.*;
import tlc2.value.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/** Matrix SPEC: each action of a specification, on each initial state: the code beside TLC's evaluator. Says where the code answers although TLC
 *  fails, prints, makes new names, or has another value, or the same value in another class. */
public final class Matrix {
  /** Each action gets the whole budget of instructions, as if it were alone. */
  static void budget(Engine n) throws Exception { try { var r = Engine.class.getDeclaredField("ROOM"); r.setAccessible(true); long k = r.getLong(null); var l = Engine.class.getDeclaredField("left"); l.setAccessible(true); l.setLong(n, k); var t = Engine.class.getDeclaredField("tries"); t.setAccessible(true); t.setLong(n, 4 * k); } catch (NoSuchFieldException e) { } }
  static int names() throws Exception { var f = util.UniqueString.class.getDeclaredField("internTbl"); f.setAccessible(true); Object t = f.get(null); var g = t.getClass().getDeclaredField("tokenCnt"); g.setAccessible(true); return g.getInt(t); }
  /** The classes of a value and its parts. */
  static String form(Value v) {
    if (v instanceof TupleValue) { StringBuilder s = new StringBuilder("T("); for (Value x : ((TupleValue) v).elems) s.append(form(x)); return s + ")"; }
    if (v instanceof RecordValue) { StringBuilder s = new StringBuilder("R("); for (Value x : ((RecordValue) v).values) s.append(form(x)); return s + ")"; }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; StringBuilder s = new StringBuilder(f.intv != null ? "FI(" : "F("); if (f.domain != null) for (Value x : f.domain) s.append(form(x)).append(':'); for (Value x : f.values) s.append(form(x)); return s + ")"; }
    if (v instanceof SetEnumValue) { StringBuilder s = new StringBuilder("S("); for (Value x : ((SetEnumValue) v).elems.toArray()) s.append(form(x)); return s + ")"; }
    return v.getClass().getSimpleName().substring(0, 4) + ".";
  }
  /** An interval in it that would take minutes to list. */
  static boolean huge(Value v) {
    if (v instanceof IntervalValue) return (long) ((IntervalValue) v).high - ((IntervalValue) v).low > 1000000 && (long) ((IntervalValue) v).high - ((IntervalValue) v).low < 2147483647L;
    Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : null;
    if (l != null) for (Value x : l) if (huge(x)) return true;
    return false;
  }
  static String shorten(String s, int n) { s = s.replace('\n', ' '); return s.length() > n ? s.substring(0, n) + "..." : s; }
  public static void main(String[] a) throws Exception {
    if (System.getProperty("mach") != null) System.load(System.getProperty("mach")); java.io.PrintStream o = System.out; int most = a.length > 1 ? Integer.parseInt(a[1]) : 40;
    for (String file : a[0].split(",")) {
      tlc2.util.FP64.Init(1);
      java.io.ByteArrayOutputStream said = new java.io.ByteArrayOutputStream(); ToolIO.out = new java.io.PrintStream(said); ToolIO.err = ToolIO.out;
      Map<String, String> text = new HashMap<>(); for (String l : Files.readAllLines(Path.of(file + ".tla"))) { int i = l.indexOf(" == "); if (l.matches("A\\d+ == .*")) text.put(l.substring(0, i), l.substring(i + 4)); }
      FastTool tool; try { tool = new FastTool(file, file, new SimpleFilenameToStream()); } catch (Throwable e) { o.println(file + " NOT READ " + e + " " + shorten(said.toString(), 600)); continue; }
      StateVec v = tool.getInitStates(); Engine n = new Engine(tool); for (int i = 0; i < v.size(); i++) { v.elementAt(i).fingerPrint(); n.learn(v.elementAt(i)); }
      var lay = Engine.class.getDeclaredMethod("layout"); lay.setAccessible(true); lay.invoke(n);
      Action[] x = tool.getActions(); boolean mach = System.getProperty("mach") != null; Code[] made = new Code[x.length]; long prints = 0, noPrint = 0, rows = 0, noRow = 0, ran = 0, same = 0, asked = 0, failed = 0; int shown = 0; Map<String, Integer> kinds = new TreeMap<>(), why = new TreeMap<>(); V[] old = n.old;
      for (int i = 0; i < x.length; i++) {
        int j = i; String t = text.getOrDefault(x[i].getName().toString(), x[i].getName().toString()); n.comp.steps = 4000000; budget(n); int before = names();
        Code c; String bad = null; try { c = n.code(old, () -> n.comp.next(x[j].pred, null, n.comp.scope(x[j].con), new V[old.length])); } catch (Throwable e) { StackTraceElement[] z = e.getStackTrace(); kinds.merge("COMPILER THROWS", 1, Integer::sum); if (shown++ < most) o.println(file.substring(file.lastIndexOf('/') + 1) + " COMPILER THROWS " + shorten(e.toString(), 120) + " at " + (z.length > 0 ? z[0] : "") + " | " + shorten(t, 200)); continue; } made[i] = c; int after = names();
        if (after != before) { bad = "NAMES made by the compiler: " + (after - before); kinds.merge("names by the compiler", 1, Integer::sum); if (shown++ < most) o.println(file + " " + bad + " | " + t); }
        for (int k = 0; k < v.size(); k++) {
          TLCState s = v.elementAt(k); long[] in = n.read(s); if (in == null) { kinds.merge("a state of another form", 1, Integer::sum); continue; }
          List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); boolean ok = Code.run(c.all, Arrays.copyOf(in, c.regs), out, regs, null);
          if (!ok) { asked++; why.merge(c.reasons.get(Code.asked), 1, Integer::sum); continue; }
          said.reset(); before = names(); StateVec w = null; String kind = null; bad = null;
          try { w = tool.getNextStates(x[i], s); for (int q = 0; q < w.size(); q++) { boolean h = false; for (int y = 0; y < old.length; y++) h |= huge(Engine.value(w.elementAt(q), y)); if (!h) w.elementAt(q).fingerPrint(); else for (int y = 0; y < old.length; y++) Engine.value(w.elementAt(q), y).deepNormalize(); } } catch (Throwable e) { failed++; kind = "TLC FAILS"; bad = shorten(String.valueOf(e.getMessage() == null ? e.toString() : e.getMessage()), 170); }
          after = names();
          if (kind == null && said.size() > 0) { kind = "TLC PRINTS"; bad = shorten(said.toString(), 170); }
          if (kind == null && after != before) { kind = "TLC MAKES NAMES"; bad = "" + (after - before); }
          if (kind == null && w.size() != out.size()) { kind = "NUMBER"; bad = w.size() + " next states in TLC, " + out.size() + " here"; }
          if (kind == null) for (int q = 0; q < out.size() && kind == null; q++) { TLCState z = w.elementAt(q); for (int y = 0; y < old.length; y++) { Value p = Engine.value(z, y), r = V2.build(out.get(q)[y], regs.get(q), n.kept); if (!p.toString().equals(r.toString()) || !huge(p) && !Engine.print(p).equals(Engine.print(r))) { kind = "VALUE"; bad = p + " in TLC, " + r + " here"; break; } if (!form(p).equals(form(r))) { kind = "CLASS"; bad = form(p) + " in TLC, " + form(r) + " here, for " + p; break; } } }
          if (kind == null && Boolean.getBoolean("rows")) for (int q = 0; q < out.size() && kind == null; q++) {
            TLCState z = w.elementAt(q); V[] d = out.get(q); boolean h = false; for (int y = 0; y < old.length; y++) h |= huge(Engine.value(z, y)); if (h) continue;
            List<Integer> l = new ArrayList<>(); for (V e : d) V2.registers(e, l); long[] u = new long[l.size() + 1]; for (int y = 0; y < l.size(); y++) u[y + 1] = regs.get(q)[l.get(y)];
            Print pr = null; try { pr = new Print(d); } catch (Code.Ask e) { noPrint++; }
            if (pr != null) { prints++; String e, g; try { e = "" + pr.of(u, 1, n.kept); } catch (RuntimeException y) { e = "an error"; } try { g = "" + z.fingerPrint(); } catch (RuntimeException y) { g = "an error"; } if (!e.equals(g)) { kind = "PRINT"; bad = g + " in TLC, " + e + " here, for " + Engine.value(z, 1); break; } }
            try { Shape[] sh = new Shape[old.length]; boolean held = false; int words = 0; for (int y = 0; y < sh.length; y++) { sh[y] = Shape.of(Engine.value(z, y)); held |= sh[y].holds(); words += sh[y].words(); } if (held) { noRow++; continue; }
              Fit f = Fit.of(d, sh, n.kept); if (f == null) { noRow++; continue; } long[] r = new long[words + 1], t2 = new long[words + 1]; int[] at = {1}; boolean ok1 = true; for (int y = 0; y < sh.length && ok1; y++) ok1 = sh[y].write(Engine.value(z, y), r, at, n.kept); boolean ok2 = f.of(u, 1, t2, 1); rows++;
              if (f.words != words) { kind = "ROW LENGTH"; bad = f.words + " and " + words; } else if (ok1 != ok2 || ok1 && !Arrays.equals(r, t2)) { kind = "ROW"; bad = (ok1 ? Arrays.toString(r) : "none") + " by TLC's value " + Engine.value(z, 1) + ", " + (ok2 ? Arrays.toString(t2) : "none") + " by the words"; }
              else if (ok1) { StringBuilder back = new StringBuilder(), as = new StringBuilder(); int[] b = {1}, nx = {1}; for (int y = 0; y < sh.length; y++) { back.append(n.pool.read(sh[y].value(nx), r, b, n.kept)).append('|'); as.append(Engine.value(z, y)).append('|'); } if (!back.toString().equals(as.toString())) { kind = "BACK"; bad = as + " became " + back; } }
            } catch (Code.Ask e) { noRow++; }
          }
          if (kind == null) { same++; continue; }
          kinds.merge(kind, 1, Integer::sum); if (shown++ < most) o.println(file.substring(file.lastIndexOf('/') + 1) + " state " + k + " " + kind + ": " + bad + " | " + shorten(t, 200));
        }
      }
      if (mach) {
        for (int i = 0; i < x.length; i++) if (made[i] == null || text.getOrDefault(x[i].getName().toString(), "").contains("..2147483647")) made[i] = n.code(old, () -> { throw new Code.Ask("threw"); });
        for (int from = 0; from < x.length; from += 40) { int to = Math.min(x.length, from + 40); n.codes = Arrays.copyOfRange(made, from, to); boolean good; try { good = n.machine(); } catch (OutOfMemoryError e) { o.println(file + " no memory for the machine code of actions " + from + " to " + to); good = false; } if (!good) { kinds.merge("NO MACHINE CODE", 1, Integer::sum); continue; }
        for (int i = from; i < to; i++) for (int k = 0; k < v.size(); k++) {
          TLCState s = v.elementAt(k); long[] in = n.read(s); if (in == null) continue;
          List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); boolean ok = Code.run(made[i].all, Arrays.copyOf(in, made[i].regs), out, regs, null);
          System.arraycopy(in, 1, n.regs, 1, n.words); boolean go; try { go = n.go(i - from); } catch (OutOfMemoryError e) { int w = n.out.length; n.out = new long[4096]; kinds.merge("MACHINE MEMORY", 1, Integer::sum); if (shown++ < most) o.println(file.substring(file.lastIndexOf('/') + 1) + " state " + k + " MACHINE runs out of memory, room was " + w + " words, most " + n.machs[i - from].most + ", interpreter " + ok + " with " + out.size() + " next states | " + shorten(text.getOrDefault(x[i].getName().toString(), ""), 200)); continue; } ran++; String bad = null;
          if (ok != go) bad = "interpreter " + ok + ", machine " + go; else if (ok) { int q = 0, at = 2; for (; at < n.out[0] && q < out.size() && bad == null; at = n.after(i - from, at), q++) { TLCState z = n.state(i - from, s, at); for (int y = 0; y < old.length; y++) { String e = V2.build(out.get(q)[y], regs.get(q), n.kept).toString(), g = Engine.value(z, y).toString(); if (!e.equals(g)) { bad = e + " by the interpreter, " + g + " by the machine"; break; } } } if (bad == null && (q != out.size() || at < n.out[0])) bad = "another number of next states"; }
          if (bad != null) { kinds.merge("MACHINE", 1, Integer::sum); if (shown++ < most) o.println(file.substring(file.lastIndexOf('/') + 1) + " state " + k + " MACHINE: " + shorten(bad, 170) + " | " + shorten(text.getOrDefault(x[i].getName().toString(), ""), 200)); }
        }
        n.free(); Arrays.fill(made, from, to, null); }
      }
      o.println(file.substring(file.lastIndexOf('/') + 1) + ": " + (mach ? ran + " runs of machine code, " : "") + (rows + prints > 0 ? "FINGERPRINTS " + prints + " ROWS " + rows + " none " + noRow + " , " : "") + x.length + " actions, " + v.size() + " states: " + same + " the same, " + asked + " asked, DIFFERENT " + kinds + " | asked: " + shorten(top(why), 500));
    }
  }
  private static String top(Map<String, Integer> m) { StringBuilder s = new StringBuilder(); m.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(9).forEach(e -> s.append(e.getValue()).append(' ').append(e.getKey()).append("; ")); return s.toString(); }
}
