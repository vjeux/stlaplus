package java.lang;

public interface ProcessHandle {
  long pid();
  static ProcessHandle current() { return () -> Sys.getpid(); }
}
