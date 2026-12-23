package tlc2.overrides;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
@SuppressWarnings("ClassExplicitlyAnnotation")
final class TLAPlusCallable_Values implements TLAPlusCallable {
  private final String definition;
  private final String module;
  private final int minLevel;
  private final boolean warn;
  TLAPlusCallable_Values(String definition, String module, int minLevel, boolean warn) { this.definition = definition; this.module = module; this.minLevel = minLevel; this.warn = warn; }
  public String definition() { return definition; }
  public String module() { return module; }
  public int minLevel() { return minLevel; }
  public boolean warn() { return warn; }
  public Class<? extends Annotation> annotationType() { return TLAPlusCallable.class; }
}
