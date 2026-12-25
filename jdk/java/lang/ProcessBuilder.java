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
  public ProcessBuilder directory(File directory) { dir = directory; return this; }
  public ProcessBuilder redirectErrorStream(boolean m) { merge = m; return this; }
  public ProcessBuilder inheritIO() { inherit = true; return this; }
  /** Where a stream of the child comes from or goes to. */
  public static final class Redirect {
    private Redirect() {}
    public static final Redirect PIPE = new Redirect(), INHERIT = new Redirect();
  }
  private boolean input;
  public ProcessBuilder redirectInput(Redirect source) { input = source == Redirect.INHERIT; return this; }

  private int spawn(List<String> c, byte[] env, int[] fds) { ByteArrayOutputStream a = new ByteArrayOutputStream(); for (String s : c) { a.writeBytes(Host.bytes(s)); a.write(0); } return Sys.spawn(a.toByteArray(), env, Host.zero(Host.bytes(dir == null ? "" : dir.getPath())), fds); }
  /** Where the system found a program. */
  private static String found(String name) {
    String path = System.getenv("PATH");
    if (name.indexOf('/') < 0) for (String d : (path == null ? "/bin:/usr/bin" : path).split(":", -1)) { String f = (d.isEmpty() ? "." : d) + "/" + name; if (Sys.access(Host.zero(Host.bytes(f)), 1) == 0 && !new File(f).isDirectory()) return f; }
    return name;
  }

  public Process start() throws IOException {
    if (command.isEmpty()) throw new IndexOutOfBoundsException("Index 0 out of bounds for length 0");
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    for (Map.Entry<String, String> x : environment().entrySet()) { e.writeBytes(System.raw(x.getKey())); e.write('='); e.writeBytes(System.raw(x.getValue())); e.write(0); }
    int[] fds = {inherit ? 1 : input ? 2 : 0, merge ? 1 : 0, 0};
    int pid = spawn(command, e.toByteArray(), fds);
    // The system knows no such program: it is a text for the shell.
    if (pid == -8) { List<String> l = new ArrayList<>(command); l.set(0, found(command.get(0))); l.add(0, "/bin/sh"); pid = spawn(l, e.toByteArray(), fds); }
    if (pid < 0) {
      IOException x = new IOException("Exec failed, error: " + -pid + " (" + Sys.error(pid) + ") ");
      throw new IOException("Cannot run program \"" + command.get(0) + "\"" + (dir == null ? "" : " (in directory \"" + dir + "\")") + ": " + x.getMessage(), x);
    }
    if (inherit) return new Process(pid, OutputStream.nullOutputStream(), InputStream.nullInputStream(), InputStream.nullInputStream());
    return new Process(pid, input ? OutputStream.nullOutputStream() : new BufferedOutputStream(new FileOutputStream(new FileDescriptor(fds[0]))), new BufferedInputStream(new FileInputStream(new FileDescriptor(fds[1]))),
        merge ? InputStream.nullInputStream() : new FileInputStream(new FileDescriptor(fds[2])));
  }
}
