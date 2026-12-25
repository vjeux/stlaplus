package javax.mail.internet;

import java.io.*;

public class MimeMultipart extends javax.mail.Multipart {
  private static int numbers;
  static synchronized int next() { return numbers++; }
  final String mark = "----=_Part_" + next() + "_" + System.identityHashCode(this) + "." + System.currentTimeMillis();
  void write(OutputStream o) throws IOException {
    for (javax.mail.BodyPart p : parts) { MimeMessage.line(o, "--" + mark); ((MimeBodyPart) p).write(o); MimeMessage.line(o, ""); }
    MimeMessage.line(o, "--" + mark + "--");
  }
}
