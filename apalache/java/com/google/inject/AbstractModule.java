package com.google.inject;

/** What Apalache uses of it: `bind(A).to(B)`, `toInstance` and `toProvider`. */
public abstract class AbstractModule implements Module {
  private Injector injector;
  public final void configure(Injector i) { injector = i; configure(); injector = null; }
  protected void configure() { }
  protected <T> Binding<T> bind(Class<T> c) { return new Binding<T>(injector, c); }
  protected <T> Binding<T> bind(TypeLiteral<T> t) { return new Binding<T>(injector, TypeLiteral.class); }
}
