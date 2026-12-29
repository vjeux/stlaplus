package stla;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import tlc2.value.impl.RecordValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.Value;

/**
 * The layout of a graph for the module SVG of the CommunityModules. It needs two libraries that are no part of this program, so the class behind it comes from the class path of the user, as in Java, and the interpreter runs it.
 */
public final class Graph {
  private Graph() { }
  private static final String CLASS = "tlc2.overrides.SVG$JUngraph";
  /** Java asks for this class before it runs anything in there. So its name is the one in the error if the libraries are missing. */
  private static final String FIRST = "org.jgrapht.GraphType";
  private static Method graph;
  private static synchronized Method graph() {
    String name = FIRST;
    try {
      if (graph == null) { Class.forName(name, false, Graph.class.getClassLoader()); name = CLASS; Method m = Class.forName(CLASS).getDeclaredMethod("toGraph", SetEnumValue.class, SetEnumValue.class, RecordValue.class); m.setAccessible(true); graph = m; }
      return graph;
    } catch (ClassNotFoundException e) { throw new NoClassDefFoundError(name.replace('.', '/')); } catch (NoSuchMethodException e) { throw new NoSuchMethodError(e.getMessage()); }
  }
  public static Value of(SetEnumValue nodes, SetEnumValue edges, RecordValue opts) throws Exception {
    try { return (Value) graph().invoke(null, nodes, edges, opts); } catch (InvocationTargetException e) { if (e.getCause() instanceof Error) throw (Error) e.getCause(); throw (Exception) e.getCause(); }
  }
}
