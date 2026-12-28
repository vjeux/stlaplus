import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;

/**
 * Indexes: whether `tlc2.tool.impl.Overrides` knows the right modules for TLC's own classes: `java -cp CLASSES:tla2tools.jar tests/user/Indexes.java`, where CLASSES has the classes of overlay/. A class that is missing there would only cost time, but a module that is missing would leave an operator without its
 * Java code, and with a warning somebody could tell.
 */
public class Indexes {
  public static void main(String[] a) throws Exception {
    Method m = Class.forName("tlc2.tool.impl.Overrides").getDeclaredMethod("modules", Class.class); m.setAccessible(true); int bad = 0, n = 0;
    for (Class<?> c : new tlc2.module.TLCBuiltInOverrides().get()) {
      Set<String> has = new TreeSet<>(); boolean warns = false;
      for (Method q : c.getDeclaredMethods()) for (Annotation t : q.getAnnotations()) if (List.of("Evaluation", "TLAPlusOperator", "TLAPlusCallable").contains(t.annotationType().getSimpleName())) { has.add((String) t.annotationType().getMethod("module").invoke(t)); warns |= (Boolean) t.annotationType().getMethod("warn").invoke(t); }
      String[] w = (String[]) m.invoke(null, c); Set<String> said = w == null ? null : new TreeSet<>(List.of(w)); boolean ok = said == null || said.equals(has) && !warns; n++; if (!ok) bad++; System.out.println((ok ? "right " : "WRONG ") + c.getSimpleName() + " " + has + (warns ? " with a warning" : "") + (said == null ? ", not known" : ""));
    }
    System.out.println(n - bad + " right, " + bad + " wrong"); if (bad > 0) System.exit(1);
  }
}
