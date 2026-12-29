package org.slf4j;

import ch.qos.logback.classic.LoggerContext;

/** There is one context for the whole program, Logback's. */
public final class LoggerFactory {
  private static final LoggerContext CONTEXT = new LoggerContext();
  private LoggerFactory() { }
  public static ILoggerFactory getILoggerFactory() { return CONTEXT; }
  public static Logger getLogger(String name) { return CONTEXT.getLogger(name); }
  public static Logger getLogger(Class<?> c) { return CONTEXT.getLogger(c.getName()); }
}
