package tlc2.debug;

import java.nio.file.*;
import java.util.*;
import org.eclipse.lsp4j.debug.*;
import tlc2.tool.TLCState;
import tlc2.value.impl.Value;

/**
 * The frames of TLC's debugger, without a client, a socket or a clock. `Frames SEED STOPS OUT ARGUMENTS OF TLC...` runs TLC with a debugger that stops at places chosen by SEED: at each frame with a small chance, whatever it is. At each stop it writes to OUT all that a client could see of all frames on the stack, from the top to the bottom: name, place, hint, scopes, variables with those inside of them
 * three levels deep, the state and the one before it, whether its functions and records are sorted yet, and what some expressions give. Two runs of the same specification stop at the same frames, so a difference is one of the values. The numbers of frames and variables are drawn by chance and are left out.
 *
 * A frame shows the values as they were when TLC made it. TLC copies them for that, we only do it before one of them is sorted in place (`InPlace`), so what matters is what happens to a value while the frames below are still there. `-Dat=N` stops only at the frame with the number N.
 *
 *     javac -cp tla2tools.jar -d /tmp/frames tests/spec/Frames.java
 *     java -cp /tmp/frames:tla2tools.jar tlc2.debug.Frames 1 20 /tmp/a -noTE -workers 1 -fp 0 M
 *     java -cp /tmp/frames:CLASSES:tla2tools.jar tlc2.debug.Frames 1 20 /tmp/b -noTE -workers 1 -fp 0 M; cmp /tmp/a /tmp/b
 *
 * `FramesOf.java` writes specifications in which values change while the search is in the middle of an expression.
 */
public class Frames {
  static final StringBuilder out = new StringBuilder();
  static final int AT = Integer.getInteger("at", -1);
  static int stops, most, seen;
  static Random r;

  static final class Mine extends TLCDebugger {
    Mine() { super(Step.Continue, false); }

    @Override protected synchronized void haltExecution(TLCStackFrame f, int level) {
      seen++;
      if (AT >= 0 ? seen != AT : stops >= most || r.nextInt(stops < 6 ? 25 : 90) != 0) return;
      stops++;
      f.preHalt(this);
      out.append("==== level ").append(level).append(" frame ").append(seen).append('\n');
      try {
        prepare();
        int i = 0;
        for (TLCStackFrame g : stack) if (i < 15) frame(i++, g);
        if (stack.peek() instanceof TLCStateStackFrame) for (TLCStackFrame g : ((TLCStateStackFrame) stack.peek()).getTraceAsStackFrames()) frame(1000 + i++, g);
      } catch (Exception e) { out.append("EXCEPTION ").append(e).append('\n'); }
      f.postHalt(this);
    }

    /** What our debugger does when it stops. TLC has nothing of the kind. */
    void prepare() throws Exception {
      try { var m = TLCDebugger.class.getDeclaredMethod("looked"); m.setAccessible(true); m.invoke(this); } catch (NoSuchMethodException e) { }
    }

    void frame(int i, TLCStackFrame f) {
      out.append(i).append(' ').append(f.getClass().getSimpleName()).append(" [").append(f.getName()).append("] ").append(f.getLine()).append(':').append(f.getColumn()).append('-').append(f.getEndLine()).append(':').append(f.getEndColumn());
      out.append(' ').append(f.getSource().getName()).append(' ').append(f.getSource().getPath()).append(' ').append(f.getPresentationHint()).append('\n');
      if (f instanceof TLCStateStackFrame) out.append("  T ").append(text(f.getT())).append(" S ").append(text(f.getS())).append('\n');
      for (Scope q : f.getScopes()) { out.append("  scope ").append(q.getName()).append('\n'); variables(f, q.getVariablesReference(), 2, "    "); }
      for (String e : List.of("x", "n + 1", "f", "ENABLED Next", "TLCGet(\"level\")", "x'")) {
        out.append("  ").append(e).append(" = ").append(clean(f.evaluate(e).getResult())).append('\n');
        if (i > 1) break;
      }
    }

    static String clean(String s) { return s == null ? "null" : s.replaceAll("__DebuggerModule__\\d+", "MODULE").replaceAll("\n\tat [^\n]*", ""); }

    static String text(TLCState t) {
      if (t == null) return "null";
      StringBuilder b = new StringBuilder("level " + t.getLevel() + " " + t.workerId + " " + t.uid + " " + (t.hasAction() ? t.getAction().getLocation() : "-") + " " + (t.getPredecessor() == null ? "no" : "a") + " predecessor");
      for (var v : t.getVals().entrySet()) b.append("; ").append(v.getKey()).append('=').append(v.getValue() == null ? "null" : v.getValue() + " " + v.getValue().getClass().getSimpleName() + (((Value) v.getValue()).isNormalized() ? " sorted" : ""));
      return b.toString();
    }

    void variables(TLCStackFrame f, int ref, int deep, String in) {
      if (ref == 0 || deep < 0) return;
      Variable[] l;
      try { l = f.getVariables(ref); } catch (RuntimeException e) { out.append(in).append(e.getClass().getSimpleName()).append(' ').append(clean(e.getMessage())).append('\n'); return; }
      int k = 0;
      for (Variable v : l) {
        if (k++ > 12) break;
        out.append(in).append(v.getName()).append(" : ").append(v.getType()).append(" = ").append(clean(v.getValue())).append('\n');
        variables(f, v.getVariablesReference(), deep - 1, in + "  ");
      }
    }
  }

  public static void main(String[] a) throws Exception {
    r = new Random(Long.parseLong(a[0]));
    most = Integer.parseInt(a[1]);
    TLCDebugger.Factory.OVERRIDE = new Mine();
    List<String> c = new ArrayList<>(List.of("-debugger", "port=1"));
    c.addAll(Arrays.asList(a).subList(3, a.length));
    Runtime.getRuntime().addShutdownHook(new java.lang.Thread(() -> {
      try { Files.writeString(Path.of(a[2]), out + "==== " + stops + " stops, " + seen + " frames\n"); } catch (java.io.IOException e) { e.printStackTrace(); }
    }));
    tlc2.TLC.main(c.toArray(new String[0]));
  }
}
