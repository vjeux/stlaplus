package tlc2.tool.impl;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import tla2sany.parser.Plain;
import tla2sany.semantic.*;
import tlc2.tool.TLCState;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * LaterT DIR [NAME]...: reads the specifications in DIR as TLC does, all of them or those with these names, and looks at each definition whose value only comes when somebody asks for it (`Later`). Eight threads ask at once, and all have to get the same object. It has to be the value that TLC's evaluator makes of the same expression when it goes through its parts one by one, and sorted. And it has to be what everybody takes it for before it's there (`Later.glance`):
 * the compiler can take it as it is (`Itself.plain`), nothing in it can change any more (`Itself.settled`), and it's no operator. The debugger shows a list of all constants (`SpecProcessor.getConstantDefns`), and there only values may stand.
 * For a definition that doesn't wait, but is a piece of plain data, this says how often TLC can sort its value and how often it can't: if it always could, the piece wouldn't need to be `HARD`. With the specifications of `compare/Data.java`.
 * In the table of all names (`Defns`), a name keeps its place from one specification to the next, in TLC, too. So here another one can have it, and that doesn't count.
 */
public class LaterT {
  public static void main(final String[] a) throws Exception {
    final Path d = Path.of(a[0]).toAbsolutePath(); final List<String> l = new ArrayList<>(); final PrintStream out = System.out; int read = 0, not = 0, table = 0, later = 0, hard = 0, fails = 0, wrong = 0; final ExecutorService x = Executors.newFixedThreadPool(8, r -> { final Thread t = new Thread(r); t.setDaemon(true); return t; });
    for (int i = 1; i < a.length; i++) l.add(a[i]); if (l.isEmpty()) try (var f = Files.list(d)) { for (final Path p : (Iterable<Path>) f.sorted()::iterator) { final String n = p.getFileName().toString(); if (n.endsWith(".cfg") && Files.exists(d.resolve(n.substring(0, n.length() - 4) + ".tla"))) l.add(n.substring(0, n.length() - 4)); } }
    for (final String m : l) {
      final Tool t; ToolIO.setMode(ToolIO.TOOL); ToolIO.reset(); System.setOut(new PrintStream(OutputStream.nullOutputStream()));
      try { t = new FastTool(d.toString(), m, m, new SimpleFilenameToStream(new String[] {d.toString()})); } catch (Throwable e) { not++; continue; } finally { System.setOut(out); }
      if (t.getSpecProcessor().getSpecObj() == null) { not++; continue; } read++;
      for (final ModuleNode n : t.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes()) for (final OpDefNode o : n.getOpDefs()) {
        final Plain p = o.getBody() instanceof OpApplNode ? ((OpApplNode) o.getBody()).plain() : null;
        if (!o.later(t.getId())) { if (p != null && (p.bits & Plain.HARD) != 0 && o.getArity() == 0) { hard++; try { ((Value) t.eval(o.getBody(), Context.Empty, TLCState.Empty)).deepNormalize(); } catch (RuntimeException e) { fails++; } } continue; }
        later++; final Object some = Later.glance(t, o, t.getId()); String why = ""; if (!(some instanceof Value) || some instanceof OpValue || !Itself.settled((Value) some) || !stla.spec.Steady.listed((Value) some)) why = "what stands for it is " + some;
        final CyclicBarrier b = new CyclicBarrier(8); final List<Future<Object>> g = new ArrayList<>(); for (int i = 0; i < 8; i++) { final boolean name = i % 2 == 0; g.add(x.submit(() -> { b.await(); return name ? t.defns.get(o.getName()) : o.getToolObject(t.getId()); })); }
        Value v = null;
        try {
          v = (Value) g.get(1).get(); for (int i = 0; i < 8; i++) { final Object w = g.get(i).get(); if (w != v && (i % 2 == 1 || w instanceof Later || w instanceof Value && w.toString().equals(v.toString()))) why = "two values"; else if (w == v && i % 2 == 0) table++; }
          final boolean sorted = sorted(v), settled = Itself.settled(v); ((OpApplNode) o.getBody()).getArgs(); final Value w = (Value) t.eval(o.getBody(), Context.Empty, TLCState.Empty); w.deepNormalize(); if (!w.toString().equals(v.toString()) || w.compareTo(v) != 0 || w.fingerPrint(1) != v.fingerPrint(1)) why = "the evaluator says " + w;
          if (!sorted) why = "not sorted"; if (!settled) why = "it can still change"; if (!stla.spec.Steady.listed(v)) why = "the compiler can't take it"; if (v instanceof OpValue) why = "an operator"; if (o.later(t.getId())) why = "it still waits";
        } catch (ExecutionException | RuntimeException e) { why = "" + (e.getCause() == null ? e : e.getCause()); }
        if (!why.isEmpty() && wrong++ < 6) out.println(m + ", " + o.getName() + ": " + why + (v == null ? "" : ": " + v));
      }
      for (final Map<OpDefOrDeclNode, Object> n : t.getSpecProcessor().getConstantDefns().values()) for (final Map.Entry<OpDefOrDeclNode, Object> e : n.entrySet()) if (!(e.getValue() instanceof Value) && wrong++ < 6) out.println(m + ", " + e.getKey().getName() + ": the debugger gets " + e.getValue());
    }
    System.out.println(read + " read, " + not + " not; " + later + " values came when somebody asked, for " + table / 4 + " also in the table of names, " + hard + " before, and TLC can't sort " + fails + " of those; " + wrong + " wrong"); if (wrong > 0 || later == 0 || table == 0) System.exit(1);
  }
  /** Whether all that is in it is sorted, without sorting it. */
  private static boolean sorted(final Value v) {
    if (v instanceof TupleValue) { for (final Value e : ((TupleValue) v).elems) if (!sorted(e)) return false; return true; } if (!v.isNormalized()) return false;
    if (v instanceof RecordValue) for (final Value e : ((RecordValue) v).values) if (!sorted(e)) return false; if (v instanceof SetEnumValue) for (final Value e : ((SetEnumValue) v).elems.toArray()) if (!sorted(e)) return false; return true;
  }
}
