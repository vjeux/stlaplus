import java.lang.reflect.*;
import java.util.*;

/**
 * Every public method of Math, StrictMath, Float and Double that takes numbers: for each of them one line with a number made from the bits of
 * all results, or from the texts of what is thrown. Run it with `java -XX:-OmitStackTraceInFastThrow` and in the port, with the same COUNT.
 * With a name, only this method, and each call on a line of its own: Maths COUNT CLASS.METHOD
 */
public class Maths {
  static long st;
  static long next() { st = st * 6364136223846793005L + 1442695040888963407L; return st ^ st >>> 29; }
  static int n(int k) { return (int) Long.remainderUnsigned(next(), k); }
  static final double[] D = {0.0, -0.0, 1, -1, 2, 0.5, -0.5, Double.NaN, 1 / 0.0, -1 / 0.0, Double.MIN_VALUE, -Double.MIN_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, Double.MIN_NORMAL, 1.5, 2.5, -1.5, -2.5, 0.49999999999999994,
      4503599627370497.5, 0x1p52, 0x1p53, 0x1p-1050, 0x1.8p-1074, 0x1p31, 0x1p63, 1e300, 1e-300, 3, Math.PI, Math.PI / 2, Math.PI / 4, Math.E, 709.782712893384, 709.7827128933841, -745.1332191019411, -745.1332191019412, 710.4758600739439, 1e22, 1024, -1074};
  static double d() {
    switch (n(8)) {
      case 0: return D[n(D.length)];
      case 1: return Double.longBitsToDouble(next());
      case 2: return n(2001) - 1000;
      case 3: return (n(2001) - 1000) / 8.0;
      case 4: return Double.longBitsToDouble(next() & 0x800fffffffffffffL | (1023L - 30 + n(60)) << 52);
      case 5: return 1 + ((next() >>> 11) * 0x1p-53 - 0.5) * Double.longBitsToDouble(1023L - n(32) << 52);
      case 6: return (n(17) - 8) * (Math.PI / 4) * (1 + ((next() >>> 20) - 0x1p43) * 0x1p-70);
      default: return (next() >>> 11) * 0x1p-53;
    }
  }
  static final float[] F = {0f, -0f, 1f, -1f, Float.NaN, 1 / 0f, -1 / 0f, Float.MIN_VALUE, -Float.MIN_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MIN_NORMAL, 0.5f, 1.5f, 2.5f, -2.5f, 0x1p23f, 0x1p31f, 16777217f, 0.1f};
  static float f() { int k = n(4); return k == 0 ? F[n(F.length)] : k == 1 ? Float.intBitsToFloat((int) next()) : k == 2 ? (n(2001) - 1000) / 8f : Float.intBitsToFloat((int) next() & 0x807fffff | 127 - 12 + n(24) << 23); }
  static final long[] L = {0, 1, -1, 2, -2, 3, 7, 10, Long.MAX_VALUE, Long.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, 1L << 32, -(1L << 31) - 1, 1L << 31, Long.MIN_VALUE + 1};
  static long l() { int k = n(4); return k == 0 ? L[n(L.length)] : k == 1 ? next() : k == 2 ? n(41) - 20 : (int) next(); }
  static final int[] I = {0, 1, -1, 2, -2, 3, 7, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE + 1, 65536, 46341, -1074, 1023, 2099, -2099, -149, 100000, -100000};
  static int i() { int k = n(4); return k == 0 ? I[n(I.length)] : k == 1 ? (int) next() : k == 2 ? n(41) - 20 : n(2400) - 1200; }
  /** A text of a number: decimal digits with an exponent, or what toHexString makes. */
  static String s() { int k = n(6); double x = d(); return k == 0 ? Double.toHexString(x) : k == 1 ? "" + (float) x : k == 2 ? x + "" : k == 3 ? (next() >>> 1) + "." + (next() >>> 1) + "e" + (n(700) - 350) : k == 4 ? new java.math.BigDecimal(Double.isFinite(x) ? x : 1).toString() : pick("", ".", "1e", "0x1", "1f", " 7 ", "1,5", "NaN", "-Infinity", "0x1p-150", "3.4028235677973366e38"); }
  static String pick(String... a) { return a[n(a.length)]; }

  static String bits(Object r) { return r instanceof Double ? "D" + Long.toHexString(Double.doubleToLongBits((Double) r)) : r instanceof Float ? "F" + Integer.toHexString(Float.floatToIntBits((Float) r)) : "" + r; }
  static String call(Method m, Object[] a) throws Exception { try { return bits(m.invoke(null, a)); } catch (InvocationTargetException e) { return e.getCause().toString(); } }

  public static void main(String[] args) throws Exception {
    int count = Integer.parseInt(args[0]);
    for (Class<?> c : new Class<?>[] {Math.class, StrictMath.class, Float.class, Double.class}) {
      Map<String, Method> all = new TreeMap<>();
      for (Method m : c.getDeclaredMethods()) if (Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() > 0) all.put(c.getSimpleName() + "." + m.getName() + Arrays.toString(m.getParameterTypes()), m);
      for (Map.Entry<String, Method> e : all.entrySet()) {
        if (args.length > 1 && !e.getKey().startsWith(args[1] + "[")) continue;
        Method m = e.getValue(); Class<?>[] t = m.getParameterTypes(); st = e.getKey().hashCode(); long h = 0;
        for (int k = 0; k < count; k++) {
          Object[] a = new Object[t.length];
          for (int j = 0; j < a.length; j++) a[j] = t[j] == double.class ? (Object) d() : t[j] == float.class ? (Object) f() : t[j] == long.class ? (Object) l() : t[j] == int.class ? (Object) i() : t[j] == short.class ? (Object) (short) next() : s();
          if (a.length == 3 && m.getName().equals("fma") && n(3) == 0) { if (t[0] == double.class) a[2] = -(Double) a[0] * (Double) a[1]; else a[2] = -(Float) a[0] * (Float) a[1]; }
          if (a.length == 2 && t[0] == t[1] && n(8) == 0) a[1] = a[0];
          String r = call(m, a); h = h * 31 + r.hashCode();
          if (args.length > 1) { StringBuilder b = new StringBuilder(); for (Object x : a) b.append(x).append(' ').append(bits(x)).append(", "); System.out.println(b + "-> " + r); }
        }
        System.out.println(e.getKey() + " " + Long.toHexString(h));
      }
    }
  }
}
