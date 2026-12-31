import java.io.*; import java.nio.file.*; import java.util.*; import javax.tools.*;

/**
 * Harmless OUT JAR STLA: what the program finds out about a class with operators of the user's before anything is worked out (`java.lang.Harmless`, `java.lang.Writes`). Each small class here is one that it has to call `harmful` (it can write into a value that somebody else has, or call a list sorted that it doesn't know to be so), `harmless`, or `twice`:
 * harmless, but it may give the same list to two values. A harmful one that isn't found gives wrong answers; a harmless one that is called harmful only makes the run slower. Compiled for Java 8 and for Java 17, because the compiler writes other instructions for texts and inner classes. Each class has one operator, `F`, which nobody asks: only the class is looked at.
 *
 * With Java 21: `java -cp tla2tools.jar tests/user/Harmless.java /tmp/out tla2tools.jar ./stla`.
 */
public class Harmless {
  static final String[][] CLASSES = {
    {"WElem", "harmful", "public static Value F(final Value v) { ((TupleValue) v).elems[0] = IntValue.gen(7); return v; }"},
    {"WVals", "harmful", "public static Value F(final Value v) { final RecordValue r = (RecordValue) v; r.values[0] = IntValue.gen(7); return v; }"},
    {"WLocal", "harmful", "public static Value F(final Value v) { final Value[] l = ((TupleValue) v).elems; final Value x = l[0]; l[0] = l[1]; l[1] = x; return v; }"},
    {"WSort", "harmful", "public static Value F(final Value v) { final Value[] l = ((TupleValue) v).elems; java.util.Arrays.sort(l, (a, b) -> a.compareTo(b)); return v; }"},
    {"WFill", "harmful", "public static Value F(final Value v) { java.util.Arrays.fill(((TupleValue) v).elems, IntValue.gen(1)); return v; }"},
    {"WCopy", "harmful", "public static Value F(final Value v) { final Value[] l = new Value[] {IntValue.gen(3), IntValue.gen(1)}; System.arraycopy(l, 0, ((TupleValue) v).elems, 0, 1); return v; }"},
    {"WAsList", "harmful", "public static Value F(final Value v) { java.util.Collections.reverse(java.util.Arrays.asList(((TupleValue) v).elems)); return v; }"},
    {"WAsListSet", "harmful", "public static Value F(final Value v) { final java.util.List<Value> l = java.util.Arrays.asList(((TupleValue) v).elems); l.set(0, IntValue.gen(5)); return v; }"},
    {"WAdd", "harmful", "public static Value F(final Value v) { ((SetEnumValue) v).elems.addElement(IntValue.gen(7)); return v; }"},
    {"WSet", "harmful", "public static Value F(final Value v) { final ValueVec l = ((SetEnumValue) v).elems; l.setElementAt(IntValue.gen(7), 0); return v; }"},
    {"WVecSort", "harmful", "public static Value F(final Value v) { ((SetEnumValue) v).elems.sort(true); return v; }"},
    {"WField", "harmful", "static Value[] kept; public static Value F(final Value v) { kept = ((TupleValue) v).elems; return v; } public static Value G(final Value v) { kept[0] = v; return v; }"},
    {"WParam", "harmful", "static void put(final Value[] l) { l[0] = IntValue.gen(1); } public static Value F(final Value v) { put(((TupleValue) v).elems); return v; }"},
    {"WTwice", "harmful", "public static Value F(final Value v) { Value[] l = new Value[] {IntValue.gen(3), IntValue.gen(1)}; if (v instanceof TupleValue) { l = ((TupleValue) v).elems; } l[0] = v; return v; }"},
    {"WChoose", "harmful", "public static Value F(final Value v) { final Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : new Value[] {IntValue.gen(3), IntValue.gen(1)}; l[0] = IntValue.gen(1); return v; }"},
    {"WRef", "harmful", "public static Value F(final Value v) { final ValueVec l = ((SetEnumValue) v).elems; java.util.Arrays.asList(new Value[] {IntValue.gen(3), IntValue.gen(1)}).forEach(l::addElement); return v; }"},
    {"WWrap", "harmful", "public static Value F(final Value v) { final ValueVec l = new ValueVec(((TupleValue) v).elems); l.setElementAt(IntValue.gen(7), 0); return v; }"},
    {"WCopyInto", "harmful", "public static Value F(final Value v) { ((SetEnumValue) v).elems.copyInto(((TupleValue) ((SetEnumValue) v).elems.elementAt(0)).elems); return v; }"},
    {"WToArray", "harmful", "public static Value F(final Value v) { java.util.Collections.singletonList(v).toArray(((TupleValue) v).elems); return v; }"},
    {"WElems", "harmful", "public static Value F(final Value v) { ((SetEnumValue) v).elems = new ValueVec(); return v; }"},
    {"WRcds", "harmful", "static final util.UniqueString[] K = new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}; public static Value F(final Value v) { return new SetOfRcdsValue(K, new Value[] {v, v}, false); }"},
    {"WInner", "harmful", "public static Value F(final Value v) { ((TupleValue) ((TupleValue) v).elems[0]).elems[0] = IntValue.gen(7); return v; }"},
    {"WLambda", "harmful", "public static Value F(final Value v) { final Value[] l = ((TupleValue) v).elems; final Runnable r = () -> l[0] = IntValue.gen(7); r.run(); return v; }"},
    {"WAtomic", "harmful", "public static Value F(final Value v) { new java.util.concurrent.atomic.AtomicReferenceArray<>(((TupleValue) v).elems); java.util.stream.IntStream.range(0, 1).forEach(i -> ((TupleValue) v).elems[i] = v); return v; }"},
    {"SNames", "twice", "static final util.UniqueString[] K = new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}; public static Value F(final Value v) { return new RecordValue(K, new Value[] {v, v}, false); }"},
    {"STwo", "twice", "public static Value F(final Value v) { final util.UniqueString[] k = new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}; return new TupleValue(new RecordValue(k, new Value[] {v, v}, false), new RecordValue(k, new Value[] {v, v}, false)); }"},
    {"SLoop", "twice", "public static Value F(final Value v) { final util.UniqueString[] k = new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}; final Value[] l = new Value[3]; for (int i = 0; i < 3; i++) { l[i] = new RecordValue(k, new Value[] {v, v}, false); } return new TupleValue(l); }"},
    {"SElems", "twice", "public static Value F(final Value v) { final Value[] e = ((TupleValue) v).elems; return new FcnRcdValue(e, e.clone(), false); }"},
    {"SVals", "twice", "public static Value F(final Value v) { return new FcnRcdValue(new IntervalValue(1, 2), ((TupleValue) v).elems); }"},
    {"WTrue", "harmful", "public static Value F(final Value v) { return new SetEnumValue(new Value[] {IntValue.gen(3), IntValue.gen(1)}, true); }"},
    {"WWorks", "harmful", "public static Value F(final IntValue v) { return new SetEnumValue(new Value[] {IntValue.gen(3), IntValue.gen(1)}, v.val > 0); }"},
    {"WNot", "harmful", "static boolean b; public static Value F(final IntValue v) { return new SetEnumValue(new Value[] {IntValue.gen(3), IntValue.gen(1)}, !b); }"},
    {"WFlag", "harmful", "public static Value F(final IntValue v) { final boolean b = v.val == 1; return new RecordValue(new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}, new Value[] {v, v}, b); }"},
    {"WFilled", "harmful", "public static Value F(final Value v) { final SetEnumValue s = new SetEnumValue(); s.elems.addElement(v); return s; }"},
    {"HBool", "harmless", "public static Value F(final IntValue v) { return new BoolValue(v.val > 3); }"},
    {"HSixteen", "harmless", "public static Value F(final Value v) { final Value[] e = ((TupleValue) v).elems.clone(); return new SetEnumValue((Value[]) e.clone(), false); }"},
    {"HNew", "harmless", "public static Value F(final Value v) { final Value[] l = new Value[3]; for (int i = 0; i < 3; i++) { l[i] = IntValue.gen(i); } return new TupleValue(l); }"},
    {"HClone", "harmless", "public static Value F(final Value v) { final Value[] l = ((TupleValue) v).elems.clone(); java.util.Arrays.sort(l, (a, b) -> b.compareTo(a)); l[0] = v; return new TupleValue(l); }"},
    {"HCopyOf", "harmless", "public static Value F(final Value v) { final Value[] e = ((TupleValue) v).elems; final Value[] l = java.util.Arrays.copyOf(e, e.length + 1); l[e.length] = v; return new TupleValue(l); }"},
    {"HSwap", "harmless", "public static Value F(final Value v) { final Value[] e = ((TupleValue) v).elems, l = new Value[e.length]; for (int i = 0; i < e.length; i++) { l[i] = e[e.length - 1 - i]; } return new TupleValue(l); }"},
    {"HArrayCopy", "harmless", "public static Value F(final Value v) { final Value[] e = ((TupleValue) v).elems, l = new Value[e.length - 1]; System.arraycopy(e, 1, l, 0, l.length); return new TupleValue(l); }"},
    {"HVec", "harmless", "public static Value F(final Value v) { final ValueVec l = new ValueVec(); final ValueEnumeration n = ((Enumerable) v).elements(); Value x; while ((x = n.nextElement()) != null) { l.addElement(x); } return new SetEnumValue(l, false); }"},
    {"HRec", "harmless", "public static Value F(final Value v) { return new RecordValue(new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}, new Value[] {v, v}, false); }"},
    {"HRecLoop", "harmless", "public static Value F(final Value v) { final Value[] l = new Value[3]; for (int i = 0; i < 3; i++) { final util.UniqueString[] k = new util.UniqueString[] {util.UniqueString.uniqueStringOf(\"b\"), util.UniqueString.uniqueStringOf(\"a\")}; l[i] = new RecordValue(k, new Value[] {v, v}, false); } return new TupleValue(l); }"},
    {"HStream", "harmless", "public static Value F(final Value v) { return new TupleValue(java.util.Arrays.stream(((TupleValue) v).elems).map(x -> IntValue.gen(((IntValue) x).val + 1)).toArray(Value[]::new)); }"},
    {"HList", "harmless", "public static Value F(final Value v) { final java.util.List<Value> l = new java.util.ArrayList<>(java.util.Arrays.asList(((TupleValue) v).elems)); java.util.Collections.reverse(l); return new TupleValue(l.toArray(new Value[0])); }"},
    {"HSumList", "harmless", "public static Value F(final Value v) { int s = 0; for (final Value x : ((TupleValue) v).elems) { s += ((IntValue) x).val; } return IntValue.gen(s); }"},
    {"HTable", "harmless", "private static final Value[] SMALL = new Value[100]; static { for (int i = 0; i < 100; i++) { SMALL[i] = IntValue.gen(i); } } public static Value F(final IntValue v) { return SMALL[v.val]; }"},
    {"HInts", "harmless", "private static int[] memo = new int[10]; public static Value F(final IntValue v) { memo[v.val] = 3; final String[] s = \"a b\".split(\" \"); s[0] = \"c\"; return new StringValue(s[0] + memo[1]); }"},
    {"HNorm", "harmless", "public static Value F(final Value v) { final SetEnumValue s = (SetEnumValue) v.toSetEnum(); s.normalize(); final Value[] r = new Value[s.elems.size()]; for (int i = 0; i < r.length; i++) { r[i] = s.elems.elementAt(i); } return new TupleValue(r); }"},
    {"HBoth", "harmless", "public static Value F(final Value v) { Value[] l = new Value[1]; if (v.isFinite()) { l = new Value[2]; l[1] = v; } l[0] = v; return new TupleValue(l); }"},
    {"HGrid", "harmless", "public static Value F(final IntValue v) { final Value[][] g = new Value[2][2]; g[0][1] = v; g[1] = new Value[] {v}; return new TupleValue(g[1]); }"},
    {"HFcn", "harmless", "public static Value F(final Value v) { final Value[] d = {IntValue.gen(2), IntValue.gen(1)}, r = {v, v}; return new FcnRcdValue(d, r, false); }"},
    {"HTry", "harmless", "public static Value F(final Value v) { final Value[] l = new Value[1]; try { l[0] = IntValue.gen(Integer.parseInt(\"x\")); } catch (NumberFormatException e) { l[0] = v; } return new TupleValue(l); }"}};

  /** How many states come from code if a constant is a sequence in a sequence, `many` times. `Claims` looks at all of it, up to a depth of 200: whoever makes that less takes the code from more specifications, and no answer shows it. */
  static long byCode(final Path d, final String jar, final String stla, final int many) throws Exception {
    Files.createDirectories(d); final Path n = d.resolve("count"); Files.deleteIfExists(n);
    Files.writeString(d.resolve("Deeps.java"), "import tlc2.value.impl.*;\npublic class Deeps { public static Value Deep(final IntValue m, final Value x) { Value v = x; for (int i = 0; i < m.val; i++) { v = new TupleValue(new Value[] {v}); } return v; } }\n");
    if (ToolProvider.getSystemJavaCompiler().run(null, null, null, "-nowarn", "--release", "11", "-cp", jar, "-d", d.toString(), d.resolve("Deeps.java").toString()) != 0) throw new IllegalStateException("Deeps");
    Files.writeString(d.resolve("Deeps.tla"), "---- MODULE Deeps ----\nDeep(m, x) == <<m, x>>\n====\n"); Files.writeString(d.resolve("M.tla"), "---- MODULE M ----\nEXTENDS Integers, Sequences, Deeps\nVARIABLE n\nC == Deep(" + many + ", 7)\nInit == n = 0\nNext == n' = (n + 1) % 200\nInv == Len(C) = 1\n====\n"); Files.writeString(d.resolve("M.cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\n");
    new ProcessBuilder(stla, "-Dstla.compile.first=0", "-Dstla.compile.count=" + n, "-cp", ".", "tlc2.TLC", "-noTE", "-nowarning", "-workers", "1", "-metadir", d.resolve("states").toString(), "M").directory(d.toFile()).redirectErrorStream(true).redirectOutput(d.resolve("out").toFile()).start().waitFor();
    if (Files.exists(n)) for (final String l : Files.readAllLines(n)) if (l.startsWith("total: ")) return Long.parseLong(l.substring(7, l.indexOf(' ', 7))); return 0;
  }

  public static void main(String[] a) throws Exception {
    final Path out = Path.of(a[0]).toAbsolutePath(); final String jar = Path.of(a[1]).toAbsolutePath().toString(), stla = Path.of(a[2]).toAbsolutePath().toString(); int all = 0, wrong = 0;
    for (final String release : List.of("8", "17")) for (final String[] c : CLASSES) {
      final Path d = Files.createDirectories(out.resolve(release).resolve(c[0])), f = d.resolve(c[0] + ".java"), n = d.resolve("count"); Files.writeString(f, "import tlc2.value.impl.*;\npublic class " + c[0] + " { " + c[2] + " }\n");
      if (ToolProvider.getSystemJavaCompiler().run(null, null, null, "-nowarn", "-Xlint:-options", "--release", release, "-cp", jar, "-d", d.toString(), f.toString()) != 0) throw new IllegalStateException(c[0]);
      Files.writeString(d.resolve(c[0] + ".tla"), "---- MODULE " + c[0] + " ----\nF(v) == v\n====\n"); Files.writeString(d.resolve("M.tla"), "---- MODULE M ----\nEXTENDS Integers, " + c[0] + "\nVARIABLE n\nInit == n = 0\nNext == n' = (n + 1) % 20\n====\n"); Files.writeString(d.resolve("M.cfg"), "INIT Init\nNEXT Next\n"); Files.deleteIfExists(n);
      new ProcessBuilder(stla, "-Dstla.compile.count=" + n, "-cp", ".", "tlc2.TLC", "-noTE", "-nowarning", "-workers", "1", "-metadir", d.resolve("states").toString(), "M").directory(d.toFile()).redirectErrorStream(true).redirectOutput(d.resolve("out").toFile()).start().waitFor();
      String said = "nothing"; if (Files.exists(n)) for (final String l : Files.readAllLines(n)) if (l.startsWith("class " + c[0] + ": ")) said = l.substring(8 + c[0].length());
      final String is = said.equals("harmless") ? "harmless" : said.startsWith("harmless, but") ? "twice" : said.startsWith("not harmless") ? "harmful" : "?"; all++; if (!is.equals(c[1])) { wrong++; System.out.println("NOT AS EXPECTED: " + c[0] + " for Java " + release + " is " + c[1] + ", and the program says: " + said); }
    }
    final long deep = byCode(out.resolve("deep"), jar, stla, Integer.getInteger("deep", 150)); if (deep == 0) { wrong++; System.out.println("NOT AS EXPECTED: a harmless class gives a value that is " + Integer.getInteger("deep", 150) + " deep, and there is no code"); }
    System.out.println(all + " classes, " + wrong + " not as expected"); System.exit(wrong == 0 ? 0 : 1);
  }
}
