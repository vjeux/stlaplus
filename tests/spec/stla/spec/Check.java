package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/** Check SPEC CONFIG [STATES]: a breadth-first search by TLC's evaluator, with the compiler beside it. */
public final class Check {
  public static void main(String[] a) throws Exception {
    tlc2.util.FP64.Init(1);
    int most = a.length > 2 ? Integer.parseInt(a[2]) : 3000;
    ToolIO.out = new java.io.PrintStream(java.io.OutputStream.nullOutputStream()); ToolIO.err = ToolIO.out; java.io.PrintStream o = System.out;
    FastTool tool;
    try { tool = new FastTool(a[0], a[1], new SimpleFilenameToStream()); } catch (Throwable e) { o.println("NOT READ " + e); return; }
    Set<Long> seen = new HashSet<>(); ArrayDeque<TLCState> q = new ArrayDeque<>(); List<TLCState> all = new ArrayList<>();
    String end = "all";
    try {
      StateVec v = tool.getInitStates();
      for (int i = 0; i < v.size(); i++) if (tool.isInModel(v.elementAt(i)) && seen.add(v.elementAt(i).fingerPrint())) { q.add(v.elementAt(i)); all.add(v.elementAt(i)); }
      while (!q.isEmpty() && all.size() < most) { TLCState s = q.poll(); for (Action x : tool.getActions()) { StateVec n = tool.getNextStates(x, s); for (int i = 0; i < n.size(); i++) { TLCState t = n.elementAt(i); if (tool.isInModel(t) && tool.isInActions(s, t) && seen.add(t.fingerPrint())) { q.add(t); all.add(t); } } } }
      if (!q.isEmpty()) end = "first";
    } catch (Throwable e) { end = "until an error of TLC, the first"; }
    Engine n = new Engine(tool);
    for (TLCState s : all) n.learn(s);
    try { for (TLCState s : all) n.check(s); } catch (Throwable e) { java.io.StringWriter w = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(w)); o.println("BUG " + w.toString().replace("\n", " ").replace("\t", "").substring(0, Math.min(400, w.toString().length()))); }
    long t = n.same + n.asked + n.other;
    o.println((n.other + n.wrong > 0 ? "DIFFERENT " : "ok ") + end + " " + n.states + " states, " + tool.getActions().length + " actions: " + n.same + " the same, " + n.asked + " asked, " + n.other + " different, " + n.late + " states of another form; invariants " + n.right + " the same, " + n.open + " asked, " + n.wrong + " different; fingerprints " + n.printed + " compared, " + n.unprinted + " not made" + (n.hit.isEmpty() ? "" : " | " + n.hit));
    o.println("ROWS " + n.fitted + " " + n.unfitted);
    if (n.first != null) o.println(n.first);
  }
}
