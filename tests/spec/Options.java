import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Options PROGRAM JOBS EACH DIR...: TLC's options and system properties, each with some of the models in the directories, without and with the compiler.
 * Everything that TLC prints and writes must be the same, apart from times and names of temporary directories. EACH is the number of models for each option.
 */
public class Options {
  static final int LIMIT = Integer.getInteger("limit", 20);
  /** What goes in front of the class, `|`, and what goes behind it. FILE is a file in the directory of the run, whose text is compared, too. */
  static final String[] OPTIONS = {
    "|", "|-maxSetSize 10", "|-maxSetSize 12", "|-maxSetSize 40", "|-maxSetSize 63", "|-maxSetSize 64", "|-maxSetSize 100", "|-deadlock", "|-continue", "|-continue -deadlock", "|-difftrace",
    "|-terse", "|-gzip", "|-view", "|-nowarning", "|-debug", "|-cleanup", "|-tool", "|-invlevel 3", "|-invlevel 6", "|-fp 17", "|-fpbits 0", "|-fpbits 3", "|-fpmem 0.01",
    "|-dump FILE", "|-dump dot FILE", "|-dump dot,colorize,actionlabels FILE", "|-dump dot,snapshot FILE", "|-userFile FILE", "|-coverage 1", "|-depth 3", "|-dfid 4", "|-checkpoint 0", "|-checkpoint 1", "|-lncheck default", "|-lncheck seqfinal",
    "|-simulate num=20", "|-simulate num=20 -depth 5", "|-generate num=20", "|-workers 2", "|-suppressMessages 2200", "|-messagesAsErrors 2190",
    "-Dtlc2.TLC.stopAfter=2|-checkpoint 1", "-Dtlc2.TLC.progressInterval=1|", "-Dtlc2.TLCGlobals.chkpt=1000 -Dtlc2.TLC.progressInterval=1|",
    "-Dtlc2.TLCGlobals.coverage=1|", "-Dtlc2.TLCGlobals.coverage=2|", "-Dtlc2.TLCGlobals.coverage=3|", "-Dtlc2.tool.impl.Tool.TLCStateMutExt=true|", "-Dtlc2.tool.impl.Tool.cdot=true|", "-Dtlc2.tool.impl.Tool.probabilistic=true|",
    "-Dtlc2.tool.queue.DiskStateQueue.BufSize=1|", "-Dtlc2.tool.queue.DiskStateQueue.BufSize=7|", "-Dtlc2.tool.queue.DiskStateQueue.BufSize=7 -Dtlc2.TLC.stopAfter=2|-checkpoint 1", "-Dtlc2.tool.queue.IStateQueue=MemStateQueue|", "-Dtlc2.tool.queue.IStateQueue=StateDeque|", "-Dtlc2.tool.queue.IStateQueue=DiskByteArrayQueue|", "-Dtlc2.tool.ModelChecker.BAQueue=true|",
    "-Dtlc2.tool.fp.FPSet.impl=tlc2.tool.fp.MSBDiskFPSet|", "-Dtlc2.tool.fp.FPSet.impl=tlc2.tool.fp.LSBDiskFPSet|", "-Dtlc2.tool.fp.FPSet.impl=tlc2.tool.fp.MemFPSet|", "-Dtlc2.tool.fp.FPSet.impl=tlc2.tool.fp.OffHeapDiskFPSet|", "-Dtlc2.tool.ModelChecker.vetoCleanup=true|",
    "-Dtlc2.value.Values.width=20|", "-Dtlc2.value.impl.FcnRcdValue.threshold=2|", "-Dtlc2.value.impl.LazyValue.off=true|", "-Dtlc2.tool.impl.SpecProcessor.aggressiveConstantCaching=true|", "-Dtlc2.output.MP.warning2error=true|", "-Dtlc2.output.StatePrinter.overwrite=1|", "-Dtlc2.tool.impl.ModelConfig.nosymmetry=true|", "-Xmx40m|", "-Xmx100m|",
  };
  record Out(int code, String text, boolean late) {}
  static Out run(String program, String option, boolean on, Path dir, String name) throws Exception {
    Path t = Files.createTempDirectory("options"), o = t.resolve("out"); String[] p = option.split("\\|", -1);
    List<String> c = new ArrayList<>(List.of(program, "-Xmx2g", "-Xss16m", "-Dstla.compile=" + on, "-Dstla.compile.after=5")); if (on) c.addAll(Stream.of(System.getProperty("more", "").split(" ")).filter(x -> !x.isEmpty()).toList());
    if (!p[0].isEmpty()) c.addAll(List.of(p[0].split(" "))); c.addAll(List.of("tlc2.TLC", "-seed", "1", "-noTE", "-metadir", t.resolve("m").toString()));
    if (!p[1].contains("-fp ")) c.addAll(List.of("-fp", "1")); if (!p[1].contains("-workers")) c.addAll(List.of("-workers", "1")); if (!p[1].isEmpty()) c.addAll(List.of(p[1].replace("FILE", t.resolve("file").toString()).split(" "))); c.add(name);
    Process x = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); boolean ok = x.waitFor(LIMIT, TimeUnit.SECONDS); if (!ok) x.destroyForcibly().waitFor();
    StringBuilder s = new StringBuilder(clean(Files.readString(o, StandardCharsets.ISO_8859_1), p[0].contains("Interval") || p[1].contains("-coverage")));
    try (Stream<Path> w = Files.list(t)) { for (Path f : w.filter(y -> y.getFileName().toString().startsWith("file")).sorted().toList()) s.append("\n== ").append(f.getFileName()).append("\n").append(clean(Files.readString(f, StandardCharsets.ISO_8859_1), false)); }
    // What is left in the directory for the states: the names of the files.
    try (Stream<Path> w = Files.walk(t)) { List<Path> l = w.sorted(Comparator.reverseOrder()).toList(); if (ok && !p[0].contains("Interval")) s.append("\n== left: ").append(l.stream().filter(Files::isRegularFile).map(f -> t.relativize(f).toString().replaceAll("\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d(\\.\\d+)?", "TIME")).sorted().collect(Collectors.joining(" "))); for (Path f : l) f.toFile().delete(); }
    return new Out(x.exitValue(), s.toString(), !ok);
  }
  /** `loose`: how often something is said depends on the time. */
  static String clean(String s, boolean loose) {
    Stream<String> l = Arrays.stream(s.split("\n")).filter(x -> !x.startsWith("Progress(") && !x.startsWith("Finished in") && !x.startsWith("Starting...") && !x.startsWith("Running ") && !x.contains("Checkpointing of run") && !x.startsWith("Checkpointing completed"));
    return l.map(x -> x.replaceAll("20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d(\\.\\d+)?", "TIME").replaceAll("\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d(\\.\\d+)?", "TIME").replaceAll("/tmp/[^ )\"]*", "TMP").replaceAll("\\d+h \\d+min|\\d+min \\d+s|\\d+ms|\\d+s at", "T").replaceAll("pid: \\d+", "PID")).collect(Collectors.joining("\n"));
  }
  public static void main(String[] a) throws Exception {
    List<Path> models = new ArrayList<>(); for (int i = 3; i < a.length; i++) try (Stream<Path> w = Files.walk(Path.of(a[i]))) { w.filter(p -> p.toString().endsWith(".cfg") && Files.exists(p.resolveSibling(p.getFileName().toString().replace(".cfg", ".tla")))).sorted().forEach(models::add); }
    int each = Integer.parseInt(a[2]); ExecutorService x = Executors.newFixedThreadPool(Integer.parseInt(a[1])); Path keep = Files.createTempDirectory("differ"); String only = System.getProperty("only", "");
    List<String> names = Arrays.stream(OPTIONS).filter(o -> o.contains(only)).toList(); List<List<Future<String>>> all = new ArrayList<>(); Random r = new Random(Long.getLong("seed", 1));
    for (String o : names) { List<Future<String>> l = new ArrayList<>(); all.add(l); for (int i = 0; i < each; i++) { Path m = models.get(r.nextInt(models.size())); int k = i; l.add(x.submit(() -> {
      String n = m.getFileName().toString().replace(".cfg", ""); Out p = run(a[0], o, false, m.getParent(), n); if (p.late) return "late"; Out q = run(a[0], o, true, m.getParent(), n); if (q.late) return "LATE " + m; if (p.code == q.code && p.text.equals(q.text)) return "same";
      // Does TLC say the same twice?
      Out z = run(a[0], o, false, m.getParent(), n); if (z.code != p.code || !z.text.equals(p.text)) return "varies";
      String f = (names.indexOf(o) + "." + n + "." + k); Files.writeString(keep.resolve(f + ".off"), "exit " + p.code + "\n" + p.text); Files.writeString(keep.resolve(f + ".on"), "exit " + q.code + "\n" + q.text); return "DIFFERENT " + m + ", see " + keep.resolve(f); })); } }
    int bad = 0, same = 0; for (int i = 0; i < names.size(); i++) { Map<String, Integer> c = new TreeMap<>(); List<String> b = new ArrayList<>(); for (Future<String> f : all.get(i)) { String s = f.get(); c.merge(s.split(" ")[0], 1, Integer::sum); if (s.startsWith("DIFF") || s.startsWith("LATE")) b.add(s); } bad += c.getOrDefault("DIFFERENT", 0); same += c.getOrDefault("same", 0); System.out.println(names.get(i) + ": " + c); b.stream().sorted().limit(4).forEach(y -> System.out.println("    " + y)); }
    x.shutdown(); System.out.println(same + " the same, " + bad + " different"); System.exit(bad == 0 ? 0 : 1);
  }
}
