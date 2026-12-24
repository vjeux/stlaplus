package java.util.jar;

import java.io.*;

public class Manifest {
  private final Attributes main = new Attributes();
  public Manifest() {}
  public Manifest(InputStream in) throws IOException {
    BufferedReader r = new BufferedReader(new InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
    String last = null;
    for (String l; (l = r.readLine()) != null && !l.isEmpty(); ) {
      if (l.startsWith(" ") && last != null) { main.putValue(last, main.getValue(last) + l.substring(1)); continue; }
      int i = l.indexOf(": ");
      if (i < 0) throw new IOException("invalid header field");
      main.putValue(last = l.substring(0, i), l.substring(i + 2));
    }
  }
  public Attributes getMainAttributes() { return main; }
}
