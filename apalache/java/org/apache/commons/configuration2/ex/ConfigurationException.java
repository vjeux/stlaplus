package org.apache.commons.configuration2.ex;

public class ConfigurationException extends Exception {
  private static final long serialVersionUID = -1316746661346991484L;
  public ConfigurationException(String m) { super(m); }
  public ConfigurationException(String m, Throwable c) { super(m, c); }
}
