package java.lang;

import java.io.*;
import java.util.*;

public final class ProcessBuilder {
  private List<String> command;
  private File dir;
  private Map<String, String> env;
  private boolean merge, inherit;

  public ProcessBuilder(List<String> c) { command = Objects.requireNonNull(c); }
  public ProcessBuilder(String... c) { command = new ArrayList<>(Arrays.asList(c)); }
  public List<String> command() { return command; }
  public ProcessBuilder command(List<String> c) { command = c; return this; }
  public Map<String, String> environment() { if (env == null) env = new HashMap<>(System.getenv()); return env; }
  public File directory() { return dir; }
  public ProcessBuilder directory(File d) { dir = d; return this; }
  public ProcessBuilder redirectErrorStream(boolean m) { merge = m; return this; }
  public ProcessBuilder inheritIO() { inherit = true; return this; }

  public Process start() throws IOException {
    if (command.isEmpty()) throw new IndexOutOfBoundsException("Index 0 out of bounds for length 0");
    ByteArrayOutputStream a = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
    for (String s : command) { a.writeBytes(Host.bytes(s)); a.write(0); }
    for (Map.Entry<String, String> x : environment().entrySet()) { e.writeBytes(System.raw(x.getKey())); e.write('='); e.writeBytes(System.raw(x.getValue())); e.write(0); }
    int[] fds = {inherit ? 1 : 0, merge ? 1 : 0, 0};
    int pid = Sys.spawn(a.toByteArray(), e.toByteArray(), Host.zero(Host.bytes(dir == null ? "" : dir.getPath())), fds);
    if (pid < 0) {
      IOException x = new IOException("Exec failed, error: " + -pid + " (" + Sys.error(pid) + ") ");
      throw new IOException("Cannot run program \"" + command.get(0) + "\"" + (dir == null ? "" : " (in directory \"" + dir + "\")") + ": " + x.getMessage(), x);
    }
    if (inherit) return new Process(pid, OutputStream.nullOutputStream(), InputStream.nullInputStream(), InputStream.nullInputStream());
    return new Process(pid, new BufferedOutputStream(new FileOutputStream(new FileDescriptor(fds[0]))), new BufferedInputStream(new FileInputStream(new FileDescriptor(fds[1]))),
        merge ? InputStream.nullInputStream() : new FileInputStream(new FileDescriptor(fds[2])));
  }
}
