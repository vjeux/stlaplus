import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Evaluates the definitions E0, E1, ... of a module that `Exprs.java` wrote with TLC's evaluator, in Java and in the port, and compares
 * the values, how they are printed, normalized, compared and fingerprinted, and the texts of errors.
 *
 * <pre>
 * java Eval.java --java JAVA --jar tla2tools.jar --port stla --out DIR [--jobs N] ROUNDS SEED COUNT
 * </pre>
 *
 * The class Worker below runs on both sides.
 */
public final class Eval {
  static String java, jar, port;
  static Path out;
  static int jobs = 8;

  public static void main(String[] a) throws Exception {
    int i = 0;
    for (; a[i].startsWith("--"); i++) switch (a[i]) {
      case "--java": java = a[++i]; break;
      case "--jar": jar = a[++i]; break;
      case "--port": port = a[++i]; break;
      case "--out": out = Paths.get(a[++i]).toAbsolutePath(); break;
      case "--jobs": jobs = Integer.parseInt(a[++i]); break;
      default: throw new IllegalArgumentException(a[i]);
    }
    int rounds = Integer.parseInt(a[i++]), seed = Integer.parseInt(a[i++]), count = Integer.parseInt(a[i++]);
    Files.createDirectories(out.resolve("classes"));
    String here = Paths.get("").toAbsolutePath().toString();
    Path src = out.resolve("Worker.java");
    Files.writeString(src, WORKER);
    run(List.of(java.replaceAll("java$", "javac"), "-nowarn", "-source", "11", "-target", "11", "-cp", jar, "-d", out.resolve("classes").toString(), src.toString()), out, null);
    String exprs = Paths.get(System.getProperty("exprs")).toAbsolutePath().toString();
    ExecutorService x = Executors.newFixedThreadPool(jobs);
    List<Future<int[]>> all = new ArrayList<>();
    for (int k = 0; k < rounds; k++) {
      int n = seed + k;
      all.add(x.submit(() -> {
        Path d = out.resolve("e" + n);
        Files.createDirectories(d);
        run(List.of(java, exprs, d.toString(), "Ex", "" + count, "" + n), out, null);
        String cp = jar + ":" + out.resolve("classes");
        Map<Integer, String> j = collect(new ArrayList<>(List.of(java, "-Xmx1g", "-Xss16m", "-cp", cp, "Worker", d.toString())), count, 3), p = collect(new ArrayList<>(List.of(port, "-Xmx1g", "-Xss16m", "-cp", cp, "Worker", d.toString())), count, 30);
        int same = 0, other = 0, late = 0;
        StringBuilder b = new StringBuilder();
        for (int e = 0; e < count; e++) {
          String s = j.get(e), t = p.get(e);
          if (s == null || s.contains("OutOfMemoryError") || t != null && t.contains("OutOfMemoryError")) { late++; continue; }
          if (s.equals(t)) { same++; continue; }
          other++;
          b.append("E").append(e).append(" java ").append(s).append("\nE").append(e).append(" port ").append(t).append('\n');
        }
        Files.writeString(d.resolve("diff.txt"), b.toString());
        return new int[] {same, other, late};
      }));
    }
    int[] sum = new int[3];
    for (int k = 0; k < rounds; k++) { int[] r = all.get(k).get(); for (int q = 0; q < 3; q++) sum[q] += r[q]; if (r[1] > 0) System.out.println("DIFFERENT e" + (seed + k) + ": " + r[1]); }
    x.shutdown();
    System.out.println(sum[0] + " expressions the same, " + sum[1] + " different, " + sum[2] + " took too long or too much memory in Java");
  }

  static void run(List<String> l, Path dir, Path text) throws Exception {
    Process p = new ProcessBuilder(l).directory(dir.toFile()).inheritIO().start();
    if (p.waitFor() != 0) throw new IOException("failed: " + l);
  }

  /** What the worker says about each expression. After one that takes too long another worker goes on behind it. */
  static Map<Integer, String> collect(List<String> l, int count, int limit) throws Exception {
    Map<Integer, String> r = new HashMap<>();
    int from = 0;
    l.add("");
    while (from < count) {
      l.set(l.size() - 1, "" + from);
      Process p = new ProcessBuilder(l).redirectErrorStream(true).start();
      p.getOutputStream().close();
      BlockingQueue<String> q = new LinkedBlockingQueue<>();
      Thread t = new Thread(() -> { try (BufferedReader b = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) { for (String s; (s = b.readLine()) != null; ) q.add(s); } catch (IOException e) { } q.add("END"); });
      t.setDaemon(true);
      t.start();
      boolean started = false;
      int at = from;
      while (true) {
        String s = q.poll(started ? limit : 60, TimeUnit.SECONDS);
        if (s == null || s.equals("END")) break;
        if (s.equals("READY")) { started = true; continue; }
        if (!s.startsWith("#")) continue;
        int k = s.indexOf(' ');
        at = Integer.parseInt(s.substring(1, k));
        r.put(at++, s.substring(k + 1));
      }
      p.destroyForcibly();
      p.waitFor();
      if (!started) { if (from == 0) return r; }
      if (at >= count) return r;
      from = at + 1;
    }
    return r;
  }

  static final String WORKER = String.join("\n",
      "import tla2sany.semantic.*;",
      "import tlc2.tool.*;",
      "import tlc2.tool.impl.*;",
      "import tlc2.util.FP64;",
      "import tlc2.value.impl.*;",
      "import util.*;",
      "import java.util.*;",
      "import java.util.List;",
      "import java.util.Set;",
      "public class Worker {",
      "  static String text(String s) { if (s == null) return \"null\"; s = s.replace(\"\\\\\", \"\\\\\\\\\").replace(\"\\n\", \"\\\\n\"); return s.length() > 1500 ? s.substring(0, 1500) + \"...\" + s.length() + \" \" + s.hashCode() : s; }",
      "  static String fail(Throwable e) { return \"!\" + e.getClass().getName() + \" \" + text(String.valueOf(e.getMessage()).replaceAll(\"@[0-9a-f]{4,}\", \"@\")); }",
      "  interface Get { Object get(); }",
      "  static String of(Get g) { try { return text(String.valueOf(g.get())); } catch (Throwable e) { return fail(e); } }",
      "  static Value value(Tool t, OpDefNode d) { return (Value) t.eval(d.getBody(), tlc2.util.Context.Empty, TLCState.Empty, TLCState.Empty, EvalControl.Clear); }",
      "  public static void main(String[] a) throws Exception {",
      "    java.io.PrintStream out = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, \"UTF-8\");",
      "    FP64.Init(3);",
      "    ToolIO.out = ToolIO.err = new java.io.PrintStream(new java.io.ByteArrayOutputStream());",
      "    Tool tool = new FastTool(a[0], \"Ex\", \"Ex\", new SimpleFilenameToStream(a[0]));",
      "    Map<String, OpDefNode> m = new HashMap<>();",
      "    for (OpDefNode d : tool.getSpecProcessor().getRootModule().getOpDefs()) m.put(d.getName().toString(), d);",
      "    int from = Integer.parseInt(a[1]);",
      "    Set<Integer> seen = new HashSet<>();",
      "    for (int i = 0; i < Math.min(from, 60); i++) try { value(tool, m.get(\"E\" + i)); seen.add(i); } catch (Throwable e) { }",
      "    out.println(\"READY\");",
      "    for (int i = from; m.containsKey(\"E\" + i); i++) {",
      "      OpDefNode d = m.get(\"E\" + i);",
      "      StringBuilder b = new StringBuilder(\"#\" + i + \" \");",
      "      Value v = null;",
      "      try { v = value(tool, d); } catch (Throwable e) { b.append(fail(e)); }",
      "      if (v != null) {",
      "        Value w = v;",
      "        b.append(v.getClass().getSimpleName()).append(\" \").append(of(() -> w.toString()));",
      "        b.append(\" | size \").append(of(() -> w.size())).append(\" finite \").append(of(() -> w.isFinite())).append(\" normal \").append(of(() -> w.isNormalized()));",
      // each of these on a new value, since they change it
      "        b.append(\" | fp \").append(of(() -> { Value x = value(tool, d); return x.fingerPrint(FP64.New()); }));",
      "        b.append(\" | deep \").append(of(() -> { Value x = value(tool, d); x.deepNormalize(); return x + \" \" + x.fingerPrint(FP64.New()) + \" \" + x.isNormalized(); }));",
      "        b.append(\" | hash \").append(of(() -> { Value x = value(tool, d); x.deepNormalize(); return x instanceof ModelValue ? 0 : x.hashCode(); }));",
      "        b.append(\" | copy \").append(of(() -> { Value x = value(tool, d); return x.equals(x.deepCopy()) + \" \" + x.compareTo(value(tool, d)); }));",
      "        b.append(\" | set \").append(of(() -> { Value x = value(tool, d).toSetEnum(); return x == null ? null : x.normalize(); }));",
      "        b.append(\" | rcd \").append(of(() -> value(tool, d).toFcnRcd())).append(\" \").append(of(() -> value(tool, d).toTuple())).append(\" \").append(of(() -> value(tool, d).toRcd()));",
      "        for (int k : new int[] {i / 2, i / 3, i / 7}) if (seen.contains(k)) { Value o; try { o = value(tool, m.get(\"E\" + k)); } catch (Throwable e) { continue; } b.append(\" | \").append(of(() -> w.equals(o))).append(\" \").append(of(() -> Integer.signum(o.compareTo(w)))).append(\" \").append(of(() -> w.member(o))); }",
      "        if (i < 60) seen.add(i);",
      "      }",
      "      out.println(b.toString().replace(\"\\r\", \"\\\\r\"));",
      "    }",
      "    System.exit(0);",
      "  }",
      "}");
}
