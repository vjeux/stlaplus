import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.stream.*; import jdk.internal.org.objectweb.asm.*; import jdk.internal.org.objectweb.asm.tree.*;
/**
 * Which parts of the compiler and of the evaluator no model ever comes to. A rule that no model reaches has never been compared with TLC, whatever the lists say.
 *
 * - `Reached marks CLASSES OUT [NAMES]`: writes the classes once more, and those whose name fits the regular expression NAMES with a mark at the beginning of each piece of code that runs as a whole. OUT/marks.txt says for each mark where it is: class, method, line, and what is called first in there, because lines are long here.
 * - Then run models with OUT in place of CLASSES and `-Dreached=FOLDER`. Each run writes a file there, `-Dreached.name=NAME` gives it a name.
 * - `Reached shows OUT FOLDER... [-Dclass=REGEX] [-Dmost=N]`: for each class how many marks were reached, and then the ones that never were.
 * - `Reached who OUT FOLDER MARK...`: which runs came to these marks.
 *
 * It needs Java's own library for classes: `java --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED tests/spec/Reached.java ...`.
 */
public class Reached {
  public static void main(String[] a) throws Exception { switch (a[0]) { case "marks": marks(Path.of(a[1]), Path.of(a[2]), a.length > 3 ? a[3] : "stla/spec/.*|tlc2/tool/impl/.*|tlc2/value/impl/.*"); break; case "shows": shows(a); break; default: who(a); } }

  private static void marks(Path in, Path out, String names) throws Exception {
    List<String> where = new ArrayList<>(); int big = 0; Files.createDirectories(out); List<Path> all; try (Stream<Path> w = Files.walk(in)) { all = w.sorted().toList(); }
    for (Path p : all) {
      Path q = out.resolve(in.relativize(p).toString()); if (Files.isDirectory(p)) { Files.createDirectories(q); continue; } String n = in.relativize(p).toString().replace('\\', '/'); if (!n.endsWith(".class") || !n.substring(0, n.length() - 6).matches(names)) { Files.copy(p, q, StandardCopyOption.REPLACE_EXISTING); continue; }
      ClassNode c = new ClassNode(); new ClassReader(Files.readAllBytes(p)).accept(c, 0); int first = where.size();
      for (MethodNode m : c.methods) mark(c, m, where);
      ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS); try { c.accept(w); Files.write(q, w.toByteArray()); } catch (MethodTooLargeException e) { while (where.size() > first) where.remove(where.size() - 1); big++; Files.copy(p, q, StandardCopyOption.REPLACE_EXISTING); System.out.println("too large, without marks: " + n); }
    }
    Files.write(out.resolve("marks.txt"), where, StandardCharsets.UTF_8); int k = where.size(); Path src = Files.createTempDirectory("reached").resolve("ReachedMarks.java");
    Files.writeString(src, "public final class ReachedMarks { public static final byte[] all = new byte[" + k + "]; static { String d = System.getProperty(\"reached\"); if (d != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { java.util.BitSet b = new java.util.BitSet(); for (int i = 0; i < all.length; i++) if (all[i] != 0) b.set(i); try { java.nio.file.Files.write(java.nio.file.Path.of(d, System.getProperty(\"reached.name\", \"run\") + \"-\" + ProcessHandle.current().pid()), b.toByteArray()); } catch (java.io.IOException e) { } })); } }\n");
    if (javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", out.toString(), src.toString()) != 0) throw new IllegalStateException("javac"); System.out.println(k + " marks" + (big > 0 ? ", " + big + " classes without" : ""));
  }
  private static void mark(ClassNode c, MethodNode m, List<String> where) {
    if (m.instructions.size() == 0 || (m.access & Opcodes.ACC_SYNTHETIC) != 0 && !m.name.startsWith("lambda$") || m.name.equals("<clinit>") && c.name.contains("$")) return; Set<AbstractInsnNode> begins = new LinkedHashSet<>(); Set<LabelNode> to = new HashSet<>(); AbstractInsnNode[] l = m.instructions.toArray(); AbstractInsnNode first = null;
    for (AbstractInsnNode i : l) { if (i instanceof JumpInsnNode) to.add(((JumpInsnNode) i).label); else if (i instanceof TableSwitchInsnNode) { to.addAll(((TableSwitchInsnNode) i).labels); to.add(((TableSwitchInsnNode) i).dflt); } else if (i instanceof LookupSwitchInsnNode) { to.addAll(((LookupSwitchInsnNode) i).labels); to.add(((LookupSwitchInsnNode) i).dflt); } } for (TryCatchBlockNode t : m.tryCatchBlocks) to.add(t.handler);
    boolean next = !m.name.equals("<init>"); int line = 0; Map<AbstractInsnNode, Integer> lines = new HashMap<>(); // in a constructor, the first piece begins before the object is there: that doesn't matter for a mark, but it's always reached with the next one
    for (AbstractInsnNode i : l) { if (i instanceof LineNumberNode) line = ((LineNumberNode) i).line; if (i instanceof LabelNode && to.contains(i)) next = true; if (i.getOpcode() < 0) continue; if (next) { begins.add(i); lines.put(i, line); next = false; } if (i instanceof JumpInsnNode && i.getOpcode() != Opcodes.GOTO) next = true; }
    for (AbstractInsnNode i : begins) {
      StringJoiner s = new StringJoiner(" "); int k = 0; for (AbstractInsnNode j = i; j != null && k < 4; j = j.getNext()) { if (j != i && (begins.contains(j) || j instanceof JumpInsnNode || j instanceof TableSwitchInsnNode || j instanceof LookupSwitchInsnNode)) break; String t = j instanceof MethodInsnNode ? ((MethodInsnNode) j).name + "()" : j instanceof FieldInsnNode ? "." + ((FieldInsnNode) j).name : j instanceof LdcInsnNode ? "\"" + ((LdcInsnNode) j).cst + "\"" : j instanceof TypeInsnNode && j.getOpcode() == Opcodes.NEW ? "new " + ((TypeInsnNode) j).desc : j.getOpcode() == Opcodes.ATHROW ? "throw" : j.getOpcode() >= Opcodes.IRETURN && j.getOpcode() <= Opcodes.RETURN ? "return" : null; if (t != null) { s.add(t.replace('\n', ' ')); k++; } }
      InsnList p = new InsnList(); p.add(new FieldInsnNode(Opcodes.GETSTATIC, "ReachedMarks", "all", "[B")); p.add(new LdcInsnNode(where.size())); p.add(new InsnNode(Opcodes.ICONST_1)); p.add(new InsnNode(Opcodes.BASTORE)); if (i.getOpcode() == Opcodes.NEW) m.instructions.insert(i, p); else m.instructions.insertBefore(i, p); /* the frames name such an instruction by the place in front of it */ where.add(c.name + "\t" + m.name + "\t" + lines.get(i) + "\t" + s);
    }
  }
  private static BitSet all(Path d) throws Exception { BitSet b = new BitSet(); try (Stream<Path> l = Files.list(d)) { for (Path p : l.toList()) b.or(BitSet.valueOf(Files.readAllBytes(p))); } return b; }
  private static void shows(String[] a) throws Exception {
    List<String> w = Files.readAllLines(Path.of(a[1], "marks.txt")); BitSet b = new BitSet(); int runs = 0; for (int i = 2; i < a.length; i++) { b.or(all(Path.of(a[i]))); try (Stream<Path> l = Files.list(Path.of(a[i]))) { runs += l.count(); } } String only = System.getProperty("class", ".*"); int most = Integer.getInteger("most", 0);
    Map<String, int[]> n = new TreeMap<>(); for (int i = 0; i < w.size(); i++) { String c = w.get(i).split("\t")[0].replaceAll("\\$.*", ""); int[] x = n.computeIfAbsent(c, k -> new int[2]); x[0]++; if (b.get(i)) x[1]++; }
    System.out.println(runs + " runs, " + b.cardinality() + " of " + w.size() + " marks reached"); for (Map.Entry<String, int[]> e : n.entrySet()) if (e.getKey().matches(only)) System.out.println(String.format("%5d of %5d  never %4d  %s", e.getValue()[1], e.getValue()[0], e.getValue()[0] - e.getValue()[1], e.getKey()));
    for (int i = 0; i < w.size() && most > 0; i++) { String[] s = w.get(i).split("\t", -1); if (b.get(i) || !s[0].replaceAll("\\$.*", "").matches(only)) continue; most--; System.out.println("never " + i + " " + s[0].replaceAll(".*/", "") + "." + s[1] + ":" + s[2] + " " + s[3]); }
  }
  private static void who(String[] a) throws Exception { int[] k = new int[a.length - 3]; for (int i = 0; i < k.length; i++) k[i] = Integer.parseInt(a[i + 3]); try (Stream<Path> l = Files.list(Path.of(a[2]))) { for (Path p : l.sorted().toList()) { BitSet b = BitSet.valueOf(Files.readAllBytes(p)); for (int x : k) if (b.get(x)) System.out.println(x + " " + p.getFileName()); } } }
}
