import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * Leads TLC's debugger through random sessions, in Java and in the port: breakpoints with and without conditions, all kinds of steps,
 * stacks, variables, expressions, jumps to other states. Whatever one side answers, the other has to answer, too.
 *
 * <pre>
 * javac -d CLASSES Compare.java Debug.java
 * java -cp CLASSES Debug --java JAVA --jar tla2tools.jar --port stla --out DIR [--jobs N] SESSIONS SEED [STEPS]
 * </pre>
 */
public final class Debug {
  static String java, jar, port;
  static Path out;
  static int jobs = 4;

  // Each has more than one line where something can stop, and values of many kinds.
  static final String[][] SPECS = {
    {"M", "EXTENDS Naturals, Sequences, TLC\nVARIABLES x, y\nf[n \\in 0..3] == IF n = 0 THEN 1 ELSE n * f[n - 1]\nG(a, b) ==\n  LET s == a + b\n      t == s * 2\n  IN  /\\ s < 9\n      /\\ t < 18\nInit ==\n  /\\ x \\in 0..1\n  /\\ y = [a |-> x, b |-> <<x, {x}>>]\nA ==\n  /\\ x < 3\n  /\\ x' = x + 1\n  /\\ y' = [y EXCEPT !.a = f[x], !.b = Append(@, x)]\nB ==\n  \\E i \\in 1..2 :\n    /\\ G(x, i)\n    /\\ x' = i\n    /\\ UNCHANGED y\nNext == A \\/ B\nInv == x < 4\nInv2 ==\n  \\A i \\in DOMAIN y.b : y.b[i] # 7\n", "INIT Init\nNEXT Next\nINVARIANT Inv\nINVARIANT Inv2\nCHECK_DEADLOCK FALSE\n"},
    {"M", "EXTENDS Integers, FiniteSets, TLC\nCONSTANT C\nVARIABLES x, s\nvars == <<x, s>>\nOp(z) == z \\cup {x}\nInit == x = 0 /\\ s = {}\nStep(c) ==\n  /\\ c \\notin s\n  /\\ s' = s \\cup {c}\n  /\\ x' = Cardinality(s')\nReset ==\n  /\\ s = C\n  /\\ s' = {}\n  /\\ x' = -1\nNext ==\n  \\/ \\E c \\in C : Step(c)\n  \\/ Reset\nSpec == Init /\\ [][Next]_vars /\\ WF_vars(Next)\nBad ==\n  x <= Cardinality(C) - 1\nLive == <>[](x = 2)\nCon ==\n  x > -5\nAct ==\n  x' # 100\n", "CONSTANT C = {c1, c2}\nSPECIFICATION Spec\nINVARIANT Bad\nPROPERTY Live\nCONSTRAINT Con\nACTION_CONSTRAINT Act\n"},
    {"M", "EXTENDS Naturals, Sequences, TLC, N\nVARIABLES q, n\nI == INSTANCE N WITH lim <- 2\nInit ==\n  /\\ q = <<>>\n  /\\ n = 0\nPut ==\n  /\\ Len(q) < 2\n  /\\ q' = Append(q, n)\n  /\\ n' = I!Inc(n)\nGet ==\n  /\\ q # <<>>\n  /\\ q' = Tail(q)\n  /\\ n' = Head(q)\nWrong ==\n  /\\ n = 2\n  /\\ q' = q\n  /\\ n' = q[5]\nNext == Put \\/ Get \\/ Wrong\nInv ==\n  /\\ Len(q) <= 2\n  /\\ n \\in 0..5\n", "INIT Init\nNEXT Next\nCONSTANT lim = 3\nINVARIANT Inv\n"},
    {"M", "EXTENDS Naturals, TLC\nVARIABLE x\nRECURSIVE Sum(_)\nSum(n) ==\n  IF n = 0\n  THEN 0\n  ELSE n + Sum(n - 1)\nInit ==\n  x = 1\nNext ==\n  \\/ /\\ x < 5\n     /\\ x' = CASE x % 2 = 0 -> x + 1\n               [] x = 3 -> Sum(2) + 1\n               [] OTHER -> x + 1\n  \\/ /\\ x = 4\n     /\\ PrintT(<<\"four\", x>>)\n     /\\ x' = \"a\" + 1\nInv == Sum(x) < 20\n", "INIT Init\nNEXT Next\nINVARIANT Inv\n"},
    // Plain data in every place: SANY makes one node for each piece, and its parts only when somebody asks.
    {"M", "EXTENDS Naturals, Sequences, TLC\nVARIABLES x, y\nT ==\n  <<[k |-> 1, l |-> \"a\"], [k |-> 2, l |-> \"b\"], [k |-> 3, l |-> \"c\"]>>\nOp(a) ==\n  <<a, \"m\", 8>>\nInit ==\n  /\\ x = 1\n  /\\ y \\in {<<{1, 2}, \"a\", 3>>, <<{2, 1, 3}, \"b\", 5>>}\nA ==\n  /\\ x < 3\n  /\\ x' = x + 1\n  /\\ y' = <<{3, 2}, T[x'].l, 7>>\nB ==\n  /\\ y[2] \\in {\"b\", \"c\", \"d\"}\n  /\\ y' = <<{1, 2, 3}, \"k\", 9>>\n  /\\ UNCHANGED x\nC ==\n  /\\ y = <<{3, 2, 1}, \"k\", 9>>\n  /\\ y' = Op({4, 5, 6})\n  /\\ x' = x\nNext == A \\/ B \\/ C\nInv ==\n  y # <<{1, 2, 3}, \"m\", 8>>\nInv2 ==\n  \\A i \\in {1, 2, 3} :\n    y # <<{i, 7}, \"a\", i>>\n", "INIT Init\nNEXT Next\nINVARIANT Inv\nINVARIANT Inv2\nCHECK_DEADLOCK FALSE\n"},
  };
  static final String N = "---- MODULE N ----\nEXTENDS Naturals\nCONSTANT lim\nInc(v) ==\n  IF v < lim\n  THEN v + 1\n  ELSE 0\n====\n";
  static final String[] EXPRS = {"x", "x + 1", "y", "y.a", "y.b[1]", "s", "q", "Len(q)", "n", "n = 1", "TRUE", "1 = \"a\"", "x' = 1", "x'", "x' > x", "\\E i \\in 1..3 : i = 2", "Inv", "nope", "1 +", "TLCGet(\"level\")", "TLCGet(\"level\") > 1", "Init", "f[3]", "f[9]", "Sum(3)", "[](TRUE)", "ENABLED Next", "{1, 2} \\cup {3}", "[a |-> <<1, 2>>]", "C", "i", "c", "LET k == 2 IN k * 2", "", "\"text\"", "G(1, 2)", "Next", "UNCHANGED x", "T", "T[2]", "<<1, 2, 3>>", "[k |-> 7, l |-> {3, 2, 1}]", "y = <<{3, 2, 1}, \"k\", 9>>", "{1, 2, 3} = {3, 2, 1}", "y \\in {<<{1, 2}, \"a\", 3>>, <<{2, 1, 3}, \"b\", 5>>}", "Op(1)", "<<1, 2, 3>> = 1"};

  // ---------------------------------------------------------------- JSON

  static final class Json {
    final String s;
    int i;
    Json(String s) { this.s = s; }
    void space() { while (i < s.length() && s.charAt(i) <= ' ') i++; }
    Object value() {
      space();
      char c = s.charAt(i);
      if (c == '{') { i++; Map<String, Object> m = new TreeMap<>(); space(); while (s.charAt(i) != '}') { if (s.charAt(i) == ',') i++; space(); String k = string(); space(); i++; m.put(k, value()); space(); } i++; return m; }
      if (c == '[') { i++; List<Object> l = new ArrayList<>(); space(); while (s.charAt(i) != ']') { if (s.charAt(i) == ',') i++; l.add(value()); space(); } i++; return l; }
      if (c == '"') return string();
      int k = i;
      while (i < s.length() && ",]} \n\r\t".indexOf(s.charAt(i)) < 0) i++;
      String w = s.substring(k, i);
      return w.equals("true") ? (Object) true : w.equals("false") ? (Object) false : w.equals("null") ? null : w.matches("-?\\d+") ? (Object) Long.valueOf(w) : (Object) Double.valueOf(w);
    }
    String string() {
      StringBuilder b = new StringBuilder();
      for (i++; s.charAt(i) != '"'; i++) {
        char c = s.charAt(i);
        if (c != '\\') { b.append(c); continue; }
        c = s.charAt(++i);
        if (c == 'u') { b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); i += 4; } else b.append(c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c == 'b' ? '\b' : c == 'f' ? '\f' : c);
      }
      i++;
      return b.toString();
    }
  }
  static String quote(String s) {
    StringBuilder b = new StringBuilder("\"");
    for (char c : s.toCharArray()) if (c == '"' || c == '\\') b.append('\\').append(c); else if (c < ' ') b.append(String.format("\\u%04x", (int) c)); else b.append(c);
    return b.append('"').toString();
  }

  // ---------------------------------------------------------------- one TLC

  static final class Side {
    final Process p;
    final Path dir, text;
    Socket socket;
    OutputStream to;
    final LinkedBlockingQueue<Map<String, Object>> in = new LinkedBlockingQueue<>();
    final Map<Long, String> names = new HashMap<>(); // ids are random numbers
    final StringBuilder log = new StringBuilder(), output = new StringBuilder();
    /** What was printed; the lines of loggers and of the debugger's thread come last, since they are written at any time. */
    String printed() throws IOException {
      StringBuilder a = new StringBuilder(), b = new StringBuilder();
      boolean rest = false;
      for (String l : clean(Files.readString(text)).replaceAll("(listening on .*:)\\d+", "$1PORT").split("\n")) {
        if (l.matches("[A-Z][a-z]{2} \\d+, \\d{4} .* [AP]M .*")) rest = true;
        boolean own = rest || l.startsWith("Debugger is listening");
        (own ? b : a).append(l).append('\n');
        if (rest && l.matches("(WARNING|INFO): .*")) rest = false;
        if (rest && l.isEmpty()) rest = false;
      }
      return a + "---- loggers\n" + b;
    }
    final List<Map<String, Object>> events = new ArrayList<>();
    void flush() { for (Map<String, Object> m : events) log.append(m.get("event") == null ? "? " + show(m, "") : "event " + m.get("event") + " " + show(m.get("body"), "")).append('\n'); events.clear(); }
    List<Long> frames = new ArrayList<>(), refs = new ArrayList<>(), states = new ArrayList<>();
    int seq, stops, seen;
    boolean closed, silent, alive, ended;

    Side(boolean reference, Path dir, List<String> args) throws Exception {
      this.dir = dir;
      text = dir.resolveSibling(dir.getFileName() + ".txt");
      List<String> l = new ArrayList<>(reference ? List.of(java, "-XX:+UseParallelGC", "-XX:ParallelGCThreads=2", "-Xmx1g", "-cp", jar) : List.of(port, "-Xmx1g", "-cp", jar));
      l.addAll(args);
      p = new ProcessBuilder(l).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(text.toFile()).start();
      Matcher m = null;
      long end = System.nanoTime() + 60_000_000_000L;
      while (System.nanoTime() < end && p.isAlive()) {
        m = Pattern.compile("Debugger is listening on .*:(\\d+)").matcher(Files.readString(text));
        if (m.find()) break;
        Thread.sleep(20);
      }
      if (m == null || !m.reset().find()) { closed = true; return; }
      while (System.nanoTime() < end && p.isAlive() && !Files.readString(text).contains("Starting...")) Thread.sleep(20);
      Thread.sleep(700);
      socket = new Socket("127.0.0.1", Integer.parseInt(m.group(1)));
      to = socket.getOutputStream();
      Thread t = new Thread(this::read);
      t.setDaemon(true);
      t.start();
    }
    @SuppressWarnings("unchecked") void read() {
      try (InputStream s = new BufferedInputStream(socket.getInputStream())) {
        while (true) {
          StringBuilder h = new StringBuilder();
          while (h.indexOf("\r\n\r\n") < 0) { int c = s.read(); if (c < 0) throw new EOFException(); h.append((char) c); }
          Matcher m = Pattern.compile("Content-Length: *(\\d+)").matcher(h);
          m.find();
          in.add((Map<String, Object>) new Json(new String(s.readNBytes(Integer.parseInt(m.group(1))), StandardCharsets.UTF_8)).value());
        }
      } catch (Exception e) { }
      in.add(Map.of("type", "closed"));
    }

    /** The same text for the same answer: ids by their order. */
    String show(Object o, String key) {
      if (o instanceof Map) { StringJoiner j = new StringJoiner(", ", "{", "}"); for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) j.add(e.getKey() + ": " + show(e.getValue(), (String) e.getKey())); return j.toString(); }
      if (o instanceof List) { StringJoiner j = new StringJoiner(", ", "[", "]"); for (Object e : (List<?>) o) j.add(show(e, key)); return j.toString(); }
      if (o instanceof Long && (key.equals("id") || key.equals("variablesReference") || key.endsWith("Id")) && (Long) o > 1000) return names.computeIfAbsent((Long) o, k -> "#" + names.size());
      if (o instanceof String) return quote(clean((String) o));
      return String.valueOf(o);
    }
    String clean(String s) { return s.replace(dir.toString(), "DIR").replaceAll("/[^ :()\"]*/(tlc-)?[0-9]{9,}/", "TMP/").replaceAll("jar:file:[^ !]*!", "JAR!").replaceAll("__Debugger(Expr|Module)__\\d+", "__Debugger$1__N").replaceAll("(?m)^(\tat |\t\\.\\.\\. \\d+ (more|common)).*\n?", ""); }

    void event(Map<String, Object> m) {
      Object e = m.get("event");
      if (m.get("type").equals("closed")) { closed = true; return; }
      if (e == null) { events.add(m); return; }
      if (e.equals("output")) { output.append(((Map<?, ?>) m.get("body")).get("output")); return; }
      if (e.equals("stopped")) stops++;
      events.add(m);
    }
    Map<String, Object> next(int ms) throws Exception { return in.poll(ms, TimeUnit.MILLISECONDS); }

    /** Sends a request and answers what comes back. */
    Object ask(String command, String args) throws Exception {
      int k = ++seq;
      byte[] b = ("{\"seq\": " + k + ", \"type\": \"request\", \"command\": " + quote(command) + (args == null ? "" : ", \"arguments\": " + args) + "}").getBytes(StandardCharsets.UTF_8);
      try { to.write(("Content-Length: " + b.length + "\r\n\r\n").getBytes()); to.write(b); to.flush(); } catch (IOException e) { } // it has ended, but what it wrote until then is still to be read
      long end = System.nanoTime() + 60_000_000_000L;
      while (!closed && System.nanoTime() < end) {
        Map<String, Object> m = next(500);
        if (m == null) { if (!p.isAlive()) break; continue; }
        if (!"response".equals(m.get("type")) || !m.get("request_seq").equals((long) k) && !String.valueOf(m.get("request_seq")).equals("" + k)) { event(m); continue; }
        log.append("answer ").append(m.get("success")).append(m.containsKey("message") ? " " + quote(clean(String.valueOf(m.get("message")))) : "").append(' ').append(show(m.get("body"), "")).append('\n');
        return m.get("body");
      }
      events.clear();
      log.append(closed || !p.isAlive() ? "the end\n" : "no answer\n");
      ended = true;
      silent = !closed && p.isAlive();
      return null;
    }
    /** Waits until TLC stops again or ends. */
    void stopped() throws Exception {
      long end = System.nanoTime() + 60_000_000_000L;
      while (!closed && stops <= seen && System.nanoTime() < end) { Map<String, Object> m = next(500); if (m != null) event(m); else if (!p.isAlive()) break; }
      if (ended) events.clear();
      else if (stops <= seen) { events.clear(); log.append(closed || !p.isAlive() ? "the end\n" : "still running\n"); ended = true; silent = !closed && p.isAlive(); closed = true; }
      seen = stops;
      flush();
    }
    @SuppressWarnings("unchecked") static List<Object> list(Object body, String key) { Object o = body instanceof Map ? ((Map<String, Object>) body).get(key) : null; return o instanceof List ? (List<Object>) o : List.of(); }
  }

  interface Each { void run(Side s) throws Exception; }

  static final class Session {
    final Random r;
    final Side[] sides = new Side[2];
    Session(long seed) { r = new Random(seed); for (int i = 0; i < 3; i++) r.nextInt(); }
    boolean p(int percent) { return r.nextInt(100) < percent; }
    void both(String what, Each e) throws Exception { for (Side s : sides) { s.log.append("> ").append(what).append('\n'); e.run(s); s.flush(); } }
    boolean over() { return sides[0].closed || sides[1].closed || sides[0].silent || sides[1].silent; }
    /** One of the ids that both have seen, by position. */
    int pick(java.util.function.Function<Side, List<Long>> f) { int n = Math.min(f.apply(sides[0]).size(), f.apply(sides[1]).size()); return n == 0 ? -1 : r.nextInt(n); }
    String expr() { return EXPRS[r.nextInt(EXPRS.length)]; }

    void breakpoints(String[] spec) throws Exception {
      String m = p(80) ? "M" : p(80) ? "N" : "Naturals";
      int lines = m.equals("M") ? spec[1].split("\n").length + 1 : 8, n = r.nextInt(4);
      StringJoiner j = new StringJoiner(", ", "[", "]");
      for (int i = 0; i < n; i++) j.add("{\"line\": " + (1 + r.nextInt(lines)) + (p(30) ? ", \"column\": " + (1 + r.nextInt(12)) : "") + (p(30) ? ", \"hitCondition\": \"" + new String[] {"1", "2", "3", "x", "> 1"}[r.nextInt(5)] + "\"" : "") + (p(30) ? ", \"condition\": " + quote(expr()) : "") + "}");
      both("setBreakpoints " + m + " " + j, s -> s.ask("setBreakpoints", "{\"source\": {\"name\": \"" + m + ".tla\", \"path\": " + quote(s.dir.resolve(m + ".tla").toString()) + "}, \"breakpoints\": " + j + "}"));
    }
    void look() throws Exception {
      String a = "{\"threadId\": 0" + (p(20) ? ", \"startFrame\": " + (r.nextInt(12) - 1) : "") + (p(20) ? ", \"levels\": " + r.nextInt(5) : "") + "}";
      both("stackTrace " + a, s -> { Object b = s.ask("stackTrace", a); s.frames = new ArrayList<>(); for (Object f : Side.list(b, "stackFrames")) s.frames.add((Long) ((Map<?, ?>) f).get("id")); });
      int looks = r.nextInt(3);
      for (int i = 0; i < looks && !over(); i++) {
        int k = pick(s -> s.frames);
        if (k < 0) return;
        both("scopes of frame " + k, s -> { Object b = s.ask("scopes", "{\"frameId\": " + s.frames.get(k) + "}"); s.refs = new ArrayList<>(); for (Object o : Side.list(b, "scopes")) refs(s, o); });
        for (int d = 0; d < 4 && !over(); d++) {
          int v = pick(s -> s.refs);
          if (v < 0) break;
          both("variables of " + v, s -> { Object b = s.ask("variables", "{\"variablesReference\": " + s.refs.get(v) + "}"); for (Object o : Side.list(b, "variables")) refs(s, o); });
        }
      }
    }
    static void refs(Side s, Object o) { Object v = ((Map<?, ?>) o).get("variablesReference"); if (v instanceof Long && (Long) v > 0) s.refs.add((Long) v); }
    void evaluate() throws Exception {
      int k = pick(s -> s.frames);
      if (k < 0) return;
      String e = expr(), c = new String[] {"repl", "hover", "watch", "clipboard", "variables", "foo"}[r.nextInt(6)];
      String x = c.equals("hover") && p(80) ? null : e;
      int line = 2 + r.nextInt(20), col = 1 + r.nextInt(8);
      both("evaluate " + c + " " + (x == null ? line + ":" + col : e) + " in frame " + k, s -> s.ask("evaluate", "{\"context\": \"" + c + "\", \"frameId\": " + s.frames.get(k) + ", \"expression\": " + quote(x != null ? x : "tlaplus://" + s.dir.resolve("M.tla") + "?M#" + line + " " + col + " " + line + " " + (col + 1)) + "}"));
    }

    void run(Path dir, int steps) throws Exception {
      String[] spec = SPECS[r.nextInt(SPECS.length)];
      for (String d : new String[] {"java", "port"}) { Path q = Files.createDirectories(dir.resolve(d)); Files.writeString(q.resolve("M.tla"), "---- MODULE M ----\n" + spec[1] + "====\n"); Files.writeString(q.resolve("M.cfg"), spec[2]); Files.writeString(q.resolve("N.tla"), N); }
      List<String> args = new ArrayList<>(List.of("tlc2.TLC", "-fp", "1", "-seed", "1", "-workers", "1", "-noTE", "-debugger", "port=0" + (p(25) ? ",nohalt" : "")));
      if (p(35)) args.addAll(List.of("-simulate", "num=3", "-depth", "8"));
      if (p(20)) args.add("-continue");
      args.add("M");
      sides[0] = new Side(true, dir.resolve("java"), args);
      sides[1] = new Side(false, dir.resolve("port"), args);
      both(String.join(" ", args), s -> { if (s.closed) s.log.append("does not listen\n"); });
      if (!over()) both("initialize", s -> s.ask("initialize", "{\"adapterID\": \"tla\", \"linesStartAt1\": true, \"columnsStartAt1\": true}"));
      if (!over()) both("launch", s -> { s.ask("launch", "{}"); s.stopped(); });
      if (!over() && p(70)) breakpoints(spec);
      if (!over() && p(40)) exceptions();
      if (!over()) both("configurationDone", s -> s.ask("configurationDone", "{}"));
      for (int i = 0; i < steps && !over(); i++) {
        int k = r.nextInt(100);
        if (k < 6) breakpoints(spec);
        else if (k < 9) exceptions();
        else if (k < 30) look();
        else if (k < 40) evaluate();
        else if (k < 42) both("threads", s -> s.ask("threads", null));
        else if (k < 44) { String c = new String[] {"source", "loadedSources", "goto", "attach", "restart", "setFunctionBreakpoints", "dataBreakpointInfo", "modules", "completions", "setVariable", "exceptionInfo", "foo", "pause", "cancel", "stepInTargets", "terminateThreads"}[r.nextInt(16)]; both(c, s -> s.ask(c, "{}")); }
        else if (k < 48) { int v = pick(s -> s.refs); if (v >= 0) go("gotoState " + v, s -> s.ask("gotoState", "{\"variablesReference\": " + s.refs.get(v) + "}")); }
        else { String c = k < 60 ? "continue" : k < 72 ? "next" : k < 84 ? "stepIn" : k < 90 ? "stepOut" : k < 95 ? "stepBack" : "reverseContinue"; go(c, s -> s.ask(c, "{\"threadId\": 0}")); }
      }
      boolean end = p(50);
      if (!over()) both(end ? "terminate" : "disconnect", s -> s.ask(end ? "terminate" : "disconnect", "{}"));
      // Without a debugger TLC goes on to its end.
      for (Side s : sides) { s.p.waitFor(s.silent ? 1 : 60, TimeUnit.SECONDS); s.alive = s.p.isAlive(); if (s.alive) s.log.append("is alive\n"); else s.log.append("exit code ").append(s.p.exitValue()).append('\n'); s.p.destroyForcibly().waitFor(); }
    }
    void exceptions() throws Exception {
      String[] names = {"ExceptionBreakpointsFilter", "UnsatisfiedBreakpointsFilter", "SpecBreakpointsFilter", "InvariantBreakpointsFilter", "Nope"};
      StringJoiner f = new StringJoiner(", ", "[", "]"), o = new StringJoiner(", ", "[", "]");
      for (String x : names) if (p(35)) f.add(quote(x)); else if (p(25)) o.add("{\"filterId\": " + quote(x) + (p(60) ? ", \"condition\": " + quote(expr()) : "") + "}");
      String a = "{\"filters\": " + f + ", \"filterOptions\": " + o + "}";
      both("setExceptionBreakpoints " + a, s -> s.ask("setExceptionBreakpoints", a));
    }
    void go(String what, Each e) throws Exception { both(what, s -> { e.run(s); s.stopped(); }); }
  }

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
    int count = Integer.parseInt(a[i++]), seed = Integer.parseInt(a[i++]), steps = i < a.length ? Integer.parseInt(a[i]) : 60;
    ExecutorService x = Executors.newFixedThreadPool(jobs);
    List<Future<String>> all = new ArrayList<>();
    int[] answers = new int[2];
    for (int k = 0; k < count; k++) {
      int n = seed + k;
      all.add(x.submit(() -> {
        Path dir = out.resolve("d" + n);
        if (Files.exists(dir)) try (java.util.stream.Stream<Path> w = Files.walk(dir)) { w.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete()); }
        Session s = new Session(n);
        s.run(dir, steps);
        String[] t = new String[2];
        for (int q = 0; q < 2; q++) { Side d = s.sides[q]; t[q] = Compare.normal(d.log + (d.alive ? "" : "==== output\n" + d.clean(d.output.toString()) + "\n==== text\n" + d.printed())); Files.writeString(dir.resolve(q == 0 ? "java.log" : "port.log"), t[q]); }
        synchronized (answers) { answers[0] += t[0].split("\nanswer ").length - 1; answers[1] += s.sides[0].stops; }
        return t[0].equals(t[1]) ? null : "DIFFERENT d" + n;
      }));
    }
    int bad = 0;
    for (Future<String> f : all) { String s; try { s = f.get(); } catch (ExecutionException e) { s = "FAILED " + e.getCause(); e.getCause().printStackTrace(); } if (s != null) { bad++; System.out.println(s); } }
    x.shutdown();
    System.out.println((count - bad) + " sessions the same, " + bad + " different; " + answers[0] + " answers, " + answers[1] + " stops");
    System.exit(0);
  }
}
