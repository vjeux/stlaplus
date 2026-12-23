package tlc2.overrides;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
@SuppressWarnings("ClassExplicitlyAnnotation")
final class TLAPlusOperator_Values implements TLAPlusOperator {
  private final String identifier;
  private final String module;
  private final int minLevel;
  private final boolean warn;
  TLAPlusOperator_Values(String identifier, String module, int minLevel, boolean warn) { this.identifier = identifier; this.module = module; this.minLevel = minLevel; this.warn = warn; }
  public String identifier() { return identifier; }
  public String module() { return module; }
  public int minLevel() { return minLevel; }
  public boolean warn() { return warn; }
  public Class<? extends Annotation> annotationType() { return TLAPlusOperator.class; }
}
