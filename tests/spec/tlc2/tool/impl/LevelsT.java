package tlc2.tool.impl;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * LevelsT DIR [MODULE CONFIG]...: reads the specifications in DIR as TLC does (all of them, or those that are named), and asks for each definition in all of their modules, with arguments or without, for each LAMBDA and each definition of a LET, and for each expression in them which level it has at most: `Levels` with one object for all, `Levels` with a new object each time, and TLC's own way. All three have to be the same.
 * TLC's own way takes too long for some: it stops after 3 million expressions, and then only the first two are compared.
 * `-Deach=N`: only each N-th expression is asked for, and all definitions. `Circles.java` writes specifications for this.
 */
public class LevelsT implements ToolGlobals {
  static long asked, late, differ, counts[] = new long[4], met; static final long MOST = Long.getLong("most", 3_000_000), EACH = Long.getLong("each", 1);
  static final class Late extends RuntimeException { Late() { super(null, null, false, false); } }
  /** TLC's own way, with a count. */
  static final class Slow implements SymbolNodeValueLookupProvider {
    long left; final Tool t; Slow(Tool t) { this.t = t; }
    @Override public int getLevelBoundAppl(OpApplNode e, Context c, int id) { if (--left < 0) throw new Late(); return SymbolNodeValueLookupProvider.super.getLevelBoundAppl(e, c, id); }
  }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]).toAbsolutePath(); List<String[]> l = new ArrayList<>(); for (int i = 1; i + 1 < a.length; i += 2) l.add(new String[] {a[i], a[i + 1]});
    if (l.isEmpty()) try (var f = Files.list(d)) { for (Path p : (Iterable<Path>) f.sorted()::iterator) { String n = p.getFileName().toString(); if (n.endsWith(".cfg") && Files.exists(d.resolve(n.substring(0, n.length() - 4) + ".tla"))) l.add(new String[] {n.substring(0, n.length() - 4), n.substring(0, n.length() - 4)}); } }
    PrintStream out = System.out; int read = 0, bad = 0;
    for (String[] m : l) {
      Tool t; ToolIO.setMode(ToolIO.TOOL); ToolIO.reset(); System.setOut(new PrintStream(OutputStream.nullOutputStream()));
      try { t = new FastTool(d.toString(), m[0], m[1], new SimpleFilenameToStream(new String[] {d.toString()})); } catch (Throwable x) { bad++; System.setOut(out); if (Boolean.getBoolean("why")) out.println(m[0] + ": " + x); continue; } finally { System.setOut(out); }
      read++; long had = differ; new LevelsT(t).all(m[0]); if (differ > had) out.println(m[0] + ": " + (differ - had) + " differ");
    }
    System.out.println(read + " read, " + bad + " not; " + asked + " questions, " + Arrays.toString(counts) + " by level, " + late + " too long for TLC's own way, " + differ + " different");
  }
  final Tool t; final Slow slow; final Levels one; final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); LevelsT(Tool t) { this.t = t; slow = new Slow(t); one = new Levels(t, t.getId()); }
  void all(String m) {
    if (t.getSpecProcessor().getSpecObj() == null) return;
    for (ModuleNode n : Tool.modules(t.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes())) { for (OpDefNode d : n.getOpDefs()) if (d.getBody() != null) { if (EACH > 1) ask(m, d.getBody()); if (!seen.contains(d.getBody())) ask(m, d); go(m, d.getBody()); } for (ThmOrAssumpDefNode d : n.getThmOrAssDefs()) if (d.getBody() != null) go(m, d.getBody()); }
  }
  void go(String m, SemanticNode e) {
    if (e == null || !seen.add(e)) return; if ((e instanceof ExprOrOpArgNode || e instanceof LevelNode) && met++ % EACH == 0) ask(m, e);
    if (e instanceof LetInNode) for (OpDefNode d : ((LetInNode) e).getLets()) { ask(m, d); go(m, d.getBody()); } if (e instanceof OpArgNode && ((OpArgNode) e).getOp() instanceof OpDefNode) go(m, ((OpDefNode) ((OpArgNode) e).getOp()).getBody());
    SemanticNode[] l = e.getChildren(); if (l != null) for (SemanticNode x : l) go(m, x);
  }
  /** A definition that SANY has given no body: nobody can ask for its level, TLC neither. */ static final int NONE = 9;
  static int level(Levels l, SemanticNode e) { try { return l.of(e, Context.Empty); } catch (NullPointerException x) { return NONE; } }
  static int level(Levels l, OpDefNode d) { try { return l.of(d); } catch (NullPointerException x) { return NONE; } }
  void ask(String m, SemanticNode e) { ask(m, e, level(one, e), EACH > 1 ? -1 : level(new Levels(t, t.getId()), e)); }
  /** The same question for a whole definition: then it's enough to look at what SANY has written down about it. */
  void ask(String m, OpDefNode d) { ask(m, d.getBody(), level(one, d), EACH > 1 ? -1 : level(new Levels(t, t.getId()), d)); }
  void ask(String m, SemanticNode e, int a, int b) {
    asked++; if (b < 0) b = a; int c = -1; slow.left = MOST;
    try { c = slow.getLevelBoundAsWritten(e, Context.Empty, t.getId()); counts[Math.min(3, c)]++; } catch (Late x) { late++; } catch (NullPointerException x) { c = NONE; }
    if (a != b || c >= 0 && a != c) { differ++; if (differ < 20) System.out.println(m + ": " + a + ", " + b + " alone, " + (c < 0 ? "TLC too long" : "TLC " + c) + ": " + e.getLocation()); }
  }
}
