import java.lang.reflect.*;
import java.util.*;

/**
 * What reflection says about classes, all of it and by name: `java Members CLASS...` prints each class's fields, methods and constructors, and then asks for each of them by its name and types, for names that are not there, and for the public ones of the classes above. The order of the members is the program's own, so Java's output is not the measure: compare two versions of the port, or sort.
 *
 * With `-` in front, only whether the questions by name give what the lists have: that has to hold in Java, too.
 */
public class Members {
  static int bad, asked;
  static void same(Object a, Object b, String what) { asked++; if (!Objects.equals(a, b)) { bad++; System.out.println("WRONG: " + what + ": " + a + " and " + b); } }
  interface Ask { Object get() throws Exception; }
  static Object of(Ask a) { try { return a.get(); } catch (Exception e) { return e.toString(); } }

  public static void main(String[] a) throws Exception {
    boolean quiet = a[0].equals("-"); ClassLoader l = Members.class.getClassLoader();
    for (String n : quiet ? Arrays.copyOfRange(a, 1, a.length) : a) {
      // A class can name others that are not there. Java says so when somebody asks for its members, and then there is nothing to compare.
      try { one(n, Class.forName(n, false, l), quiet); } catch (ClassNotFoundException | LinkageError e) { left++; System.out.println(n + ": " + e); }
    }
    System.out.println(asked + " asked by name, " + bad + " wrong, " + left + " classes left out"); System.exit(bad == 0 && asked > 0 ? 0 : 1);
  }
  static int left;
  static void one(String n, Class<?> c, boolean quiet) throws Exception {
      StringBuilder b = new StringBuilder(n).append('\n');
      for (Field f : c.getDeclaredFields()) { b.append("  F ").append(f).append(' ').append(Arrays.toString(f.getDeclaredAnnotations())).append('\n'); same(f, of(() -> c.getDeclaredField(f.getName())), "field"); }
      for (Method m : c.getDeclaredMethods()) { b.append("  M ").append(m).append(' ').append(Arrays.toString(m.getDeclaredAnnotations())).append(' ').append(Arrays.toString(m.getExceptionTypes())).append('\n'); Object o = of(() -> c.getDeclaredMethod(m.getName(), m.getParameterTypes())); if (!m.isBridge()) same(m, o, "method"); }
      for (Constructor<?> k : c.getDeclaredConstructors()) { b.append("  C ").append(k).append('\n'); same(k, of(() -> c.getDeclaredConstructor(k.getParameterTypes())), "constructor"); }
      // The first of the public ones with a name and types is what a question by name gives.
      Map<String, Field> first = new LinkedHashMap<>(); for (Field f : c.getFields()) first.putIfAbsent(f.getName(), f); for (Field f : first.values()) { b.append("  public F ").append(f).append('\n'); same(f, of(() -> c.getField(f.getName())), "public field"); }
      for (Method m : c.getMethods()) { b.append("  public M ").append(m).append('\n'); Object o = of(() -> c.getMethod(m.getName(), m.getParameterTypes())); asked++; if (!(o instanceof Method) || !((Method) o).getName().equals(m.getName()) || !Arrays.equals(((Method) o).getParameterTypes(), m.getParameterTypes())) { bad++; System.out.println("WRONG: public method: " + m + " and " + o); } }
      for (String no : new String[] {"", "nobody", "serialVersionUI", "serialVersionUIDs", "M", "-", "get "}) { b.append("  ").append(of(() -> c.getField(no))).append("  ").append(of(() -> c.getDeclaredMethod(no))).append("  ").append(of(() -> c.getMethod(no, String.class))).append('\n'); }
      b.append("  notes ").append(Arrays.toString(c.getDeclaredAnnotations())).append('\n'); if (!quiet) System.out.print(b);
  }
}
