package junit.framework;

/** Tests in the style of JUnit 3: all public methods that begin with "test". */
public abstract class TestCase extends org.junit.Assert {
  private String name;
  public TestCase() {}
  public TestCase(String name) { this.name = name; }
  public String getName() { return name; }
  protected void setUp() throws Exception {}
  protected void tearDown() throws Exception {}
  public final void before() throws Exception { setUp(); }
  public final void after() throws Exception { tearDown(); }
}
