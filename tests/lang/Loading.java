import java.lang.reflect.*;

/** Looking at the members of a class loads the classes in their signatures, but does not start them. */
public class Loading {
  static class A { static { System.out.println("A starts"); } int n; }
  static class B { static { System.out.println("B starts"); } }
  static class C extends RuntimeException { static { System.out.println("C starts"); } }
  static class Uses {
    static { System.out.println("Uses starts"); }
    A field;
    static B[] fields;
    Uses() { }
    Uses(A a, int n) { }
    static B make(A a, B[] b, int[][] c) throws C { return null; }
  }
  public static void main(String[] args) throws Exception {
    Class<?> c = Class.forName("Loading$Uses", false, Loading.class.getClassLoader());
    for (Method m : c.getDeclaredMethods()) System.out.println(m.getName() + " " + m.getReturnType() + " " + m.getParameterTypes().length + " " + m.getParameterTypes()[1] + " " + m.getExceptionTypes()[0]);
    System.out.println(c.getDeclaredFields().length + " " + c.getDeclaredField("field").getType() + " " + c.getDeclaredField("fields").getType());
    System.out.println(c.getDeclaredConstructors().length + " " + c.getDeclaredConstructor(A.class, int.class).getParameterTypes()[0]);
    System.out.println("nothing has started");
    Object a = Array.newInstance(A.class, 2);
    System.out.println(Array.getLength(a) + " " + Class.forName("[LLoading$B;"));
    c.getDeclaredField("fields").get(null);
    c.getDeclaredMethod("make", A.class, B[].class, int[][].class).invoke(null, null, null, null);
    System.out.println(new A().n);
  }
}
