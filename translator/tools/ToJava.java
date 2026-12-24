import java.nio.file.*; import java.util.*; import java.util.regex.*;
/**
 * ToJava OUT FILE...: writes jdk/java/lang/IntelMath.java from the functions of Intel's math library, as they are in Android's libm. The code of
 * each function is straight assembly of about 60 kinds of instructions; each of them becomes one Java statement. What it does not know stops it.
 */
public class ToJava {
  static final class Fn { String name; List<String> code = new ArrayList<>(); LinkedHashMap<String, List<Integer>> data = new LinkedHashMap<>(); }
  static String name(String f) { return f.replaceAll(".*/[a-z]_|\\.S$", ""); }
  static String where; static Fn fn; static Map<String, Integer> at = new HashMap<>();
  static RuntimeException bad(String s) { return new IllegalStateException(where + ": " + s); }

  static Fn read(Path p) throws Exception {
    Fn f = new Fn(); f.name = name(p.toString()); int state = 0; String label = null;
    for (String s : Files.readAllLines(p)) {
      if (s.startsWith("ENTRY(")) { state = 1; continue; } if (s.startsWith("END(")) { state = 2; continue; }
      if (s.contains(".note.GNU-stack")) break;
      if (state == 0) continue;
      String t = s.replaceAll("#.*", "").trim(); if (t.isEmpty()) continue;
      if (state == 1) { if (t.endsWith(":")) { if (!t.contains("tag_value")) f.code.add(t); } else if (!t.startsWith(".")) f.code.add(t.replaceAll("\\s+", " ")); else throw new IllegalStateException(p + ": " + t); continue; }
      if (t.endsWith(":")) { label = t.substring(0, t.length() - 1); f.data.put(label, new ArrayList<>()); continue; }
      String[] w = t.split("\\s+", 2);
      switch (w[0]) {
        case ".long": f.data.get(label).add((int) Long.parseLong(w[1])); break;
        case ".space": { int n = Integer.parseInt(w[1].split(",")[0]); if (n % 4 != 0 || !w[1].contains("0x00")) throw new IllegalStateException(p + ": " + t); for (int i = 0; i < n; i += 4) f.data.get(label).add(0); break; }
        case ".size": { String[] x = w[1].split(","); if (f.data.get(x[0]).size() * 4 != Integer.parseInt(x[1])) throw new IllegalStateException(p + ": size of " + t); break; }
        case ".section": case ".align": case ".type": case ".data": break;
        default: throw new IllegalStateException(p + ": " + t);
      }
    }
    return f;
  }

  // ---------------------------------------------------------------- operands

  /** The number of a general register, and how many bits of it are meant. */
  static final List<String> R64 = List.of("rax", "rcx", "rdx", "rbx", "rsp", "rbp", "rsi", "rdi", "r8", "r9", "r10", "r11"), R32 = List.of("eax", "ecx", "edx", "ebx", "esp", "ebp", "esi", "edi", "r8d", "r9d", "r10d", "r11d"), R16 = List.of("ax", "cx", "dx", "bx");
  static String reg(String o) { String r = o.substring(1); int i = R64.indexOf(r); if (i < 0) i = R32.indexOf(r); if (i < 0) i = R16.indexOf(r); if (i < 0) throw bad("register " + o); return "r" + i; }
  static boolean is(String o, List<String> l) { return o.startsWith("%") && l.contains(o.substring(1)); }
  static boolean xmm(String o) { return o.startsWith("%xmm"); }
  static String x(String o) { return "x" + o.substring(4); }
  static boolean imm(String o) { return o.startsWith("$"); }
  static long number(String o) { String s = o.substring(1); return s.startsWith("0x") ? Long.parseUnsignedLong(s.substring(2), 16) : Long.parseLong(s); }
  /** The place of a word: in the table of the function, or on its stack. A register that points into the table has the place in it. */
  static final Pattern MEM = Pattern.compile("(-?\\d+)?\\+?([A-Za-z_][A-Za-z0-9_]*)?\\((%\\w+)(?:,(%\\w+)(?:,(\\d+))?)?\\)");
  static String place(String o) { Matcher m = MEM.matcher(o); if (!m.matches()) throw bad("operand " + o); int k = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
    if (m.group(3).equals("%rip")) { Integer b = at.get(m.group(2)); if (b == null) throw bad("table " + o); return "" + (b + k); }
    if (m.group(2) != null) throw bad("operand " + o);
    String s = "(int) " + reg(m.group(3)); if (m.group(4) != null) s += " + (int) " + reg(m.group(4)) + (m.group(5) != null ? " * " + m.group(5) : ""); return s + (k == 0 ? "" : k > 0 ? " + " + k : " - " + -k); }
  static boolean stack(String o) { return o.endsWith("(%rsp)"); }
  static int slot(String o) { String s = o.substring(0, o.indexOf('(')); return (s.isEmpty() ? 0 : Integer.parseInt(s)) + depth; }
  static int depth; static final TreeSet<Integer> slots = new TreeSet<>();
  static String slot8(String o) { int k = slot(o); if (k % 8 != 0) throw bad("stack " + o); slots.add(k); return "s" + k; }
  /** Eight bytes from memory. */
  static String load8(String o) { return stack(o) ? slot8(o) : "at(" + place(o) + ")"; }
  static String load4(String o) { if (!stack(o)) return "word(" + place(o) + ")"; int k = slot(o); slots.add(k & ~7); return (k & 7) == 0 ? "(int) s" + k : "(int) (s" + (k & ~7) + " >>> 32)"; }
  /** 32 bits as a Java int. */
  static String v4(String o) { return imm(o) ? "" + (int) number(o) : o.startsWith("%") ? "(int) " + reg(o) : load4(o); }
  static String v8(String o) { return imm(o) ? number(o) + "L" : o.startsWith("%") ? reg(o) : load8(o); }
  /** The lower half of a vector operand as a double. */
  static String d(String o) { return xmm(o) ? "d(" + x(o) + "l)" : "d(" + load8(o) + ")"; }
  static String lo(String o) { return xmm(o) ? x(o) + "l" : load8(o); }
  static String hi(String o) { if (xmm(o)) return x(o) + "h"; if (stack(o)) throw bad("16 bytes of the stack"); String p = place(o); return p.matches("\\d+") ? "at(" + (Integer.parseInt(p) + 8) + ")" : "at(" + p + " + 8)"; }

  // ---------------------------------------------------------------- instructions

  static StringBuilder out;
  static void line(String s) { out.append("        ").append(s).append('\n'); }
  static int set4(String o, String v) { line(reg(o) + " = " + v + " & M;"); return 0; }
  static final Map<String, String> JUMP = new HashMap<>(Map.ofEntries(Map.entry("je", "z"), Map.entry("jne", "!z"), Map.entry("ja", "!c && !z"), Map.entry("jae", "!c"), Map.entry("jnb", "!c"), Map.entry("jb", "c"), Map.entry("jbe", "c || z"), Map.entry("jl", "s != o"), Map.entry("jge", "s == o"), Map.entry("jg", "!z && s == o"), Map.entry("jle", "z || s != o")));

  static void ins(String t) {
    int k = t.indexOf(' '); String op = k < 0 ? t : t.substring(0, k); List<String> o = new ArrayList<>(); int deep = 0; StringBuilder b = new StringBuilder();
    for (char c : (k < 0 ? "" : t.substring(k + 1)).toCharArray()) { if (c == '(') deep++; if (c == ')') deep--; if (c == ',' && deep == 0) { o.add(b.toString().trim()); b.setLength(0); } else b.append(c); } if (b.length() > 0) o.add(b.toString().trim());
    String a = o.size() > 0 ? o.get(0) : null, z = o.size() > 1 ? o.get(1) : null, y = o.size() > 2 ? o.get(2) : null;
    switch (op) {
      // doubles in the lower half, or in both
      case "addsd": line(x(z) + "l = b(" + d(z) + " + " + d(a) + ");"); return;
      case "subsd": line(x(z) + "l = b(" + d(z) + " - " + d(a) + ");"); return;
      case "mulsd": line(x(z) + "l = b(" + d(z) + " * " + d(a) + ");"); return;
      case "divsd": line(x(z) + "l = b(" + d(z) + " / " + d(a) + ");"); return;
      case "addpd": case "subpd": case "mulpd": { String c = op.equals("addpd") ? " + " : op.equals("subpd") ? " - " : " * "; if (a.equals(z)) { line(x(z) + "l = b(" + d(z) + c + d(z) + "); " + x(z) + "h = b(d(" + x(z) + "h)" + c + "d(" + x(z) + "h));"); return; } line(x(z) + "l = b(" + d(z) + c + d(a) + "); " + x(z) + "h = b(d(" + x(z) + "h)" + c + "d(" + hi(a) + "));"); return; }
      case "mulss": line(x(z) + "l = " + x(z) + "l & ~M | Float.floatToRawIntBits(Float.intBitsToFloat((int) " + x(z) + "l) * Float.intBitsToFloat((int) " + lo(a) + ")) & M;"); return;
      case "rcpps": if (!a.equals(z)) throw bad(t); line(x(z) + "l = reciprocal(" + x(z) + "l); " + x(z) + "h = 0;"); return;
      case "andpd": case "pand": logic(z, a, "&"); return;
      case "orpd": case "orps": logic(z, a, "|"); return;
      case "xorpd": case "pxor": if (a.equals(z)) line(x(z) + "l = 0; " + x(z) + "h = 0;"); else logic(z, a, "^"); return;
      // whole numbers in vectors
      case "paddq": line(x(z) + "l += " + lo(a) + "; " + x(z) + "h += " + hi(a) + ";"); return;
      case "paddd": line(x(z) + "l = add(" + x(z) + "l, " + lo(a) + "); " + x(z) + "h = add(" + x(z) + "h, " + hi(a) + ");"); return;
      case "psubd": line(x(z) + "l = sub(" + x(z) + "l, " + lo(a) + "); " + x(z) + "h = sub(" + x(z) + "h, " + hi(a) + ");"); return;
      case "psllq": if (imm(a)) line(x(z) + "l <<= " + number(a) + "; " + x(z) + "h <<= " + number(a) + ";"); else line("n = " + x(a) + "l; " + x(z) + "l = n >>> 6 != 0 ? 0 : " + x(z) + "l << (int) n; " + x(z) + "h = n >>> 6 != 0 ? 0 : " + x(z) + "h << (int) n;"); return;
      case "psrlq": if (!imm(a)) throw bad(t); line(x(z) + "l >>>= " + number(a) + "; " + x(z) + "h >>>= " + number(a) + ";"); return;
      case "psrld": { long n = number(a); line(x(z) + "l = " + x(z) + "l >>> " + n + " & " + mask(32 - (int) n) + "; " + x(z) + "h = " + x(z) + "h >>> " + n + " & " + mask(32 - (int) n) + ";"); return; }
      case "psrad": { if (number(a) != 31) throw bad(t); line(x(z) + "l = signs(" + x(z) + "l); " + x(z) + "h = signs(" + x(z) + "h);"); return; }
      case "pshufd": { int n = (int) number(a); line("n = " + pair(z, n & 3, n >> 2 & 3) + "; " + x(y) + "h = " + pair(z, n >> 4 & 3, n >> 6 & 3) + "; " + x(y) + "l = n;"); return; }
      case "unpcklpd": line(x(z) + "h = " + lo(a) + ";"); return;
      case "unpckhpd": line(x(z) + "l = " + x(z) + "h; " + x(z) + "h = " + hi(a) + ";"); return;
      case "movddup": line(x(z) + "h = " + lo(a) + "; " + x(z) + "l = " + x(z) + "h;"); return;
      case "pextrw": { int n = (int) number(a); if (n > 3) throw bad(t); line(reg(y) + " = " + x(z) + "l >>> " + n * 16 + " & 0xffffL;"); return; }
      case "pinsrw": { int n = (int) number(a); if (n > 3) throw bad(t); line(x(y) + "l = " + x(y) + "l & ~(0xffffL << " + n * 16 + ") | (" + reg(z) + " & 0xffffL) << " + n * 16 + ";"); return; }
      // moves
      case "movapd": case "movdqa": if (!xmm(z)) throw bad(t); line(x(z) + "l = " + lo(a) + "; " + x(z) + "h = " + hi(a) + ";"); return;
      case "movsd": if (xmm(z)) { if (xmm(a)) line(x(z) + "l = " + x(a) + "l;"); else line(x(z) + "l = " + lo(a) + "; " + x(z) + "h = 0;"); } else line(slot8(z) + " = " + x(a) + "l;"); return;
      case "movq":
        if (xmm(z)) { line(x(z) + "l = " + (xmm(a) ? x(a) + "l" : v8(a)) + "; " + x(z) + "h = 0;"); return; }
        if (z.startsWith("%")) { if (xmm(a)) line(reg(z) + " = " + x(a) + "l;"); else line(reg(z) + " = " + v8(a) + ";"); return; }
        if (xmm(a)) { line(slot8(z) + " = " + x(a) + "l;"); return; } throw bad(t);
      case "movd":
        if (xmm(z)) { boolean q = is(a, R64); line(x(z) + "l = " + reg(a) + (q ? "" : " & M") + "; " + x(z) + "h = 0;"); return; }
        if (is(z, R64)) line(reg(z) + " = " + x(a) + "l;"); else line(reg(z) + " = " + x(a) + "l & M;"); return;
      case "movl": if (z.startsWith("%")) { if (imm(a)) line(reg(z) + " = " + (number(a) & 0xffffffffL) + "L;"); else line(reg(z) + " = " + v4(a) + " & M;"); return; }
        if (!imm(a) || !stack(z)) throw bad(t); { int s = slot(z); slots.add(s & ~7); if ((s & 7) != 0) throw bad(t); line("s" + s + " = s" + s + " & ~M | " + number(a) + "L;"); return; }
      case "movw": { int s = slot(a); slots.add(s & ~7); if ((s & 1) != 0) throw bad(t); line(reg(z) + " = " + reg(z) + " & ~0xffffL | s" + (s & ~7) + " >>> " + (s & 7) * 8 + " & 0xffffL;"); return; }
      case "lea": { Matcher m = MEM.matcher(a); if (!m.matches()) throw bad(t); if (!m.group(3).equals("%rip")) throw bad(t); line(reg(z) + " = " + place(a) + ";"); return; }
      case "pushq": if (!a.equals("%rbx")) throw bad(t); depth -= 8; line("kept = r3;"); return;
      case "popq": if (!a.equals("%rbx")) throw bad(t); depth += 8; line("r3 = kept;"); return;
      // conversions
      case "cvtsi2sd": line(x(z) + "l = b((double) (int) " + reg(a) + ");"); return;
      case "cvtsi2sdq": line(x(z) + "l = b((double) " + reg(a) + ");"); return;
      case "cvttsd2si": if (is(z, R64)) line(reg(z) + " = whole(" + d(a) + ");"); else line(reg(z) + " = int32(" + d(a) + ") & M;"); return;
      case "cvttpd2dq": line(x(z) + "l = int32(" + d(a) + ") & M | (long) int32(d(" + hi(a) + ")) << 32; " + x(z) + "h = 0;"); return;
      case "cvtdq2pd": line("n = " + lo(a) + "; " + x(z) + "l = b((double) (int) n); " + x(z) + "h = b((double) (int) (n >>> 32));"); return;
      // whole numbers, 32 bits; the flags: z zero, s sign, c carry, o overflow
      case "addl": line("i = " + v4(z) + "; j = " + v4(a) + "; k = i + j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(k, i) < 0; o = ((i ^ k) & (j ^ k)) < 0; " + reg(z) + " = k & M;"); return;
      case "subl": case "cmpl": line("i = " + v4(z) + "; j = " + v4(a) + "; k = i - j; z = k == 0; s = k < 0; c = Integer.compareUnsigned(i, j) < 0; o = ((i ^ j) & (i ^ k)) < 0;" + (op.equals("subl") ? " " + reg(z) + " = k & M;" : "")); return;
      case "andl": case "orl": case "xorl": case "testl": { String c = op.equals("orl") ? "|" : op.equals("xorl") ? "^" : "&"; line("k = " + v4(z) + " " + c + " " + v4(a) + "; z = k == 0; s = k < 0; c = false; o = false;" + (op.equals("testl") ? "" : " " + reg(z) + " = k & M;")); return; }
      case "negl": line("k = -(int) " + reg(a) + "; z = k == 0; s = k < 0; c = k != 0; o = k == Integer.MIN_VALUE; " + reg(a) + " = k & M;"); return;
      case "notl": line(reg(a) + " = ~" + reg(a) + " & M;"); return;
      // A shift by 0 leaves the flags alone, and nobody reads c and o after one.
      case "shll": case "shrl": case "sarl": { if (z == null) throw bad(t); String c = op.equals("shll") ? "<<" : op.equals("shrl") ? ">>>" : ">>"; if (imm(a)) line("k = (int) " + reg(z) + " " + c + " " + number(a) + "; z = k == 0; s = k < 0; " + reg(z) + " = k & M;"); else line("j = (int) r1 & 31; k = (int) " + reg(z) + " " + c + " j; if (j != 0) { z = k == 0; s = k < 0; } " + reg(z) + " = k & M;"); return; }
      case "bsr": if (is(z, R64)) line("if (" + reg(a) + " == 0) z = true; else { z = false; " + reg(z) + " = 63 - Long.numberOfLeadingZeros(" + reg(a) + "); }"); else line("j = (int) " + reg(a) + "; if (j == 0) z = true; else { z = false; " + reg(z) + " = 31 - Integer.numberOfLeadingZeros(j); }"); return;
      case "andw": { int n = (int) number(a) & 0xffff; line("k = (int) " + reg(z) + " & " + n + "; z = k == 0; s = (k & 0x8000) != 0; c = false; o = false; " + reg(z) + " = " + reg(z) + " & ~0xffffL | k;"); return; }
      case "cmpw": { int n = (int) number(a) & 0xffff; line("i = (int) " + reg(z) + " & 0xffff; j = " + n + "; k = (short) (i - j); z = k == 0; s = k < 0; c = i < j; o = (short) i - (short) j != k;"); return; }
      // 64 bits
      case "addq": if (z.equals("%rsp")) { depth += (int) number(a); return; } line("m = " + reg(z) + "; n = " + v8(a) + "; q = m + n; z = q == 0; s = q < 0; c = Long.compareUnsigned(q, m) < 0; o = ((m ^ q) & (n ^ q)) < 0; " + reg(z) + " = q;"); return;
      case "subq": case "cmpq": if (z.equals("%rsp")) { depth -= (int) number(a); return; } line("m = " + reg(z) + "; n = " + v8(a) + "; q = m - n; z = q == 0; s = q < 0; c = Long.compareUnsigned(m, n) < 0; o = ((m ^ n) & (m ^ q)) < 0;" + (op.equals("subq") ? " " + reg(z) + " = q;" : "")); return;
      case "sbbq": line("m = " + reg(z) + "; n = " + v8(a) + "; q = m - n - (c ? 1 : 0); z = q == 0; s = q < 0; o = ((m ^ n) & (m ^ q)) < 0; c = c ? Long.compareUnsigned(m, n) <= 0 : Long.compareUnsigned(m, n) < 0; " + reg(z) + " = q;"); return;
      case "andq": case "orq": line("q = " + reg(z) + (op.equals("andq") ? " & " : " | ") + v8(a) + "; z = q == 0; s = q < 0; c = false; o = false; " + reg(z) + " = q;"); return;
      case "shlq": case "shrq": { String c = op.equals("shlq") ? "<<" : ">>>"; if (imm(a)) line("q = " + reg(z) + " " + c + " " + number(a) + "; z = q == 0; s = q < 0; " + reg(z) + " = q;"); else line("j = (int) r1 & 63; q = " + reg(z) + " " + c + " j; if (j != 0) { z = q == 0; s = q < 0; } " + reg(z) + " = q;"); return; }
      case "imulq": line(reg(z) + " *= " + v8(a) + ";"); return;
      default: throw bad("instruction " + t);
    }
  }
  static String mask(int n) { return "0x" + Long.toHexString((1L << n) - 1 << 32 | (1L << n) - 1) + "L"; }
  static void logic(String z, String a, String c) { line(x(z) + "l " + c + "= " + lo(a) + "; " + x(z) + "h " + c + "= " + hi(a) + ";"); }
  static String quarter(String r, int i) { return i == 0 ? x(r) + "l & M" : i == 1 ? x(r) + "l >>> 32" : i == 2 ? x(r) + "h & M" : x(r) + "h >>> 32"; }
  static String pair(String r, int i, int j) { return "(" + quarter(r, i) + ") | (" + quarter(r, j) + ") << 32"; }

  // ---------------------------------------------------------------- functions

  /**
   * One function of Java for each: the pieces between two labels are the cases of a loop. The registers and flags are its variables, so
   * nothing of them stays behind.
   */
  static String method(Fn f) {
    fn = f; depth = 0; slots.clear(); out = new StringBuilder(); LinkedHashMap<String, Integer> to = new LinkedHashMap<>(); int k = 0; boolean fresh = true; List<List<String>> parts = new ArrayList<>(); parts.add(new ArrayList<>());
    for (String s : f.code) { if (s.endsWith(":")) { if (!parts.get(k).isEmpty()) { parts.add(new ArrayList<>()); k++; } to.put(s.substring(0, s.length() - 1), k); continue; } parts.get(k).add(s); if (s.startsWith("j") || s.equals("ret")) { if (!s.startsWith("jmp") && !s.equals("ret")) continue; parts.add(new ArrayList<>()); k++; } }
    // Follows the jumps from the first piece on. However a piece is reached, the stack must be equally deep there.
    Map<Integer, Integer> deep = new HashMap<>(); TreeMap<Integer, String> text = new TreeMap<>(); ArrayDeque<Integer> open = new ArrayDeque<>(); deep.put(0, 0); open.add(0);
    while (!open.isEmpty()) {
      int i = open.poll(); if (i >= parts.size() || parts.get(i).isEmpty()) throw new IllegalStateException(f.name + ": piece " + i + " is empty");
      depth = deep.get(i); out = new StringBuilder(); boolean on = true;
      for (String s : parts.get(i)) {
        where = f.name + ", " + s; String[] w = s.split(" ");
        if (!on) throw bad("nothing goes there");
        if (s.equals("ret")) { if (depth != 0) throw bad("depth " + depth); line("return d(x0l);"); on = false; continue; }
        if (w[0].startsWith("j")) {
          Integer t = to.get(w[1]); if (t == null || !w[0].equals("jmp") && !JUMP.containsKey(w[0])) throw bad("jump"); reach(t, deep, open);
          if (w[0].equals("jmp")) { line("p = " + t + "; continue;"); on = false; } else line("if (" + JUMP.get(w[0]) + ") { p = " + t + "; continue; }");
          continue;
        }
        ins(s);
      }
      if (on) reach(i + 1, deep, open);
      text.put(i, out.toString());
    }
    for (int i = 0; i < parts.size(); i++) if (!text.containsKey(i) && !parts.get(i).isEmpty()) throw new IllegalStateException(f.name + ": nothing goes to piece " + i + ", " + parts.get(i));
    out = new StringBuilder(); text.forEach((i, t) -> out.append("      case ").append(i).append(":\n").append(t));
    String body = out.toString(); StringBuilder h = new StringBuilder(), vars = new StringBuilder();
    for (int i = 0; i < 12; i++) if (body.contains("r" + i + " ") || body.contains("r" + i + ";") || body.contains("r" + i + ")")) vars.append(vars.length() == 0 ? "" : ", ").append("r" + i + " = 0");
    for (int i = 0; i < 8; i++) if (body.contains("x" + i)) vars.append(", x" + i + "l = ").append(i == 0 ? "b(x)" : i == 1 && f.name.equals("pow") ? "b(y)" : "0").append(", x" + i + "h = 0");
    for (int i : slots) vars.append(", s" + i + " = 0"); if (body.contains("kept")) vars.append(", kept = 0");
    vars.append(", m, n, q");
    h.append("  static double ").append(f.name).append(f.name.equals("pow") ? "(double x, double y) {\n" : "(double x) {\n").append("    long ").append(vars.toString().replace("s-", "t")).append(";\n    int i, j, k, p = 0;\n    boolean z = false, s = false, c = false, o = false;\n    while (true) switch (p) {\n");
    h.append(body.replace("s-", "t")).append("      default: throw new IllegalStateException();\n    }\n  }\n");
    return h.toString();
  }

  static void reach(int t, Map<Integer, Integer> deep, ArrayDeque<Integer> open) { Integer old = deep.putIfAbsent(t, depth); if (old == null) open.add(t); else if (old != depth) throw bad("depth " + depth + " and " + old); }

  public static void main(String[] a) throws Exception {
    // Where the exponents of y and of log2(x) add up to this, x to the power of y can still be a number: the file gives up one step too early.
    // Java does not. What is really too large or too small is found by the code that follows.
    List<Fn> all = new ArrayList<>(); List<Integer> words = new ArrayList<>(); String license = null;
    for (int i = 1; i < a.length; i++) { Fn one = read(Path.of(a[i])); if (one.name.equals("pow")) { int k = one.code.indexOf("cmpl $736, %eax"); if (k < 0 || !one.code.get(k + 1).startsWith("jae ")) throw new IllegalStateException("pow has changed"); one.code.set(k, "cmpl $752, %eax"); } all.add(one); String s = Files.readString(Path.of(a[i])); String l = s.substring(s.indexOf("/*"), s.indexOf("*/") + 2); if (license == null) license = l; else if (!license.equals(l)) throw new IllegalStateException("another license in " + a[i]); }
    StringBuilder t = new StringBuilder(), b = new StringBuilder();
    t.append(license).append("\npackage java.lang;\n\n/**\n * exp, log, log10, pow, sin, cos and tan of {@link Math} on x86-64: the code of Intel's math library, which Java uses there, too. Their results can\n * differ from those of {@link StrictMath} in the last bit. Written by translator/tools/ToJava.java from the files of Android's libm (libm/x86_64 in\n * platform/bionic, android-7.0.0_r1), one statement for each instruction: r are the registers for whole numbers, x the vectors in two halves, s the\n * places on the stack, z, s, c and o the flags.\n */\nfinal class IntelMath {\n");
    for (Fn f : all) {
      at.clear(); for (Map.Entry<String, List<Integer>> e : f.data.entrySet()) { while (words.size() % 4 != 0) words.add(0); at.put(e.getKey(), words.size() * 4); words.addAll(e.getValue()); }
      b.append('\n').append(method(f));
    }
    t.append("  private static final long M = 0xffffffffL;\n  private static double d(long u) { return Double.longBitsToDouble(u); }\n  private static long b(double x) { return Double.doubleToRawLongBits(x); }\n");
    t.append("  /** 32 and 64 bits of the tables, at a place that is counted in bytes. */\n  private static int word(int at) { return T[at >> 2]; }\n  private static long at(int at) { return T[at >> 2] & M | (long) T[(at >> 2) + 1] << 32; }\n");
    t.append("  private static long add(long a, long b) { return a + b & M | (a >>> 32) + (b >>> 32) << 32; }\n  private static long sub(long a, long b) { return a - b & M | (a >>> 32) - (b >>> 32) << 32; }\n  private static long signs(long a) { return (int) a >> 31 & M | (long) ((int) (a >>> 32) >> 31) << 32; }\n");
    t.append("  /** The whole part, or the lowest number if there is none. */\n  private static int int32(double x) { return x > -2147483649.0 && x < 2147483648.0 ? (int) x : Integer.MIN_VALUE; }\n  private static long whole(double x) { return x >= -9223372036854775808.0 && x < 9223372036854775808.0 ? (long) x : Long.MIN_VALUE; }\n");
    t.append("  /** 1 / x as rcpps says it, with about 12 bits. Only the lower half matters. The bits depend on the processor, and so do some results, in Java too. */\n  private static long reciprocal(long x) { return Math.reciprocal((int) x) & M; }\n");
    t.append(b);
    t.append("\n  /** The tables of all functions, one after the other. */\n  private static final int[] T = numbers(\n");
    StringBuilder hex = new StringBuilder(); for (int w : words) for (int i = 0; i < 4; i++) hex.append(String.format("%02x", w >>> 8 * i & 255));
    for (int i = 0; i < hex.length(); i += 160) t.append("      \"").append(hex, i, Math.min(i + 160, hex.length())).append(i + 160 < hex.length() ? "\" +\n" : "\");\n");
    t.append("  /** Bytes, the lowest one of each word first. */\n  private static int[] numbers(String s) {\n    int[] t = new int[s.length() / 8];\n    for (int i = 0; i < s.length(); i++) t[i >> 3] |= Character.digit(s.charAt(i), 16) << ((i & 6) << 2 | (i & 1 ^ 1) << 2);\n    return t;\n  }\n}\n");
    Files.writeString(Path.of(a[0]), t.toString().replaceAll("(?m)[ \t]+$", ""));
    System.out.println(all.size() + " functions, " + words.size() + " words of tables");
  }
}
