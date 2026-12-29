package org.junit.runners;

import java.lang.annotation.*;
import java.lang.reflect.*;
import java.text.MessageFormat;
import java.util.*;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.model.InitializationError;

/** Runs a class once for each set of parameters. The fields for them can also be in a class above. */
public class Parameterized extends BlockJUnit4ClassRunner {
  @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Parameters { String name() default "{index}"; }
  @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.FIELD) public @interface Parameter { int value() default 0; }

  static final class Parameters_Values implements Parameters {
    private final String name;
    Parameters_Values(String name) { this.name = name; }
    public String name() { return name; }
    public Class<? extends Annotation> annotationType() { return Parameters.class; }
  }
  static final class Parameter_Values implements Parameter {
    private final int value;
    Parameter_Values(int value) { this.value = value; }
    public int value() { return value; }
    public Class<? extends Annotation> annotationType() { return Parameter.class; }
  }

  private Object[] values;
  private String suffix = "";
  public Parameterized(Class<?> c) throws InitializationError { super(c); }
  @Override protected String suffix() { return suffix; }
  @Override protected Object create() throws Throwable {
    try {
      List<Field> fields = new ArrayList<>();
      for (Class<?> c = type; c != null; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getAnnotation(Parameter.class) != null) fields.add(f);
      if (fields.isEmpty()) {
        for (Constructor<?> c : type.getDeclaredConstructors()) if (c.getParameterTypes().length == values.length) { c.setAccessible(true); return c.newInstance(values); }
        throw new InitializationError("no constructor with " + values.length + " parameters");
      }
      Object o = super.create();
      for (Field f : fields) { f.setAccessible(true); f.set(o, values[f.getAnnotation(Parameter.class).value()]); }
      return o;
    } catch (InvocationTargetException e) { throw e.getCause(); }
  }
  @Override protected void tests(RunNotifier n) {
    Object all;
    String name;
    try {
      Method m = methods(type, Parameters.class).get(0);
      name = m.getAnnotation(Parameters.class).name();
      m.setAccessible(true);
      all = m.invoke(null);
    } catch (InvocationTargetException e) { n.failed(type.getName(), e.getCause()); return; } catch (Exception e) { n.failed(type.getName(), e); return; }
    if (all instanceof Object[]) all = Arrays.asList((Object[]) all);
    int i = 0;
    for (Object o : (Iterable<?>) all) {
      values = o instanceof Object[] ? (Object[]) o : new Object[] {o};
      suffix = "[" + MessageFormat.format(name.replaceAll("\\{index\\}", Integer.toString(i++)), values) + "]";
      super.tests(n);
    }
  }
}
