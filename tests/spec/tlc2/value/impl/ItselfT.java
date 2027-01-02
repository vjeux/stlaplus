package tlc2.value.impl;

import java.util.*;
import util.UniqueString;

/**
 * `Itself.found` marks a value as one in which nothing can change any more if all of its parts are marked. That has to be what a look through all of it says (`Itself.clear`). Random values, each made twice: one goes through `found` from the inside to the outside, as the compiler does, and the other
 * one is looked through. Some have an interval with more members than a number of 32 bits can count: TLC fails when it compares one of these, also with itself.
 *
 *   java -cp ... tlc2.value.impl.ItselfT COUNT
 */
public class ItselfT {
  static Random r; static int whole, not;
  static Value value(int d) {
    int k = r.nextInt(d == 0 ? 5 : 11); int n = r.nextInt(3);
    switch (k) {
      case 0: return IntValue.gen(r.nextInt(5)); case 1: return new StringValue("s" + r.nextInt(3)); case 2: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse; case 3: return new IntervalValue(1, r.nextInt(4));
      case 4: return new IntervalValue(-r.nextInt(3), Integer.MAX_VALUE - r.nextInt(3));
      case 5: case 6: { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = value(d - 1); return new TupleValue(l); }
      case 7: { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = IntValue.gen(i); return n == 2 && r.nextInt(4) == 0 ? new SetEnumValue(new Value[] {value(d - 1)}, true) : new SetEnumValue(l, true); }
      case 8: { UniqueString[] u = {UniqueString.uniqueStringOf("a"), UniqueString.uniqueStringOf("b")}; Arrays.sort(u, UniqueString::compareTo); return new RecordValue(u, new Value[] {value(d - 1), value(d - 1)}, true); }
      case 9: return new FcnRcdValue(new IntervalValue(1, 2), new Value[] {value(d - 1), value(d - 1)});
      default: return new FcnRcdValue(new Value[] {value(d - 1)}, new Value[] {value(d - 1)}, true);
    }
  }
  static boolean is(Value v) { return v instanceof TupleValue ? ((TupleValue) v).whole != 0 : v instanceof RecordValue ? ((RecordValue) v).whole != 0 : v instanceof FcnRcdValue ? ((FcnRcdValue) v).whole != 0 : ((SetEnumValue) v).whole != 0; }
  /** As `Compiler.plain` does: the parts first. */
  static void found(Value v) { Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : null; if (l == null) return; for (Value x : l) found(x); if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) found(x); Itself.found(v); }
  public static void main(String[] a) {
    int bad = 0; for (int i = 0; i < Integer.parseInt(a[0]); i++) { r = new Random(i); Value v = value(4); r = new Random(i); Value w = value(4); if (!(v instanceof TupleValue || v instanceof RecordValue || v instanceof FcnRcdValue || v instanceof SetEnumValue)) continue; found(v); boolean x = is(v), y = Itself.clear(w); if (x) whole++; else not++; if (x != y && bad++ < 5) System.out.println("DIFFERENT " + v + ": " + x + " " + y); }
    System.out.println(whole + " whole, " + not + " not, " + bad + " different");
  }
}
