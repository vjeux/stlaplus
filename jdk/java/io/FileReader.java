package java.io;

import java.nio.charset.Charset;

public class FileReader extends InputStreamReader {
  public FileReader(String f) throws FileNotFoundException { super(new FileInputStream(f)); }
  public FileReader(File f) throws FileNotFoundException { super(new FileInputStream(f)); }
  public FileReader(File f, Charset c) throws IOException { super(new FileInputStream(f), c); }
  public FileReader(String f, Charset c) throws IOException { super(new FileInputStream(f), c); }
}
