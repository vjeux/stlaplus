package ch.qos.logback.core.encoder;

public interface Encoder<E> { byte[] encode(E e); }
