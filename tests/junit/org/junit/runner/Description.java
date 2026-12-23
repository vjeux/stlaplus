package org.junit.runner;

public class Description {
  private final String name;
  Description(String name) { this.name = name; }
  public static Description of(Class<?> c) { return new Description(c.getName()); }
  public String getDisplayName() { return name; }
  @Override public String toString() { return name; }
}
