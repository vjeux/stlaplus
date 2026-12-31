package java.lang;

import java.util.*;

/**
 * Whether a class of the user's can write into a value that somebody else has: into the list of a set or of a tuple that its operator got as an argument, say, or into one that it gave back before. TLC keeps such values, in states and as constants, and so do we, but not at the same places: whoever changes one can change another state than in TLC.
 *
 * It may write into lists that the same method has made: `new Value[n]`, `new ValueVec()`, a copy. For everything else the answer is yes, also where only a closer look could tell. The code isn't run, and nothing is loaded.
 *
 * TLC writes into such lists, too: a record and a function sort theirs where they are. If two of them have the same list, sorting one changes the other. That does nothing if the list is in order already, and only a look at the value can tell: so then the answer is `SHARES`, see `tlc2.value.impl.Claims`.
 */
final class Writes {
  private static final String V = "tlc2/value/impl/";
  private static final Set<String> OF_A_LIST = new HashSet<>(Arrays.asList("addElement", "addElement1", "addElementAt", "insertElementAt", "setElementAt", "sort"));
  /** Of the tools: methods that change something for everybody. */
  private static final Set<String> FOR_ALL = new HashSet<>(Arrays.asList("setSource", "setCostModel", "setData", "getData", "init", "initialize", "setValues", "setLoc", "setVariableCount", "setKnown", "setRecorder", "unsubscribeRecorder", "setMode", "setUserDir", "setDefaultResolver", "reset", "addSanyMessagesAsErrors", "addSanySuppressed", "addTlcMessagesAsErrors", "addTlcSuppressed"));
  static final String SHARES = "~it may use a list twice";
  /** Whether it uses a list twice that TLC could sort; whether it makes a `ValueVec` of a list that isn't its own, and whether it changes one in its place. */ private boolean shares, wraps, changes, starts;
  /** Of Java: what a list that is only a view of another one can do to it. */ private static final Set<String> THROUGH = new HashSet<>(Arrays.asList("set", "sort", "replaceAll", "reverse", "shuffle", "swap", "rotate", "fill", "copy"));
  private boolean views, through; private String self;
  private final byte[] b; private final int[] at; private NullFlow f; private String desc; private boolean isStatic;
  private Writes(byte[] file, int[] places) { b = file; at = places; }

  /** `p` is where the class file goes on behind its constants. Null if it writes into nothing but its own lists, else the reason. */
  static String of(byte[] file, int[] places, int p) {
    Writes w = new Writes(file, places); String r = w.all(p); return r != null ? r : w.wraps && w.changes ? "it changes a ValueVec with a list that isn't its own" : w.views && w.through ? "it changes something through Arrays.asList" : w.shares ? SHARES : null;
  }
  private int u2(int p) { return (b[p] & 255) << 8 | b[p + 1] & 255; }
  private int u4(int p) { return u2(p) << 16 | u2(p + 2); }
  private String text(int i) { int p = at[i]; return new String(b, p + 3, u2(p + 1), java.nio.charset.StandardCharsets.UTF_8); }
  private String all(int p) {
    // A reference such as `v::addElement` is only a constant here, and nobody sees what it is called on.
    for (int i = 1; i < at.length; i++) if (at[i] != 0 && b[at[i]] == 15) { int m = at[u2(at[i] + 2)]; int d = at[u2(m + 3)]; String r = method(text(u2(at[u2(m + 1)] + 1)), text(u2(d + 1)), text(u2(d + 3)), 0, 0, true); if (r != null) return r; }
    self = text(u2(at[u2(p + 2)] + 1)); p += 6; p += 2 + 2 * u2(p); for (int k = u2(p), n = 0; n < 2; n++, k = u2(p)) {
      p += 2;
      for (; k > 0; k--) {
        int flags = u2(p); starts = n == 1 && text(u2(p + 2)).equals("<clinit>"); String type = text(u2(p + 4)); int as = u2(p + 6); p += 8;
        for (; as > 0; as--) { if (n == 1 && text(u2(p)).equals("Code")) { String r = code(p + 6, type, (flags & 8) != 0); if (r != null) return r; } p += 6 + u4(p + 2); }
      }
    }
    return null;
  }
  private String code(int p, String type, boolean st) {
    int n = u4(p + 4), h = p + 8 + n; byte[] c = Arrays.copyOfRange(b, p + 8, h); int[] handlers = new int[4 * u2(h)]; for (int i = 0; i < handlers.length; i++) handlers[i] = u2(h + 2 + 2 * i);
    desc = type; isStatic = st; f = new NullFlow(b, at, c, handlers, -1);
    for (int pc = 0; pc < n; pc += f.length(pc)) {
      if (f.from[pc] == null) continue; int op = f.u1(pc);
      if (op == 83) { if (!own(pc, 2, 0)) return "it writes into a list that isn't its own"; }
      else if (op == 179 || op == 181) { String of = f.member(pc)[0]; if (tools(of)) return "it writes into a field of " + of; }
      else if (op >= 182 && op <= 185) { String[] m = f.member(pc); String r = method(m[0], m[1], m[2], pc, op == 184 ? 0 : 1, false); if (r != null) return r; }
    }
    return null;
  }
  /** `self`: 1 if the method has an object. `any`: nobody knows what it is called with. */
  private String method(String of, String name, String type, int pc, int self, boolean any) {
    int args = any ? 0 : NullFlow.sizes(type);
    if (name.equals("<init>") && of.startsWith(V)) return made(of, type, pc, any);
    if (of.equals(V + "ValueVec")) { changes |= OF_A_LIST.contains(name) && !name.startsWith("addElement"); if (OF_A_LIST.contains(name) && (any || !own(pc, args, 0))) return "ValueVec." + name; if (name.equals("copyInto") && (any || !own(pc, 0, 0))) return "ValueVec.copyInto"; return null; }
    if (tools(of)) return FOR_ALL.contains(name) ? of + "." + name : null; if (!of.startsWith("java/")) return null;
    // Of Java: what writes into a list that it gets, or gives back something that writes into it.
    if (of.equals("java/util/Arrays") && (name.equals("sort") || name.equals("parallelSort") || name.equals("fill") || name.equals("setAll") || name.equals("parallelSetAll") || name.equals("parallelPrefix") || name.equals("asList") && !viewed(pc, args, any))) { int d = dims(type, 0); return d > 0 && (any || !own(pc, args - 1, 0)) ? "Arrays." + name : null; }
    through |= THROUGH.contains(name) && (of.equals("java/util/Collections") || of.endsWith("List") || of.endsWith("ListIterator"));
    if (of.equals("java/lang/System") && name.equals("arraycopy")) return any || !own(pc, 2, 0) ? "System.arraycopy" : null;
    if (name.equals("toArray") && type.startsWith("([")) return any || !own(pc, 0, 0) ? "toArray" : null;
    if (of.startsWith("java/lang/reflect/") || of.startsWith("java/util/concurrent/atomic/AtomicReferenceFieldUpdater")) return of; return null;
  }
  /** `Arrays.asList` of a list that isn't its own: whoever only reads it, or copies it at once, does no harm. */
  private boolean viewed(int pc, int args, boolean any) {
    if (any) return false; if (own(pc, args - 1, 0)) return true; int q = pc + 3, op = q < f.code.length ? f.u1(q) : 0; if (op >= 182 && op <= 185) { String[] m = f.member(q); if (m[1].equals("<init>") && m[0].startsWith("java/util/") || m[1].equals("copyOf") || m[1].equals("stream") || m[1].equals("contains") || m[1].equals("indexOf") || m[1].equals("size") || m[1].equals("isEmpty")) return true; }
    views = true; return true;
  }
  /** A new value of TLC's: which lists it gets. */
  private String made(String of, String type, int pc, boolean any) {
    boolean sorts = of.equals(V + "RecordValue") || of.equals(V + "FcnRcdValue"), now = of.equals(V + "SetOfRcdsValue"), vec = of.equals(V + "ValueVec"); if (type.endsWith("Z)V") && !of.equals(V + "BoolValue")) { int s = any ? -1 : f.source(pc, 0); if (s < 0 || f.u1(s) != 3) return "a list that it may call sorted"; } // only the word `false` counts, which is iconst_0
    if (!sorts && !now && !vec) return null;
    int left = any ? 0 : NullFlow.sizes(type); for (int k = 1; type.charAt(k) != ')'; ) {
      int e = end(type, k); left -= any ? 0 : NullFlow.size(type.charAt(k)); if (type.charAt(k) == '[') {
        if (vec) wraps |= any || !own(pc, left, 0); else if (any || !fresh(pc, left)) { if (now) return "it writes into a list that isn't its own"; shares = true; }
      } k = e;
    }
    return null;
  }
  /** Whether that list is its own, and goes nowhere else: neither into another value, nor into this one again when the method comes back here in a loop. */
  private boolean fresh(int pc, int above) {
    if (!own(pc, above, 0)) return false; int s = f.source(pc, above); while (f.u1(s) == 192) s = f.source(s, 0); if (s < 0) return false; int i = name(s); if (i < 0) return f.u1(s) != 178 && f.u1(s) != 180;
    int uses = 0, first = Integer.MAX_VALUE; for (int q = 0; q < f.code.length; q += f.length(q)) {
      if (f.from[q] == null) continue; int op = f.u1(q); if (written(q) == i) first = Math.min(first, q); if (op != 183) continue; String[] m = f.member(q); if (!m[1].equals("<init>") || !(m[0].equals(V + "RecordValue") || m[0].equals(V + "FcnRcdValue") || m[0].equals(V + "SetOfRcdsValue"))) continue;
      int left = NullFlow.sizes(m[2]); for (int k = 1; m[2].charAt(k) != ')'; ) { left -= NullFlow.size(m[2].charAt(k)); if (m[2].charAt(k) == '[') { int x = f.source(q, left); while (x >= 0 && f.u1(x) == 192) x = f.source(x, 0); if (x < 0 || name(x) == i) uses++; } k = end(m[2], k); }
    }
    if (uses != 1) return false; for (int q = pc; q < f.code.length; q += f.length(q)) { int op = f.u1(q), to = op >= 153 && op <= 167 || op == 198 || op == 199 ? q + f.s2(q + 1) : op == 200 ? q + (f.u2(q + 1) << 16 | f.u2(q + 3)) : Integer.MAX_VALUE; if (to <= pc && to > first) return false; }
    return true;
  }
  /** The name that an instruction reads a list from, or that it writes one to; -1 if it does something else. */
  private int name(int s) { int op = f.u1(s); return op == 25 ? f.u1(s + 1) : op >= 42 && op <= 45 ? op - 42 : op == 196 && f.u1(s + 1) == 25 ? f.u2(s + 2) : -1; }
  private int written(int s) { int op = f.u1(s); return op == 58 ? f.u1(s + 1) : op >= 75 && op <= 78 ? op - 75 : op == 196 && f.u1(s + 1) == 58 ? f.u2(s + 2) : -1; }
  /** Whether the first parameter is a list of objects. */
  private static int dims(String type, int i) { return type.startsWith("([L") || type.startsWith("([[") ? 1 : 0; }

  /** Whether the list so many places from the top of the stack is one that this method has made, or one that can't have a value in it. */
  private boolean own(int pc, int above, int depth) { int s = f.source(pc, above); return s >= 0 && depth < 8 && made(s, depth); }
  private boolean made(int s, int depth) {
    int op = f.u1(s); if (op == 189 || op == 197 || op == 1 || op == 188) return true; if (op == 187) return true; // new lists, null, and `new ValueVec`
    if (op == 192) return own(s, 0, depth + 1);
    int i = name(s); if (i >= 0) return local(i, depth);
    if (op == 178 || op == 180) return !values(f.member(s)[2]) || op == 178 && starts && f.member(s)[0].equals(self); if (op == 50) return own(s, 1, depth + 1); // a list in a list of its own
    if (op >= 182 && op <= 185) {
      String[] m = f.member(s); String gives = m[2].substring(m[2].indexOf(')') + 1); if (!values(gives)) return true;
      if (m[1].equals("clone") && m[0].startsWith("[")) return true; if (m[0].startsWith("java/")) return m[1].equals("toArray") || m[0].equals("java/util/Arrays") && m[1].startsWith("copyOf");
      return m[0].equals(V + "ValueVec") && m[1].equals("toArray");
    }
    return false;
  }
  /** A name of the method: each time that it gets a value, it has to be such a list. A parameter only counts if nothing else can be in it. */
  private boolean local(int i, int depth) {
    int p = isStatic ? 0 : 1; if (i < p) return false; int k = 1, slot = p; for (; desc.charAt(k) != ')' && slot < i; ) { int e = end(desc, k); slot += NullFlow.size(desc.charAt(k)); k = e; } if (desc.charAt(k) != ')' && slot == i && values(desc.substring(k, end(desc, k)))) return false;
    boolean any = desc.charAt(k) != ')' && slot == i;
    for (int pc = 0; pc < f.code.length; pc += f.length(pc)) {
      if (written(pc) != i || f.from[pc] == null) continue; any = true; if (!own(pc, 0, depth + 1)) return false;
    }
    return any;
  }
  private static int end(String d, int k) { while (d.charAt(k) == '[') k++; return d.charAt(k) == 'L' ? d.indexOf(';', k) + 1 : k + 1; }
  /** Whether something of this type can be a list of values or of names. */
  private static boolean values(String t) { if (t.equals("L" + V + "ValueVec;") || t.equals("Ljava/lang/Object;")) return true; if (!t.startsWith("[")) return false; String e = t.substring(t.lastIndexOf('[') + 1); return e.startsWith("Ltlc2/") || e.startsWith("Lutil/") || e.equals("Ljava/lang/Object;") || e.equals("Ljava/lang/Comparable;"); }
  private static boolean tools(String s) { return s.startsWith("tlc2/") || s.startsWith("util/") || s.startsWith("tla2sany/") || s.startsWith("pcal/") || s.startsWith("tla2tex/") || s.startsWith("stla/"); }
}
