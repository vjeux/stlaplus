package java.nio.file;

import java.io.*;

public interface DirectoryStream<T> extends Closeable, Iterable<T> {
  @FunctionalInterface interface Filter<T> { boolean accept(T t) throws IOException; }
}
