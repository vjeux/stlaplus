package org.junit.runners;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.ExternalResource;
import org.junit.runner.*;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.model.InitializationError;

/** Runs the methods with `@Test` in the order that JUnit 4 uses: by the hash code of the name. */
public class BlockJUnit4ClassRunner extends Runner {
  protected final Class<?> type;
  public BlockJUnit4ClassRunner(Class<?> c) throws InitializationError { type = c; }
  @Override public Description getDescription() { return Description.of(type); }

  /** The methods with an annotation, those of superclasses last, without the overridden ones. */
  static List<Method> methods(Class<?> c, Class<? extends Annotation> a) {
    List<Method> r = new ArrayList<>();
    for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
      Method[] all = k.getDeclaredMethods();
      Arrays.sort(all, (x, y) -> { int i = x.getName().hashCode(), j = y.getName().hashCode(); return i != j ? (i < j ? -1 : 1) : x.toString().compareTo(y.toString()); });
      for (Method m : all) {
        if (m.isBridge() || m.getAnnotation(a) == null && !old(m, a)) continue;
        boolean hidden = false;
        for (Method s : r) hidden |= s.getName().equals(m.getName()) && Arrays.equals(s.getParameterTypes(), m.getParameterTypes());
        if (!hidden) r.add(m);
      }
    }
    return r;
  }
  /** The conventions of JUnit 3. */
  private static boolean old(Method m, Class<?> a) {
    if (!junit.framework.TestCase.class.isAssignableFrom(m.getDeclaringClass())) return false;
    String n = m.getName();
    return a == Before.class && n.equals("before") || a == After.class && n.equals("after") || a == Test.class && n.startsWith("test") && m.getParameterCount() == 0 && Modifier.isPublic(m.getModifiers());
  }
  static Throwable call(Method m, Object o) {
    try { m.setAccessible(true); m.invoke(o); return null; } catch (InvocationTargetException e) { return e.getCause(); } catch (Throwable e) { return e; }
  }

  protected Object create() throws Throwable {
    try { Constructor<?> c = type.getDeclaredConstructor(); c.setAccessible(true); return c.newInstance(); } catch (InvocationTargetException e) { throw e.getCause(); }
  }
  protected String suffix() { return ""; }

  @Override public void run(RunNotifier n) {
    if (type.getAnnotation(Ignore.class) != null) { n.ignored(type.getName(), type.getAnnotation(Ignore.class).value()); return; }
    Throwable e = null;
    List<Method> before = methods(type, BeforeClass.class);
    Collections.reverse(before);
    for (Method m : before) if (e == null) e = call(m, null);
    if (e == null) tests(n); else report(n, type.getName(), e);
    for (Method m : methods(type, AfterClass.class)) { e = call(m, null); if (e != null) report(n, type.getName(), e); }
  }
  private static void report(RunNotifier n, String name, Throwable e) { if (e instanceof AssumptionViolatedException) n.assumed(name, e); else n.failed(name, e); }

  protected void tests(RunNotifier n) {
    for (Method m : methods(type, Test.class)) {
      String name = m.getName() + suffix() + "(" + type.getName() + ")";
      Ignore i = m.getAnnotation(Ignore.class);
      if (i != null) { n.ignored(name, i.value()); continue; }
      Throwable e = one(m);
      if (e == null) n.passed(name); else report(n, name, e);
    }
  }

  /** Runs one test with everything around it, and answers what went wrong. */
  private Throwable one(Method m) {
    Object o;
    try { o = create(); } catch (Throwable e) { return e; }
    List<ExternalResource> rules = new ArrayList<>();
    Throwable e = null;
    try {
      for (Class<?> k = type; k != null && k != Object.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) if (f.getAnnotation(Rule.class) != null) { f.setAccessible(true); rules.add((ExternalResource) f.get(o)); }
      for (ExternalResource r : rules) r.open();
    } catch (Throwable x) { e = x; }
    if (e == null) {
      List<Method> before = methods(type, Before.class);
      Collections.reverse(before);
      for (Method b : before) if (e == null) e = call(b, o);
      if (e == null) {
        e = call(m, o);
        Test t = m.getAnnotation(Test.class);
        Class<? extends Throwable> x = t == null ? Test.None.class : t.expected();
        if (x != Test.None.class) {
          if (e == null) e = new AssertionError("Expected exception: " + x.getName());
          else if (x.isInstance(e)) e = null;
          else if (!(e instanceof AssumptionViolatedException)) e = new Exception("Unexpected exception, expected<" + x.getName() + "> but was<" + e.getClass().getName() + ">", e);
        }
      }
      for (Method a : methods(type, After.class)) { Throwable x = call(a, o); if (e == null) e = x; }
    }
    for (ExternalResource r : rules) r.close();
    return e;
  }
}
