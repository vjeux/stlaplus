package com.google.inject;

/** The right side of `bind`. */
public final class Binding<T> {
  private final Injector injector;
  private final Class<?> key;
  Binding(Injector i, Class<?> k) { injector = i; key = k; }
  public void toInstance(T t) { injector.values.put(key, t); }
  public Binding<T> to(Class<? extends T> c) { injector.classes.put(key, c); return this; }
  public Binding<T> toProvider(Class<?> c) { injector.providers.put(key, c); return this; }
}
