package java.lang.annotation;

public class IncompleteAnnotationException extends RuntimeException {
  private final Class<? extends Annotation> annotationType;
  private final String elementName;
  public IncompleteAnnotationException(Class<? extends Annotation> t, String n) { super(t.getName() + " missing element " + n); annotationType = t; elementName = n; }
  public Class<? extends Annotation> annotationType() { return annotationType; }
  public String elementName() { return elementName; }
}
