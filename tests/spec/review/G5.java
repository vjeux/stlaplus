import java.nio.file.*; import java.util.*;
/** Models of the other generators that end in the middle: an invariant, an implied action, an assertion or an evaluation that fails, a deadlock, TLCSet("exit"). */
public class G5 { static void run(String base, String[] a) throws Exception { Class.forName(base).getMethod("main", String[].class).invoke(null, (Object) a); Random r = new Random(Long.parseLong(a[1]) * 97 + base.hashCode()); Path d = Path.of(a[0]);
  for (int i = 0; i < Integer.parseInt(a[2]); i++) { Path f = d.resolve("G" + i + ".tla"), g = d.resolve("G" + i + ".cfg"), h = d.resolve("G" + i + ".args"); String s = Files.readString(f), c = Files.readString(g); StringBuilder o = new StringBuilder(), x = new StringBuilder(); int k = 4 + r.nextInt(32); String two = s.contains("v1") ? "v1" : s.contains("VARIABLES n, v0") ? "v0" : "v";
    for (int j = 1 + r.nextInt(2); j > 0; j--) { String e = "E" + j; switch (r.nextInt(11)) {
      case 0: case 1: c = c.replace("CHECK_DEADLOCK FALSE\n", ""); if (r.nextInt(2) == 0) { o.append(e + " == n # " + k + " \\/ TRUE\n"); x.append("INVARIANT " + e + "\n"); } break;
      case 2: o.append(e + " == n # " + k + "\n"); x.append("INVARIANT " + e + "\n"); break;
      case 3: o.append(e + " == n < " + k + " \\/ TLCGet(\"level\") % 5 # 0\n"); x.append("INVARIANT " + e + "\n"); break;
      case 4: o.append(e + " == n < " + k + " \\/ Assert(n % " + (2 + r.nextInt(5)) + " # 1, <<\"no\", n, " + two + ">>)\n"); x.append(r.nextInt(3) > 0 ? "INVARIANT " + e + "\n" : "CONSTRAINT " + e + "\n"); break;
      case 5: o.append(e + " == [][n' # " + k + "]_n\n"); x.append("PROPERTY " + e + "\n"); break;
      case 6: o.append(e + " == [][n < " + k + " \\/ " + two + "' = " + two + "]_<<n, " + two + ">>\n"); x.append("PROPERTY " + e + "\n"); break;
      case 7: o.append(e + " == n' < " + k + " \\/ Assert(n % 3 # 1, \"acon\")\n"); x.append("ACTION_CONSTRAINT " + e + "\n"); break;
      case 8: o.append(e + " == n # " + k + " \\/ <<1, 2, 3>>[n] = 1\n"); x.append(r.nextInt(3) > 0 ? "INVARIANT " + e + "\n" : "CONSTRAINT " + e + "\n"); break;
      case 9: o.append(e + " == n # " + k + " \\/ TLCSet(\"exit\", TRUE)\n"); x.append("INVARIANT " + e + "\n"); break;
      default: o.append(e + " == " + two + " = " + two + " /\\ (n < " + k + " \\/ TLCGet(\"distinct\") % 7 # 3)\n"); x.append("INVARIANT " + e + "\n"); } }
    int at = s.lastIndexOf("===="); Files.writeString(f, s.substring(0, at) + o + s.substring(at)); Files.writeString(g, c + x); if (r.nextInt(4) == 0) Files.writeString(h, (Files.exists(h) ? Files.readString(h).trim() + " " : "") + (Files.exists(h) && Files.readString(h).contains("-continue") ? "" : "-continue")); else if (r.nextInt(3) > 0 && Files.exists(h) && Files.readString(h).trim().equals("-continue")) Files.delete(h); } } }
class E1 { public static void main(String[] a) throws Exception { G5.run("G", a); } }
class E2 { public static void main(String[] a) throws Exception { G5.run("G2", a); } }
class E3 { public static void main(String[] a) throws Exception { G5.run("G3", a); } }
class E4 { public static void main(String[] a) throws Exception { G5.run("G4", a); } }
