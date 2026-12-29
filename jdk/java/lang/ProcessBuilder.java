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
  /** Windows gives a program one line, not a list of words. Like Java, this puts quotes around a word that is empty or has white space in it, unless there are some already. Quotes inside stay as they are, so the program may find other words than these. */
  private static String line(List<String> c) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < c.size(); i++) {
      String w = i == 0 ? new File(c.get(0)).getPath() : c.get(i);
      if (i > 0) b.append(' ');
      boolean plain = !w.isEmpty();
      for (int k = 0; k < w.length(); k++) plain &= w.charAt(k) > ' ';
      if (plain || w.length() > 1 && w.startsWith("\"") && w.endsWith("\"")) { b.append(w); continue; }
      int k = w.length();
      while (k > 0 && w.charAt(k - 1) == '\\') k--;
      b.append('"').append(w).append(w, k, w.length()).append('"');
    }
    return b.toString();
  }
  /** Where the system found a program. */
  private static String found(String name) {
    String path = System.getenv("PATH");
    if (name.indexOf('/') < 0) for (String d : (path == null ? "/bin:/usr/bin" : path).split(":", -1)) { String f = (d.isEmpty() ? "." : d) + "/" + name; if (Sys.access(Host.zero(Host.bytes(f)), 1) == 0 && !new File(f).isDirectory()) return f; }
    return name;
  }

  public Process start() throws IOException {
    if (command.isEmpty()) throw new IndexOutOfBoundsException("Index 0 out of bounds for length 0");
    if (Sys.windows()) for (String c : command) if (c.indexOf('\0') >= 0) throw new IOException("invalid null character in command");
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    // Windows wants the variables in order.
    Map<String, String> all = environment();
    if (Sys.windows()) { List<String> l = new ArrayList<>(all.keySet()); l.sort(String.CASE_INSENSITIVE_ORDER); Map<String, String> m = new LinkedHashMap<>(); for (String k : l) m.put(k, all.get(k)); all = m; }
    for (Map.Entry<String, String> x : all.entrySet()) { e.writeBytes(System.raw(x.getKey())); e.write('='); e.writeBytes(System.raw(x.getValue())); e.write(0); }
    int[] fds = {inherit ? 1 : input ? 2 : 0, merge ? 1 : 0, 0};
    int pid = spawn(Sys.windows() ? List.of(line(command)) : command, e.toByteArray(), fds);
    // The system knows no such program: it is a text for the shell.
    if (pid == -8) { List<String> l = new ArrayList<>(command); l.set(0, found(command.get(0))); l.add(0, "/bin/sh"); pid = spawn(l, e.toByteArray(), fds); }
    if (pid < 0) {
      IOException x = new IOException(Sys.windows() ? "CreateProcess error=" + (-pid - 10000) + ", " + Sys.error(pid) : "Exec failed, error: " + -pid + " (" + Sys.error(pid) + ") ");
      throw new IOException("Cannot run program \"" + command.get(0) + "\"" + (dir == null ? "" : " (in directory \"" + dir + "\")") + ": " + x.getMessage(), x);
    }
    if (inherit) return new Process(pid, OutputStream.nullOutputStream(), InputStream.nullInputStream(), InputStream.nullInputStream());
    return new Process(pid, input ? OutputStream.nullOutputStream() : new BufferedOutputStream(new FileOutputStream(new FileDescriptor(fds[0]))), new BufferedInputStream(new FileInputStream(new FileDescriptor(fds[1]))),
        merge ? InputStream.nullInputStream() : new FileInputStream(new FileDescriptor(fds[2])));
  }
}
