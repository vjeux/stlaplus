package tlc2.value.impl;

import java.io.*;
import java.util.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.FP64;
import util.UniqueString;

/**
 * A record that has its fields in TLC's order from the beginning (`RecordValue.written`) beside one that TLC would have made of the same text: `java -cp CLASSES:tests-classes:tla2tools.jar tlc2.value.impl.NamesT SEED COUNT`.
 *
 * Both are made twice from the same random numbers, with sets, functions and other records in them that nobody has sorted yet, also such that can't be sorted. Then some of their methods are called, the same ones for both, and after each call everything that somebody can see has to be the same: what comes out, or the text of the error; whether the
 * record counts as sorted; its fields in the order in which they are printed; and the same for all of its parts. The end says how often each method was called, and how many calls failed in TLC.
 *
 * `pairs` looks at something that both could have wrong in the same way: `Filled` goes through two copies of a record side by side, and somebody can have sorted one of them and not the other. What is listed in one field of one copy then has to be missing in the same field of the other one, and nowhere else.
 */
public final class NamesT {
  private static final UniqueString[] NAMES = new UniqueString[9]; static { for (int i = 0; i < NAMES.length; i++) NAMES[i] = UniqueString.of("f" + i); }
  private static boolean mine; private static Random r;
  /** A value from random numbers. `mine`: each record in it that is written in some order is one of ours. */
  private static Value value(final int d) {
    switch (r.nextInt(d <= 0 ? 4 : 12)) {
      case 0: return IntValue.gen(r.nextInt(4)); case 1: return new StringValue(NAMES[r.nextInt(3)]); case 2: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse; case 3: return new IntervalValue(r.nextInt(3), 1 + r.nextInt(3));
      case 4: case 5: { final int n = r.nextInt(4); final Value[] l = new Value[n]; final boolean any = r.nextInt(6) == 0; for (int i = 0; i < n; i++) l[i] = any ? value(d - 1) : IntValue.gen(r.nextInt(5)); return new SetEnumValue(l, false); }
      case 6: { final Value[] l = new Value[r.nextInt(3)]; for (int i = 0; i < l.length; i++) l[i] = value(d - 1); return new TupleValue(l); }
      case 7: { final List<Value> k = new ArrayList<>(); for (int i = 0; i < 4; i++) if (r.nextBoolean()) k.add(IntValue.gen(i)); Collections.shuffle(k, r); final Value[] l = new Value[k.size()]; for (int i = 0; i < l.length; i++) l[i] = value(d - 1); return new FcnRcdValue(k.toArray(new Value[0]), l, false); }
      case 8: return new SetCupValue(value(0) instanceof IntValue ? new IntervalValue(1, 2) : new SetEnumValue(new Value[] {IntValue.gen(3), IntValue.gen(1)}, false), new SetEnumValue(new Value[] {IntValue.gen(r.nextInt(5)), IntValue.gen(0)}, false));
      case 9: return new SubsetValue(new SetEnumValue(new Value[] {IntValue.gen(2), IntValue.gen(r.nextInt(3))}, false));
      default: return record(d);
    }
  }
  private static RecordValue record(final int d) {
    final List<UniqueString> k = new ArrayList<>(); for (final UniqueString s : NAMES) if (r.nextInt(3) == 0) k.add(s); if (r.nextInt(8) != 0) Collections.shuffle(k, r); final UniqueString[] n = k.toArray(new UniqueString[0]); final Value[] v = new Value[n.length]; for (int i = 0; i < v.length; i++) v[i] = value(d - 1);
    if (!mine) return new RecordValue(n, v, false); final Names t = Names.of(n); final Value[] l = new Value[v.length]; for (int i = 0; i < l.length; i++) l[t.to[i]] = v[i]; final RecordValue q = RecordValue.written(t, l, CostModel.DO_NOT_RECORD); if (!q.stays()) throw new IllegalStateException("its fields can move"); return q;
  }
  private static RecordValue made(final long seed, final boolean m) { mine = m; r = new Random(seed); return record(3); }

  /** Everything that somebody can see of a value without changing it: for a record its fields as TLC goes through them, and whether it counts as sorted. */
  private static void look(final Object v, final StringBuilder b) {
    if (v instanceof Value[]) { b.append('<'); for (final Value x : (Value[]) v) { look(x, b); b.append(' '); } b.append('>'); return; }
    if (!(v instanceof Value)) { b.append(v); return; } b.append(v.getClass().getSimpleName()).append(((Value) v).isNormalized() ? "! " : "? ");
    if (v instanceof RecordValue) { final RecordValue s = ((RecordValue) v).snapshot(); if (s != v && !s.isNormalized() && s.names == ((RecordValue) v).names) b.append("SHARED"); for (int i = 0; i < s.names.length; i++) { b.append(s.names[i]).append('='); look(s.values[i], b); b.append(' '); } }
    else if (v instanceof TupleValue) look(((TupleValue) v).elems, b); else if (v instanceof SetEnumValue) look(((SetEnumValue) v).elems.toArray(), b); else if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; if (f.domain != null) look(f.domain, b); else b.append(f.intv); look(f.values, b); }
    else if (v instanceof SetCupValue) { look(((SetCupValue) v).set1, b); look(((SetCupValue) v).set2, b); b.append(Filled.itself((Value) v)); } else if (v instanceof SubsetValue) { look(((SubsetValue) v).set, b); b.append(Filled.itself((Value) v)); } else b.append(v);
  }
  private static String seen(final Object v) { final StringBuilder b = new StringBuilder(); look(v, b); return b.toString(); }

  private static final String[] CALLS = {"normalize", "deepNormalize", "getDomain", "domain and sort", "toString", "fingerPrint", "select", "apply", "takeExcept", "takeExcept twice", "takeExcept behind a field", "takeExcept with a field that isn't there", "takeExcept with a number", "equals", "equals the other one", "compareTo", "toFcnRcd", "toTuple", "toRcd", "deepCopy", "deepCopy and sort", "snapshot", "snapshot and sort", "another field", "isDefined", "size", "member", "write", "serialization", "copy", "more", "follow", "forget", "open", "parts", "key", "fields by name", "set of records"};
  private static UniqueString name(final RecordValue q, final int k) { final UniqueString[] n = q.snapshot().names; return n.length == 0 ? NAMES[0] : q.isNormalized() ? n[k % n.length] : n[k % n.length]; }
  /** For `pairs`: a record of sets that TLC keeps as they were written, and of numbers and such records. */
  private static RecordValue kept(final int d) {
    final List<UniqueString> k = new ArrayList<>(Arrays.asList(NAMES).subList(0, 2 + r.nextInt(4))); Collections.shuffle(k, r); final UniqueString[] n = k.toArray(new UniqueString[0]); final Value[] v = new Value[n.length];
    for (int i = 0; i < v.length; i++) { final int c = r.nextInt(d > 0 ? 5 : 4); final Value s = new SetEnumValue(new Value[] {IntValue.gen(i), IntValue.gen(i + 1 + r.nextInt(3))}, true); v[i] = c == 0 ? IntValue.gen(i) : c < 3 ? new SubsetValue(s) : c == 3 ? new SetCupValue(new IntervalValue(1, 2), s) : kept(d - 1); }
    if (!mine) return new RecordValue(n, v, false); final Names t = Names.of(n); final Value[] l = new Value[v.length]; for (int i = 0; i < l.length; i++) l[t.to[i]] = v[i]; return RecordValue.written(t, l, CostModel.DO_NOT_RECORD);
  }
  /** What is in such a record, by the names of its fields: each set, and each record. */
  private static void fields(final String at, final Value v, final Map<String, Value> to) { to.put(at, v); if (v instanceof RecordValue) for (final UniqueString f : ((RecordValue) v).snapshot().names) fields(at + "." + f, ((RecordValue) v).select(new StringValue(f)), to); }
  private static Set<String> listed(final Value v) { final Map<String, Value> m = new TreeMap<>(); fields("", v, m); final Set<String> s = new TreeSet<>(); for (final Map.Entry<String, Value> e : m.entrySet()) if (Filled.itself(e.getValue())) s.add(e.getKey()); return s; }
  /** Two records from the same expression. Some of the records in both are sorted, others aren't, and not the same ones in both. Something is listed in `a`, and something else in `b`. Answers with what `Filled` says wrong, or null. */
  private static String pairs(final long seed, final boolean m) {
    mine = m; r = new Random(seed); final RecordValue a = kept(2); r = new Random(seed); final RecordValue b = kept(2); final Random q = new Random(~seed); final Map<String, Value> x = new TreeMap<>(), y = new TreeMap<>(); fields("", a, x); fields("", b, y);
    for (final String f : x.keySet()) { final Value v = x.get(f), w = y.get(f); if (v instanceof RecordValue) { if (q.nextInt(2) == 0) v.normalize(); if (q.nextInt(2) == 0) w.normalize(); } else if (v instanceof Enumerable) { final int c = q.nextInt(6); if (c < 2) v.fingerPrint(FP64.New()); if (c > 0 && c < 3) w.fingerPrint(FP64.New()); } }
    final Set<String> l = listed(a), k = listed(b), both = new TreeSet<>(l); both.retainAll(k); final Set<String> all = new TreeSet<>(l); all.addAll(k); if (Filled.more(a, b) != !k.containsAll(l)) return "more says " + Filled.more(a, b) + ": " + l + " and " + k;
    if (q.nextInt(2) == 0) { Filled.follow(a, b); return listed(a).equals(all) && listed(b).equals(k) ? null : "follow: " + l + " and " + k + " give " + listed(a) + " and " + listed(b); } Filled.forget(a, b); return listed(a).equals(both) && listed(b).equals(k) ? null : "forget: " + l + " and " + k + " give " + listed(a) + " and " + listed(b);
  }
  /** One call, with the same random numbers `k` and `seed` for both. */
  private static Object call(final int c, final RecordValue q, final RecordValue b, final int k, final long seed, final boolean m) throws Exception {
    mine = m; r = new Random(seed); final UniqueString[] all = q.snapshot().names.clone(); Arrays.sort(all, (x, y) -> x.compareTo(y)); final UniqueString f = all.length == 0 ? NAMES[0] : all[k % all.length]; // the same field of both
    switch (CALLS[c]) {
      case "normalize": return q.normalize() == q; case "deepNormalize": q.deepNormalize(); return null; case "getDomain": return q.getDomain(); case "domain and sort": { final Value d = q.getDomain(); d.normalize(); return d; } case "toString": return q.toString() + q.toStringUnchecked(); case "fingerPrint": return q.fingerPrint(FP64.New());
      case "select": return q.select(new StringValue(k % 5 == 0 ? NAMES[k % NAMES.length] : f)); case "apply": return q.apply(k % 7 == 0 ? IntValue.gen(1) : new StringValue(k % 5 == 0 ? NAMES[k % NAMES.length] : f), 0); case "takeExcept": return q.takeExcept(new ValueExcept(new Value[] {new StringValue(f)}, value(1)));
      case "takeExcept twice": return q.takeExcept(new ValueExcept[] {new ValueExcept(new Value[] {new StringValue(f)}, value(1)), new ValueExcept(new Value[] {new StringValue(NAMES[k % NAMES.length])}, value(1))}); case "takeExcept with a field that isn't there": return q.takeExcept(new ValueExcept(new Value[] {new StringValue("none"), IntValue.gen(1)}, value(1)));
      case "takeExcept behind a field": { final Value in = q.select(new StringValue(f)); final Value at = in instanceof RecordValue ? new StringValue(NAMES[k % NAMES.length]) : IntValue.gen(k % 4); return q.takeExcept(new ValueExcept(new Value[] {new StringValue(f), at}, value(1))); }
      case "takeExcept with a number": return q.takeExcept(new ValueExcept(new Value[] {IntValue.gen(1)}, value(1))); case "equals": return q.equals(b); case "equals the other one": return b.equals(q); case "compareTo": return Integer.signum(q.compareTo(b)); case "toFcnRcd": return q.toFcnRcd(); case "toTuple": return q.toTuple(); case "toRcd": return q.toRcd() == q;
      case "deepCopy": return q.deepCopy(); case "deepCopy and sort": { final RecordValue x = (RecordValue) q.deepCopy(); x.normalize(); return x; } case "snapshot": return q.snapshot(); case "snapshot and sort": { final RecordValue x = q.snapshot(); if (x != q) x.normalize(); return x; } case "another field": return new RecordValue(q, UniqueString.of("more"), value(1)); case "isDefined": return q.isDefined(); case "size": return q.size(); case "member": return q.member(IntValue.gen(1));
      case "write": { final File f1 = File.createTempFile("names", ".bin"); final tlc2.value.ValueOutputStream s = new tlc2.value.ValueOutputStream(f1); q.write(s); s.close(); final byte[] w = java.nio.file.Files.readAllBytes(f1.toPath()); f1.delete(); return Arrays.hashCode(w) + " " + w.length; }
      case "serialization": { final ByteArrayOutputStream o = new ByteArrayOutputStream(); final ObjectOutputStream s = new ObjectOutputStream(o); s.writeObject(q); s.close(); final RecordValue x = (RecordValue) new ObjectInputStream(new ByteArrayInputStream(o.toByteArray())).readObject(); if (x.text() != null) return "text"; return x; }
      case "copy": return Filled.copy(q); case "more": { final Value x = Filled.copy(q); if (x == null) return null; final Value p = q.select(new StringValue(f)); if (p != null) try { p.fingerPrint(FP64.New()); } catch (RuntimeException e) { } return Filled.more(q, x) + " " + Filled.more(x, q); }
      case "follow": { final Value x = Filled.copy(q); if (x == null) return null; final Value p = q.select(new StringValue(f)); if (p != null) try { p.fingerPrint(FP64.New()); } catch (RuntimeException e) { } Filled.follow(x, q); return x; } case "forget": { final Value x = Filled.copy(q); if (x == null) return null; final Value p = q.select(new StringValue(f)); if (p != null) try { p.fingerPrint(FP64.New()); } catch (RuntimeException e) { } Filled.forget(q, x); return null; }
      case "open": return Filled.open(q); case "parts": { final Set<String> s = new TreeSet<>(); for (final Value x : Filled.parts(q)) s.add(seen(x)); return s; } case "key": return Itself.settled(q) ? Itself.key(q) : null; case "fields by name": { final StringBuilder s = new StringBuilder(); for (final UniqueString x : all) { final int p = q.stays() ? q.place(x, k % 3) : -1; s.append(seen(p >= 0 ? q.values[p] : q.select(new StringValue(x)))).append(' '); } return s; }
      default: { final UniqueString[] n = all.clone(); final Value[] l = new Value[n.length]; for (int i = 0; i < l.length; i++) l[i] = new SetEnumValue(new Value[] {IntValue.gen(r.nextInt(3)), IntValue.gen(r.nextInt(3))}, false); return n.length == 0 ? null : new SetOfRcdsValue(n, l, false).member(q); }
    }
  }
  public static void main(final String[] a) throws Exception {
    final long from = Long.parseLong(a[0]); final int count = Integer.parseInt(a[1]); final int[] calls = new int[CALLS.length], fails = new int[CALLS.length]; int wrong = 0, odd = 0;
    for (long s = from; s < from + count && wrong < 10; s++) {
      final RecordValue x = made(s, false), y = made(s, true), x2 = made(s + (s % 3 == 0 ? 0 : 1000003), false), y2 = made(s + (s % 3 == 0 ? 0 : 1000003), true); if (y.text() == null || !y.text().order) odd++; for (final boolean m : new boolean[] {false, true}) { final String b = pairs(s, m); if (b != null) { wrong++; System.out.println(s + ": " + (m ? "ours" : "TLC's") + ", " + b); } } final Random q = new Random(~s); final StringBuilder did = new StringBuilder(); final int n = 1 + q.nextInt(5);
      if (!seen(x).equals(seen(y))) { wrong++; System.out.println(s + ": made in another way: " + seen(x) + "\n  and " + seen(y)); continue; }
      for (int i = 0; i < n; i++) {
        final int c = q.nextInt(CALLS.length), k = q.nextInt(1000); final long z = q.nextLong(); final String o = did(c, x, x2, k, z, false), p = did(c, y, y2, k, z, true); calls[c]++; if (o.startsWith("ERROR")) fails[c]++; did.append(did.length() > 0 ? ", " : "").append(CALLS[c]);
        if (!o.equals(p) || !seen(x).equals(seen(y)) || !seen(x2).equals(seen(y2))) { wrong++; System.out.println(s + ": after " + did + "\n  TLC  " + o + "\n  ours " + p + "\n  TLC  " + seen(x) + "\n  ours " + seen(y)); break; }
      }
    }
    final StringBuilder b = new StringBuilder(); for (int i = 0; i < CALLS.length; i++) b.append(i > 0 ? ", " : "").append(CALLS[i]).append(' ').append(calls[i]).append(fails[i] > 0 ? " (" + fails[i] + " fail)" : ""); System.out.println(b + "\n" + count + " records, " + odd + " written in another order than TLC's, " + wrong + " different"); System.exit(wrong == 0 ? 0 : 1);
  }
  private static String did(final int c, final RecordValue q, final RecordValue b, final int k, final long z, final boolean m) throws Exception { try { final Object v = call(c, q, b, k, z, m); return v instanceof Value ? seen(v) : String.valueOf(v); } catch (RuntimeException e) { return "ERROR " + e.getClass().getSimpleName() + " " + e.getMessage(); } }
}
