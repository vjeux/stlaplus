package org.junit;

public class AssumptionViolatedException extends RuntimeException {
  public AssumptionViolatedException(String m) { super(m); }
  public AssumptionViolatedException(String m, Throwable t) { super(m, t); }
}
