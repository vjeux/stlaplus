package java.lang;

import java.io.*;
import java.util.concurrent.TimeUnit;

public class Process {
  private final int pid;
  private final OutputStream in;
  private final InputStream out, err;
  private int code = -1;
  private boolean done;

  Process(int pid, OutputStream in, InputStream out, InputStream err) { this.pid = pid; this.in = in; this.out = out; this.err = err; }
  public OutputStream getOutputStream() { return in; }
  public InputStream getInputStream() { return out; }
  public InputStream getErrorStream() { return err; }
  private synchronized boolean check() {
    if (done) return true;
    long r = Sys.waitpid(pid, false);
    if (r < 0) return false;
    code = (int) r;
    return done = true;
  }
  public int waitFor() throws InterruptedException { while (!check()) Thread.sleep(5); return code; }
  public boolean waitFor(long n, TimeUnit unit) throws InterruptedException {
    long end = System.nanoTime() + unit.toNanos(n);
    while (!check()) { if (System.nanoTime() >= end) return false; Thread.sleep(5); }
    return true;
  }
  public int exitValue() { if (!check()) throw new IllegalThreadStateException("process hasn't exited"); return code; }
  public boolean isAlive() { return !check(); }
  public void destroy() { if (!check()) Sys.kill(pid, 15); }
  public Process destroyForcibly() { if (!check()) Sys.kill(pid, 9); return this; }
  public long pid() { return pid; }
}
