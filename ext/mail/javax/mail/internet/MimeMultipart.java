package javax.mail.internet;

public class MimeMultipart extends javax.mail.Multipart {
  private static int count;
  void write(StringBuilder b) {
    String mark = "----=_Part_" + count++ + "_" + System.identityHashCode(this) + "." + System.currentTimeMillis();
    b.append("Content-Type: multipart/mixed; \r\n\tboundary=\"").append(mark).append("\"\r\n\r\n");
    for (javax.mail.BodyPart p : parts) { b.append("--").append(mark).append("\r\n"); ((MimeBodyPart) p).write(b); }
    b.append("--").append(mark).append("--\r\n");
  }
}
