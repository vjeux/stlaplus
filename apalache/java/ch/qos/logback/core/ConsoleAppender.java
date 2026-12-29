package ch.qos.logback.core;

import java.io.IOException;
import java.io.OutputStream;

/** To the standard output, whatever stream that is at the moment. */
public final class ConsoleAppender<E> extends OutputStreamAppender<E> {
  public void start() {
    out = new OutputStream() {
      @Override public void write(int b) throws IOException { System.out.write(b); }
      @Override public void write(byte[] b) throws IOException { System.out.write(b); }
      @Override public void write(byte[] b, int off, int n) throws IOException { System.out.write(b, off, n); }
      @Override public void flush() { System.out.flush(); }
    };
    super.start();
  }
}
