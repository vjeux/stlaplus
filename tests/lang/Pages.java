import java.nio.file.*;
import java.util.*;

/**
 * Large pages, by what Linux says about the running program (`AnonHugePages` in `/proc/self/smaps_rollup`): there are some by default and with `-XX:+UseTransparentHugePages`, and none at all with `-XX:-UseTransparentHugePages`. Programs that it starts have the setting that this test has, always.
 *
 * `java Pages test PROGRAM...` starts `PROGRAM... Pages run` with each of them, where PROGRAM is `./stla` with `-cp CLASSES` behind the options. Where the system gives no large pages to anybody, it says so and ends with 2: then nothing was tested.
 */
public class Pages {
  static Object[] kept;
  static String line(Path p, String k) throws Exception { for (String s : Files.readAllLines(p)) if (s.startsWith(k)) return s.substring(k.length()).trim(); return "?"; }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("run")) {
      kept = new Object[256]; for (int i = 0; i < kept.length; i++) { int[] x = new int[65536]; for (int k = 0; k < x.length; k += 512) x[k] = i; kept[i] = x; }
      Process p = new ProcessBuilder("grep", "THP_enabled", "/proc/self/status").redirectErrorStream(true).start(); String child = new String(p.getInputStream().readAllBytes()).replaceAll("\\D", "");
      System.out.println(line(Path.of("/proc/self/smaps_rollup"), "AnonHugePages:").replaceAll("\\D", "") + " " + child); return;
    }
    int bad = 0; long most = 0; List<String> c = Arrays.asList(a).subList(1, a.length); String here = line(Path.of("/proc/self/status"), "THP_enabled:");
    for (String o : new String[] {"", "-XX:+UseTransparentHugePages", "-XX:-UseTransparentHugePages"}) {
      List<String> l = new ArrayList<>(c); if (!o.isEmpty()) l.add(1, o); l.addAll(List.of("Pages", "run"));
      Process p = new ProcessBuilder(l).redirectErrorStream(true).start(); String s = new String(p.getInputStream().readAllBytes()).trim(); int e = p.waitFor(); String[] w = s.substring(s.lastIndexOf('\n') + 1).split(" ");
      boolean small = o.contains(":-"); if (e != 0 || w.length != 2 || !w[0].matches("\\d+")) { bad++; System.out.println("WRONG: exit " + e + ": " + s); continue; } long kb = Long.parseLong(w[0]); if (!small) most = Math.max(most, kb);
      boolean child = w[1].equals(here), ok = small ? kb == 0 : kb > 0; if (!child || !ok && (small || most > 0)) bad++; System.out.println((o.isEmpty() ? "no option" : o) + ": " + kb / 1024 + " MB in large pages, a program that it starts has " + (child ? "the same setting as this one" : "ANOTHER setting than this one") + (child && (ok || !small && most == 0) ? "" : "  WRONG"));
    }
    if (most == 0) { System.out.println("this system gives no large pages: nothing was tested"); System.exit(2); } System.out.println(bad == 0 ? "all right" : bad + " wrong"); System.exit(bad == 0 ? 0 : 1);
  }
}
