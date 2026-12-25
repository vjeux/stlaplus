import java.io.*;
import java.net.*;

/** What reads and writes say when the other side has broken a connection off: the system sends a reset, not an end. The other side is a program of its own. Needs perl. */
public class Reset {
  static final String CLIENT = "use Socket; socket(S, PF_INET, SOCK_STREAM, 6); setsockopt(S, SOL_SOCKET, SO_LINGER, pack('ii', 1, 0)); connect(S, sockaddr_in($ARGV[0], inet_aton('127.0.0.1'))); syswrite(S, 'x'); select(undef, undef, undef, 0.2); close(S);";
  public static void main(String[] args) throws Exception {
    try (ServerSocket s = new ServerSocket(0)) {
      for (int k = 0; k < 3; k++) {
        Process p = new ProcessBuilder("perl", "-e", CLIENT, "" + s.getLocalPort()).start();
        Socket d = s.accept();
        System.out.println("first byte " + d.getInputStream().read());
        p.waitFor();
        Thread.sleep(200);
        if (k != 1) for (int i = 0; i < 3; i++) try { System.out.println("read " + d.getInputStream().read()); } catch (IOException e) { System.out.println("read: " + e); }
        if (k != 0) try { d.getOutputStream().write(1); System.out.println("written"); } catch (IOException e) { System.out.println("write: " + e); }
      }
    }
  }
}
