package tlc2.overrides;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
@SuppressWarnings("ClassExplicitlyAnnotation")
final class Evaluation_Values implements Evaluation {
  private final String definition;
  private final String module;
  private final int minLevel;
  private final boolean warn;
  private final boolean silent;
  private final int priority;
  Evaluation_Values(String definition, String module, int minLevel, boolean warn, boolean silent, int priority) { this.definition = definition; this.module = module; this.minLevel = minLevel; this.warn = warn; this.silent = silent; this.priority = priority; }
  public String definition() { return definition; }
  public String module() { return module; }
  public int minLevel() { return minLevel; }
  public boolean warn() { return warn; }
  public boolean silent() { return silent; }
  public int priority() { return priority; }
  public Class<? extends Annotation> annotationType() { return Evaluation.class; }
}
