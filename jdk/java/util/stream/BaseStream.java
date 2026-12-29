package java.util.stream;

public interface BaseStream<T> extends AutoCloseable { void close(); java.util.Iterator<T> iterator(); }
