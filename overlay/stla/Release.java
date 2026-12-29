package stla;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Which release of the CommunityModules the user has, where the program has one class for two of them, and these do something different. */
public final class Release {
  private Release() { }
  private static final String IO = "tlc2/overrides/IOUtils.class";
  private static Boolean overflows;
  /** Whether `Serialize` and `Deserialize` of the module IOUtils report a stack overflow as an error of theirs, as they do since 202612160103. Else it ends the run. The user's class file has the name of what it catches. */
  public static synchronized boolean overflows() {
    if (overflows == null) try (InputStream in = ClassLoader.getSystemResourceAsStream(IO)) { overflows = in == null || new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains("java/lang/StackOverflowError"); } catch (IOException e) { overflows = true; }
    return overflows;
  }
}
