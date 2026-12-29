package com.google.inject;

import java.util.HashMap;
import java.util.Map;

/** Makes objects with what their constructors want. Guice reads that from the classes; here `Factories`, which comes from the same annotations, says it. */
public final class Injector {
  final Map<Class<?>, Object> values = new HashMap<>();
  final Map<Class<?>, Class<?>> classes = new HashMap<>(), providers = new HashMap<>();
  private final Map<Class<?>, Object> single = new HashMap<>();

  @SuppressWarnings("unchecked") public <T> T getInstance(Class<T> c) { return (T) get(c); }

  public Object get(Class<?> c) {
    Object v = values.get(c); if (v != null) return v;
    Class<?> p = providers.get(c); if (p != null) return ((Provider<?>) get(p)).get();
    Class<?> d = classes.get(c); if (d != null && d != c) return get(d);
    v = single.get(c); if (v != null) return v;
    v = tojava.Factories.make(c, this); if (v == null) throw new IllegalStateException("No implementation for " + c.getName() + " was bound.");
    if (tojava.Factories.single(c)) single.put(c, v);
    return v;
  }
}
