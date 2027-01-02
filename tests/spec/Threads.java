import java.io.*;
import java.nio.file.*;

/**
 * Threads DIR: DIR is a copy of this repository, and this changes it so that the thread test `stla.spec.BesideT` is a part of the program that is built there. Then it also runs where there is no Java, on ARM and on Macs, with everything as it is in the tools: the translation, the runtime and the compiler.
 *
 * `git archive HEAD | tar -x -C DIR`, `java tests/spec/Threads.java DIR`, and in DIR the usual steps of README.md: translate, `blood build`. With 8 threads, 10 rounds and 60 seconds:
 * - `./stla -Xmx4g stla.spec.BesideT - 1 10 8 60` has to say "all the same".
 * - `./stla -Xmx4g -Dstla.plant=1 stla.spec.BesideT - 1 0 8 60` has to fail: there others can find a value before its words are written. If it doesn't, this test sees nothing on that machine.
 * - `./stla -Xmx4g -Dstla.plant=2 stla.spec.BesideT - 1 0 8 60`: a value comes into the tables without a release. Only ARM can show that, and it need not: then a run without a mistake only says that nothing has broken, not that the release is needed.
 * - `./stla -Xmx4g -Dstla.plant=3 stla.spec.BesideT - 1 0 8 60` has to fail: there nobody looks for a pair of types once more under its lock, so two workers can give it two numbers. The order in which a pair and its number are written is no such mistake: whoever sees only one of them doesn't find the pair, and looks again under the lock.
 *
 * It also has `tests/lang/Nodes.java`, as `stla.spec.Nodes`: `./stla stla.spec.Nodes 4 60` has to end with 0. For the mistake that belongs to it, `java tests/spec/Threads.java DIR plain` makes another copy, in which no fence stands behind a constructor. Only ARM can show that, and it need
 * not. If that program ends with 1 on a machine, and the right one with 0, the fences are where they have to be.
 *
 * Only the copy has these mistakes. If something in the code isn't as it is expected here, this fails.
 */
public class Threads {
  static Path dir;
  static void put(String file, String... pairs) throws IOException {
    Path p = dir.resolve(file); String s = Files.readString(p);
    for (int i = 0; i < pairs.length; i += 2) { int at = s.indexOf(pairs[i]); if (at < 0 || s.indexOf(pairs[i], at + 1) >= 0) throw new IllegalStateException(file + " doesn't have this once: " + pairs[i]); s = s.replace(pairs[i], pairs[i + 1]); }
    Files.writeString(p, s);
  }
  public static void main(String[] a) throws IOException {
    dir = Path.of(a[0]).toAbsolutePath(); Path from = dir.resolve("tests/spec/stla/spec"), to = Files.createDirectories(dir.resolve("threads/stla/spec")); for (String f : new String[] {"BesideT", "TermsT"}) Files.copy(from.resolve(f + ".java"), to.resolve(f + ".java"), StandardCopyOption.REPLACE_EXISTING);
    // Of `CrowdT` it only needs the answers. The rest of it uses things that the program doesn't have.
    String c = Files.readString(from.resolve("CrowdT.java")), h = "  static long answer(long a, long b) "; int at = c.indexOf(h); if (at < 0) throw new IllegalStateException("CrowdT has no answers"); Files.writeString(to.resolve("CrowdT.java"), "package stla.spec;\npublic final class CrowdT {\n" + c.substring(at, c.indexOf('\n', at)) + "\n}\n");
    put("threads/stla/spec/BesideT.java", "    System.load(a[0]); long seed", "    long seed"); // its code is a part of the program
    put("translator/tools.txt", "--src spec\n", "--src spec\n--src threads\n", "--reflect java.,", "--reflect stla.spec.BesideT!,stla.spec.Nodes!,java.,");
    Files.writeString(to.resolve("Nodes.java"), "package stla.spec;\n\n" + Files.readString(dir.resolve("tests/lang/Nodes.java")));
    if (a.length > 1 && a[1].equals("plain")) put("runtime/native/gates.blood", "pub fn published() { std.sync.fence(std.sync.Ordering.Release) }", "pub fn published() { }");
    put("spec/stla/spec/Machine.java", "static native boolean takes(int[] a, int at, int v);\n", "static native boolean takes(int[] a, int at, int v);\n  @Fx(\"vm\") static native boolean plainly(int[] a, int at, int v);\n  static final int PLANT = Integer.getInteger(\"stla.plant\", 0);\n  static boolean puts(int[] a, int at, int v) { return PLANT == 2 ? plainly(a, at, v) : takes(a, at, v); }\n");
    put("spec/stla/spec/Terms.java", "if (Machine.takes(l, q, f)) break;", "if (Machine.puts(l, q, f)) break;", "|| !Machine.takes(l, q, f))", "|| !Machine.puts(l, q, f))", "long[] p = cells; System.arraycopy(w, 0, p, f + 2, m); p[f + 1] =", "long[] p = cells; if (Machine.PLANT != 1) System.arraycopy(w, 0, p, f + 2, m); p[f + 1] =", "if (base.enters(f, h) != f) extra++; return f;", "if (base.enters(f, h) != f) extra++; if (Machine.PLANT == 1) System.arraycopy(w, 0, p, f + 2, m); return f;", "int x = l.get(k, h); if (x != 0) return x; l.put(k, h, t);", "int x = Machine.PLANT == 3 ? 0 : l.get(k, h); if (x != 0) return x; l.put(k, h, t);");
    String t = "/// The same as `show` for a place that others may want, too. False if it isn't empty.\n";
    put("runtime/sys.blood", t, "/// The same without a release: a mistake on purpose.\n@inline(always) @overflow(wrap) pub fn Machine.plainly(a: IntArr, at: i32, v: i32, vm: VM) -> bool { let m: [std.sync.Atomic<u32>] = vm.mem.view_of(); assert m.len() == WHOLE || WHOLE == 0; let (_, ok) = m[a.r + 2 + at.to_u32()].compare_exchange(0, v.to_u32(), std.sync.Ordering.Relaxed, std.sync.Ordering.Relaxed); ok }\n" + t);
  }
}
