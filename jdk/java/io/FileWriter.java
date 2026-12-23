package java.io;

import java.nio.charset.Charset;

public class FileWriter extends OutputStreamWriter {
  public FileWriter(String f) throws IOException { super(new FileOutputStream(f)); }
  public FileWriter(String f, boolean append) throws IOException { super(new FileOutputStream(f, append)); }
  public FileWriter(File f) throws IOException { super(new FileOutputStream(f)); }
  public FileWriter(File f, boolean append) throws IOException { super(new FileOutputStream(f, append)); }
  public FileWriter(File f, Charset c) throws IOException { super(new FileOutputStream(f), c); }
}
