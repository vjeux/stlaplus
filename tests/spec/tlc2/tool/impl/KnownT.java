package tlc2.tool.impl;

import java.io.*;
import java.util.*;
import tla2sany.semantic.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * KnownT DIR [STEP]: reads the specifications in DIR as TLC does, or each STEP-th of them, and prints a line for each with what is known before the search begins: which numbers, strings and names have which values, which definitions have one, and what `Stirs`, `Operators` and the rest have found out about each definition and each name of a LET.
 *
 * TLC finds all that in three walks over the graph. Here SANY writes down what stands in each definition (`Contents`), and nobody has to walk. With `-Dstla.levels=false` nobody writes that down, and everybody walks as before. So run it twice, and both have to print the same:
 *
 *   java -cp ... tlc2.tool.impl.KnownT tests/spec/found > a; java -Dstla.levels=false -cp ... tlc2.tool.impl.KnownT tests/spec/found > b; cmp a b
 */
public class KnownT {
  private long h = 1; private int literals, definitions; private final int id; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); private KnownT(final int i) { id = i; }
  private void add(final long x) { h = h * 1000003 + x; }
  private void value(final SemanticNode n) { final Object v = n.later(id) ? "later" : n.getToolObject(id); add(v == null ? 1 : v instanceof OpDefNode ? 2 : v.toString().hashCode()); }
  private void definition(final SymbolNode d) { add((d.still ? 1 : 2) + (d.solid ? 4 : 8) + d.closed * 16L + d.java * 64L); }

  private void walk(final SemanticNode e) {
    if (e == null || !seen.add(e)) return;
    if (e instanceof NumeralNode || e instanceof StringNode) { literals++; value(e); return; }
    if (e instanceof OpApplNode) { final OpApplNode a = (OpApplNode) e; if (a.plain() != null) { add(a.valued(id) ? 3 : 5); return; } if (!(a.getOperator() instanceof OpDefNode)) value(a.getOperator()); }
    if (e instanceof LetInNode) for (final OpDefNode d : ((LetInNode) e).getLets()) { definition(d); walk(d.getBody()); }
    if (e instanceof OpArgNode && ((OpArgNode) e).getOp() instanceof OpDefNode) walk(((OpDefNode) ((OpArgNode) e).getOp()).getBody());
    final SemanticNode[] l = e.getChildren(); if (l != null) for (final SemanticNode x : l) walk(x);
  }

  public static void main(final String[] a) throws Exception {
    final PrintStream out = System.out; final File dir = new File(a[0]); final String[] l = dir.list(); Arrays.sort(l); final int step = a.length > 1 ? Integer.parseInt(a[1]) : 1; int k = 0, written = 0;
    for (final String f : l) {
      if (!f.endsWith(".cfg") || !new File(dir, f.replace(".cfg", ".tla")).exists() || k++ % step != 0) continue; final String m = f.substring(0, f.length() - 4); final Tool t;
      ToolIO.setMode(ToolIO.TOOL); ToolIO.reset(); System.setOut(new PrintStream(OutputStream.nullOutputStream()));
      try { t = new FastTool(a[0], m, m, new SimpleFilenameToStream(new String[] {a[0]})); } catch (Throwable e) { out.println(m + ": " + e.getClass().getSimpleName() + " " + (e.getMessage() == null ? 0 : e.getMessage().hashCode())); continue; } finally { System.setOut(out); }
      if (t.getSpecProcessor().getSpecObj() == null) continue; final KnownT q = new KnownT(t.getId()); q.add((t.calm ? 1 : 2) + (t.hands ? 4 : 8) + (t.loud ? 16 : 32) + (t.bare ? 64 : 128) + (t.keeps() ? 256 : 512));
      for (final ModuleNode n : Tool.modules(t.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes())) { for (final OpDefNode d : n.getOpDefs()) { q.definitions++; q.definition(d); q.value(d); q.walk(d.getBody()); final Contents c = d.contents(); if (c != null && c.plain() == null && !c.valued(t.getId())) out.println(m + ": " + d.getName() + " has values for another tool"); if (c != null) written++; } for (final AssumeNode s : n.getAssumptions()) q.walk(s.getAssume()); for (final ThmOrAssumpDefNode d : n.getThmOrAssDefs()) { q.definition(d); q.walk(d.getBody()); } }
      out.println(m + ": " + q.definitions + " definitions, " + q.literals + " numbers and strings, " + Long.toHexString(q.h));
    }
    if (written == 0 && !"false".equals(System.getProperty("stla.levels"))) out.println("nobody has written down what stands in a definition");
  }
}
