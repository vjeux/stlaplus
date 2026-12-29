package ch.qos.logback.core.encoder;

import ch.qos.logback.core.Layout;
import ch.qos.logback.core.spi.ContextAwareBase;

public final class LayoutWrappingEncoder<E> extends ContextAwareBase implements Encoder<E> {
  private Layout<E> layout;
  public void setLayout(Layout<E> l) { layout = l; }
  public byte[] encode(E e) { return layout.doLayout(e).getBytes(); }
}
