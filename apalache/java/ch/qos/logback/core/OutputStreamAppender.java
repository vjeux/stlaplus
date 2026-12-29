package ch.qos.logback.core;

import ch.qos.logback.core.encoder.Encoder;
import ch.qos.logback.core.filter.Filter;
import ch.qos.logback.core.spi.ContextAwareBase;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Writes each message at once. If that fails, it stops writing. */
public class OutputStreamAppender<E> extends ContextAwareBase implements Appender<E> {
  protected Encoder<E> encoder;
  protected OutputStream out;
  protected boolean started;
  private String name;
  private final List<Filter<E>> filters = new ArrayList<>();
  public void setName(String n) { name = n; }
  public String getName() { return name; }
  public void addFilter(Filter<E> f) { filters.add(f); }
  public void setEncoder(Encoder<E> e) { encoder = e; }
  public void start() { started = encoder != null && out != null; }
  public synchronized void doAppend(E e) {
    if (!started) return; for (Filter<E> f : filters) if (f.denies(e)) return;
    try { out.write(encoder.encode(e)); out.flush(); } catch (IOException x) { started = false; }
  }
}
