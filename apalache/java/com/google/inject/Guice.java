package com.google.inject;

/** Makes the injector. */
public final class Guice {
  private Guice() { }
  public static Injector createInjector(Module... l) { Injector i = new Injector(); for (Module m : l) m.configure(i); return i; }
}
