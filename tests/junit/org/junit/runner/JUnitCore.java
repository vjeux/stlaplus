package org.junit.runner;

import java.lang.reflect.Method;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.*;

/** `JUnitCore CLASS...` runs the tests of these classes. */
public class JUnitCore {
  public static void main(String[] args) throws Exception {
    // Tests replace System.out.
    RunNotifier n = new RunNotifier(System.out);
    for (String a : args) {
      Class<?> c = Class.forName(a);
      boolean many = false;
      for (Class<?> k = c; k != null; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) many |= m.getAnnotation(Parameterized.Parameters.class) != null;
      (many ? new Parameterized(c) : new BlockJUnit4ClassRunner(c)).run(n);
    }
    System.exit(n.end() ? 0 : 1);
  }
}
