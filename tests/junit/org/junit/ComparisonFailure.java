package org.junit;

/** Two strings that differ. The message shows the part that is different. */
public class ComparisonFailure extends AssertionError {
  private final String expected, actual;
  public ComparisonFailure(String m, String expected, String actual) { super(m); this.expected = expected; this.actual = actual; }
  public String getExpected() { return expected; }
  public String getActual() { return actual; }
  @Override public String getMessage() {
    String m = super.getMessage();
    int n = Math.min(expected.length(), actual.length()), a = 0, z = 0;
    while (a < n && expected.charAt(a) == actual.charAt(a)) a++;
    while (z < n - a && expected.charAt(expected.length() - 1 - z) == actual.charAt(actual.length() - 1 - z)) z++;
    String before = a <= 20 ? expected.substring(0, a) : "..." + expected.substring(a - 20, a), tail = expected.substring(expected.length() - z), after = z <= 20 ? tail : tail.substring(0, 20) + "...";
    return Assert.format(m, before + "[" + expected.substring(a, expected.length() - z) + "]" + after, before + "[" + actual.substring(a, actual.length() - z) + "]" + after);
  }
}
