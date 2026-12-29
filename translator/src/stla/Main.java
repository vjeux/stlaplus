package stla;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import stla.Model.*;

/**
 * Translates Java sources to Blood: `Main --lib DIR --ext DIRS --src DIR... --cp JARS --out DIR --reflect PREFIXES
 * --suids FILE --skip REGEX --resources DIR`, or `Main @FILE` with one option and its value per line.
 * `--lib` has the Java library, `--ext` other libraries, `--src` the program. `--cp` may be a directory: then it stands for all jars in it.
 * OUT/runtime has the part that is written by hand; `--reflect` names the classes whose members programs look up:
 * beginnings of names, with a `!` at the end if private members count too, a `~` in front if only fields do, or `@FILE` for a file with one per line.
 */
public final class Main {
  public static void main(String[] a) throws Exception {
    if (a.length == 1 && a[0].startsWith("@")) a = Files.readAllLines(Paths.get(a[0].substring(1))).stream().filter(l -> !l.isBlank() && !l.startsWith("#")).flatMap(l -> Stream.of(l.split(" ", 2))).toArray(String[]::new);
    List<Path> src = new ArrayList<>(), lib = new ArrayList<>(), ext = new ArrayList<>();
    String cp = "";
    Path out = null;
    List<String> reflect = new ArrayList<>();
    for (int i = 0; i < a.length; i += 2) {
      switch (a[i]) {
        case "--lib": lib.add(Paths.get(a[i + 1])); break;
        case "--ext": for (String d : a[i + 1].split(",")) ext.add(Paths.get(d)); break;
        case "--src": src.add(Paths.get(a[i + 1])); break;
        case "--cp": cp = Files.isDirectory(Paths.get(a[i + 1])) ? jars(Paths.get(a[i + 1])) : a[i + 1]; break;
        case "--out": out = Paths.get(a[i + 1]); break;
        case "--resources": Out.resources = Paths.get(a[i + 1]); break;
        case "--nulls": Out.nulls = Paths.get(a[i + 1]); break;
        case "--nameless": Nulls.nameless = Paths.get(a[i + 1]); break;
        case "--unchecked": Front.unchecked = Boolean.parseBoolean(a[i + 1]); break;
        case "--starts": Out.starts = a[i + 1]; break;
        case "--skip": Front.skip = a[i + 1]; break;
        case "--suids": for (String l : Files.readAllLines(Paths.get(a[i + 1]))) { String[] x = l.split(" ", 3); Reflect.SUIDS.put(x[0], x[1]); if (x.length > 2) Reflect.FORMS.put(x[0], x[2]); } break;
        case "--reflect":
          for (String r : a[i + 1].split(",")) if (r.startsWith("@")) reflect.addAll(Files.readAllLines(Paths.get(r.substring(1)))); else reflect.add(r);
          break;
        default: throw new IllegalArgumentException(a[i]);
      }
    }
    long t = System.nanoTime();
    List<Front> fronts = new ArrayList<>();
    for (Path l : lib) fronts.add(new Front(List.of(l), true, List.of("--patch-module", "java.base=" + l, "-proc:none", "-nowarn", "-g", "-XDrawDiagnostics")));
    if (!ext.isEmpty()) fronts.add(new Front(ext, true, List.of("-proc:none", "-nowarn", "-g")));
    if (!src.isEmpty()) {
      List<String> o = new ArrayList<>(List.of("-cp", cp, "-sourcepath", "/nonexistent", "-proc:none", "-nowarn", "-g", "-source", "11"));
      if (Front.unchecked) o.addAll(List.of("-Xmaxerrs", "1000000", "-XDshould-stop.ifError=FLOW"));
      fronts.add(new Front(src, false, o));
    }
    for (Front f : fronts) if (f.errors > 0) { System.err.println(f.errors + " errors"); System.exit(1); }
    t = lap("javac", t);
    Build b = new Build(fronts);
    Model w = b.run();
    t = lap("model of " + w.classes.size() + " classes", t);
    b.endings();
    List<Meth> all = new ArrayList<>();
    for (Cls c : w.classes.values()) {
      if (c.clinit != null) all.add(c.clinit);
      for (Meth m : c.meths.values()) if (c.lambda != null || m.decl != null && m.decl.body != null) all.add(m);
    }
    int pass = 0;
    List<String> bugs = Collections.synchronizedList(new ArrayList<>());
    String reflection = "";
    List<String> calls = List.of();
    for (boolean changed = true; changed; pass++) {
      changed = false;
      bugs.clear();
      w.lost.clear();
      w.unreachable.clear();
      w.parts.set(0);
      // javac completes symbols on first use, so only one thread may run the first round.
      Stream<Meth> s = pass == 0 ? all.stream() : all.parallelStream();
      List<Boolean> grew = s.map(m -> {
        int fx = m.fx, facts = m.facts();
        try {
          m.nulls.clear();
          Body e = new Body(b, m.cls, m);
          m.body = e.emit();
          m.fx |= e.fx;
          m.callees.clear();
          m.callees.addAll(e.callees);
          m.bare.clear();
          m.bare.addAll(e.bare);
        } catch (RuntimeException x) { bugs.add(m + ": " + x + (x instanceof IllegalStateException ? "" : " " + x.getStackTrace()[0])); m.body = null; }
        return m.fx != fx || m.facts() != facts;
      }).collect(Collectors.toList());
      for (boolean g : grew) changed |= g;
      // Calls by reflection need dispatchers too.
      Reflect r = new Reflect(b, reflect);
      reflection = r.write();
      calls = r.calls();
      changed |= b.dispatchEffects();
      changed |= b.numbers();
      if (!changed) changed = b.frames(all);
      if (pass > 200) throw new IllegalStateException("effects do not settle");
    }
    t = lap(all.size() + " methods in " + pass + " rounds", t);
    for (String s : new TreeSet<>(bugs)) System.err.println("BUG " + s);
    System.err.println(w.parts.get() + " parts of methods, " + w.lost.size() + " lost, " + w.unreachable.size() + " cannot be reached");
    for (String e : w.unreachable) System.err.println("UNREACHABLE " + e);
    for (Map.Entry<String, String> e : w.lost.entrySet()) System.err.println("LOST " + e.getValue() + "\t" + e.getKey());
    if (!bugs.isEmpty()) System.err.println(bugs.size() + " methods failed");
    Files.deleteIfExists(out.resolve("missing.txt")); // of an earlier run
    if (!w.missing.isEmpty()) {
      StringBuilder s = new StringBuilder();
      for (Map.Entry<String, Integer> e : w.missing.entrySet()) s.append(e.getValue()).append('\t').append(e.getKey()).append('\t').append(w.missingAt.get(e.getKey())).append('\n');
      Files.createDirectories(out);
      Files.writeString(out.resolve("missing.txt"), s.toString());
      System.err.println(w.missing.size() + " library members missing, see missing.txt");
    }
    new Out(b, out, reflection, calls).write();
    lap("output", t);
    if (!bugs.isEmpty() || !w.lost.isEmpty()) System.exit(1);
  }

  private static String jars(Path dir) throws java.io.IOException { try (Stream<Path> l = Files.walk(dir)) { return l.map(Path::toString).filter(p -> p.endsWith(".jar")).sorted().collect(Collectors.joining(":")); } }

  static long lap(String what, long t) {
    long n = System.nanoTime();
    System.err.printf("%-40s %5d ms%n", what, (n - t) / 1000000);
    return n;
  }
}
