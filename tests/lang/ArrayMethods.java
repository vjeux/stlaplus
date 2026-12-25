import java.lang.reflect.*; import java.util.*;
/** All methods of java.lang.reflect.Array on arrays of all types, on null and on something that is no array, with good and bad places and values. */
public class ArrayMethods {
  interface B { Object run() throws Throwable; }
  static void p(String n, B b) { String r; try { r = String.valueOf(b.run()); } catch (Throwable e) { r = e + ""; for (Throwable c = e.getCause(); c != null; c = c.getCause()) r += " / " + c; } System.out.println(n + ": " + r); }
  static String name(Object v) { return v == null ? "null" : v.getClass().getSimpleName(); }
  public static void main(String[] args) throws Exception {
    Object[] arrays = {new boolean[] {true}, new byte[] {-1}, new char[] {'c'}, new short[] {-2}, new int[] {-3}, new long[] {-4}, new float[] {1.5f}, new double[] {2.5}, new String[] {"s"}, new Object[] {1}, new int[][] {{1}}, null, "none"};
    Object[] values = {null, true, (byte) 1, 'x', (short) 2, 3, 4L, 5f, 6d, "s", new int[] {1}, new Object()};
    for (Object a : arrays) for (int i : new int[] {0, 1, -1}) { String n = name(a) + "[" + i + "]";
      p(n + " get", () -> { Object r = Array.get(a, i); return name(r) + (r instanceof int[] ? "" : r); }); p(n + " getBoolean", () -> Array.getBoolean(a, i)); p(n + " getByte", () -> Array.getByte(a, i)); p(n + " getChar", () -> Array.getChar(a, i)); p(n + " getShort", () -> Array.getShort(a, i)); p(n + " getInt", () -> Array.getInt(a, i)); p(n + " getLong", () -> Array.getLong(a, i)); p(n + " getFloat", () -> Array.getFloat(a, i)); p(n + " getDouble", () -> Array.getDouble(a, i));
      for (Object v : values) p(n + " set " + name(v), () -> { Array.set(a, i, v); Object r = Array.get(a, i); return r == v ? "same" : r; });
      p(n + " setBoolean", () -> { Array.setBoolean(a, i, false); return Array.get(a, i); }); p(n + " setByte", () -> { Array.setByte(a, i, (byte) 21); return Array.get(a, i); }); p(n + " setChar", () -> { Array.setChar(a, i, 'q'); return Array.get(a, i); }); p(n + " setShort", () -> { Array.setShort(a, i, (short) 22); return Array.get(a, i); }); p(n + " setInt", () -> { Array.setInt(a, i, 23); return Array.get(a, i); }); p(n + " setLong", () -> { Array.setLong(a, i, 24); return Array.get(a, i); }); p(n + " setFloat", () -> { Array.setFloat(a, i, 25); return Array.get(a, i); }); p(n + " setDouble", () -> { Array.setDouble(a, i, 26); return Array.get(a, i); });
      if (i == 0) p(n + " length", () -> Array.getLength(a)); }
    for (Class<?> t : new Class<?>[] {boolean.class, byte.class, char.class, short.class, int.class, long.class, float.class, double.class, String.class, int[].class, String[][].class, void.class, null, List.class}) { String n = t == null ? "null" : t.getName();
      for (int k : new int[] {0, 2, -1}) p("new " + n + " " + k, () -> { Object r = Array.newInstance(t, k); return r.getClass().getName() + Array.getLength(r); });
      for (int[] k : new int[][] {{}, {1}, {2, 0}, {1, 2, 3}, {0, -1}, {-1, 0}, {1, -7}, null, new int[254], new int[255], new int[256]}) p("new " + n + " " + (k == null || k.length < 5 ? Arrays.toString(k) : k.length + " dimensions"), () -> { Object r = Array.newInstance(t, k); return r.getClass().getName().replaceAll("\\[{9,}", "[[..") + r.getClass().getName().length() + (r instanceof Object[] ? k.length > 5 ? "" : Arrays.deepToString((Object[]) r) : ""); }); } } }
