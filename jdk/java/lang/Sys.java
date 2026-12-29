package java.lang;

/** System calls. A negative result is the error number, negated. */
public final class Sys {
  public static final int O_RDONLY = 0, O_WRONLY = 1, O_RDWR = 2, O_CREAT = 0x40, O_EXCL = 0x80, O_TRUNC = 0x200, O_APPEND = 0x400;
  /** Whether this is Windows. Files have names of another kind there, see `java.io.Drives`, and paths are given to the system in UTF-8. */
  @Fx("") public static native boolean windows();
  @Fx("vm io") public static native int open(byte[] path, int flags, int mode);
  @Fx("vm io") public static native int close(int fd);
  /** `file`: whether it is a file: then nobody has to wait for it. */
  @Fx("gc") public static native int read(int fd, byte[] b, int off, int n, boolean file);
  @Fx("gc") public static native int write(int fd, byte[] b, int off, int n);
  @Fx("vm io") public static native long seek(int fd, long at, int whence);
  @Fx("vm io") public static native int truncate(int fd, long n);
  @Fx("vm io") public static native int sync(int fd);
  /** Mode, size, modification time in milliseconds, inode, device, links, uid; answers 0 or an error. */
  @Fx("vm io") public static native int stat(byte[] path, long[] out, boolean follow);
  @Fx("vm io") public static native int fstat(int fd, long[] out);
  @Fx("vm io") public static native int access(byte[] path, int mode);
  @Fx("vm io") public static native int unlink(byte[] path);
  @Fx("vm io") public static native int rmdir(byte[] path);
  @Fx("vm io") public static native int mkdir(byte[] path, int mode);
  @Fx("vm io") public static native int rename(byte[] a, byte[] b);
  /** The same, but the new name may belong to another file, which is gone then. Only on Windows is that not always so. */
  @Fx("vm io") public static native int replace(byte[] a, byte[] b);
  /** What Windows says about a name: the whole path that it means (0), as Java's `getCanonicalPath` has it (1), or where the file really is (2), as text in UTF-8. Answers its length or an error. */
  @Fx("vm io") public static native int named(int what, byte[] path, byte[] out);
  @Fx("vm io") public static native int chmod(byte[] path, int mode);
  /** Raw directory entries, as many as fit. */
  @Fx("vm io") public static native int getdents(int fd, byte[] b);
  @Fx("vm io") public static native int getcwd(byte[] b);
  @Fx("vm io") public static native int readlink(byte[] path, byte[] b);
  @Fx("gc io") public static native byte[] environment();
  @Fx("io") public static native boolean isatty(int fd);
  @Fx("vm io") public static native int getpid();
  @Fx("vm io") public static native int processors();
  @Fx("vm io") public static native void exit(int code);
  @Fx("vm io") public static native int random(byte[] b);
  @Fx("vm") public static native long memory(int what);
  /** Whether the command line switches the assertions of a class on. */
  @Fx("vm") public static native boolean asserted(byte[] name);
  /** What the command line says besides properties, or null: a letter, and the text. */
  @Fx("gc") private static native byte[] told(int i);
  /** All texts with this letter in front. */
  public static java.util.List<String> all(char k) { java.util.List<String> l = new java.util.ArrayList<>(); byte[] b; for (int i = 0; (b = told(i)) != null; i++) if (b[0] == k) l.add(Host.text(b, 1, b.length - 1)); return l; }
  public static boolean says(char k) { return !all(k).isEmpty(); }
  /** How many words more the stack for references had when a stack of this thread was full, the last time. Below 0 if this thread is deeper now, or if no stack ever was full. */
  @Fx("th") static native int depth();
  /** Whether exceptions are to be written down. */
  @Fx("vm") public static native boolean logs();
  /** The i-th `-Dkey=value` of the command line, or null. */
  @Fx("gc") public static native byte[] option(int i);
  /** What the C library calls the user's locale for messages, the one for characters, and the encoding, each with a zero behind it. Answers their length; 0 if there is no such thing. */
  @Fx("vm io") static native int locale(byte[] out);
  /** The text for an error of the system, or of the resolver if `names`, in the user's language and encoding. Answers its length, or 0. */
  @Fx("vm io") private static native int message(int e, boolean names, byte[] out);

  // Sockets, processes.
  /** Addresses have 4 or 16 bytes; `out` gets the port and the size of the address. */
  @Fx("vm io") public static native int socket(int family, int type);
  @Fx("gc") public static native int connect(int fd, byte[] address, int port);
  @Fx("vm io") public static native int bind(int fd, byte[] address, int port);
  @Fx("vm io") public static native int listen(int fd, int backlog);
  @Fx("gc") public static native int accept(int fd, byte[] address, int[] out);
  @Fx("vm io") public static native int sockname(int fd, byte[] address, int[] out);
  /** Addresses of a name: for each one its size and up to 16 bytes. Answers their number, or an error of getaddrinfo below 0. */
  @Fx("gc") public static native int lookup(byte[] name, byte[] out);
  /** The name of an address, ended by a zero. */
  @Fx("gc") public static native int nameOf(byte[] address, byte[] out);
  @Fx("vm io") public static native int shutdown(int fd, int how);
  @Fx("vm io") public static native int setsockopt(int fd, int level, int name, int value);
  @Fx("gc") public static native int poll(int fd, int events, int ms);
  @Fx("gc") public static native int spawn(byte[] args, byte[] env, byte[] dir, int[] fds);
  /** The code that a program has ended with, or -1 while it runs. On Windows it has 32 bits. */
  @Fx("gc") public static native long waitpid(int pid, boolean block);
  @Fx("vm io") public static native int kill(int pid, int signal);
  /** Sets what a signal does: 0 what the system does with it, 1 nothing, 2 `nextSignal` answers it, 3 nothing, but only for this program and not for its children; -1 leaves it. Answers what it was, or below 0 if there are no signals. */
  @Fx("io") public static native int signal(int n, int kind);
  /** Waits for a signal. Answers its number, or below 0. */
  @Fx("gc") public static native int nextSignal();

  private static final String TEXTS = "1 Operation not permitted;2 No such file or directory;4 Interrupted system call;5 Input/output error;9 Bad file descriptor;"
      + "11 Resource temporarily unavailable;12 Cannot allocate memory;13 Permission denied;16 Device or resource busy;17 File exists;18 Invalid cross-device link;"
      + "20 Not a directory;21 Is a directory;22 Invalid argument;23 Too many open files in system;24 Too many open files;26 Text file busy;27 File too large;"
      + "28 No space left on device;29 Illegal seek;30 Read-only file system;32 Broken pipe;36 File name too long;39 Directory not empty;40 Too many levels of symbolic links;"
      + "98 Address already in use;99 Cannot assign requested address;101 Network is unreachable;103 Software caused connection abort;104 Connection reset by peer;"
      + "110 Connection timed out;111 Connection refused;113 No route to host;";
  /** The text of an error number. */
  public static String error(int e) {
    byte[] b = new byte[1024];
    int n = message(Math.abs(e), false, b);
    if (n > 0) return Host.text(b, 0, n);
    String k = ";" + Math.abs(e) + " ", t = ";" + TEXTS;
    int i = t.indexOf(k);
    return i < 0 ? "Unknown error " + Math.abs(e) : t.substring(i + k.length(), t.indexOf(";", i + 1));
  }
  /** Why the resolver does not know a name. */
  public static String unknown(int e) {
    byte[] b = new byte[1024];
    int n = e == 0 ? 0 : message(-Math.abs(e), true, b);
    return n > 0 ? Host.text(b, 0, n) : Math.abs(e) == 3 ? "Temporary failure in name resolution" : "Name or service not known";
  }
}
