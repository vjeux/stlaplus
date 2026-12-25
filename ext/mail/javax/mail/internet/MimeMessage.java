package javax.mail.internet;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.mail.*;

/** A message that goes to the mail server of `mail.smtp.host`, without encryption. */
public class MimeMessage extends Message {
  private final Session session;
  private final List<InternetAddress> to = new ArrayList<>();
  private InternetAddress from;
  private MimeMultipart content;
  private String subject, date, id;
  public MimeMessage(Session s) { session = s; }
  public void setFrom(Address a) { from = (InternetAddress) a; }
  public void addRecipient(RecipientType t, Address a) { to.add((InternetAddress) a); }
  public void setSubject(String s) { subject = s == null ? null : Mime.subject(s); }
  public void setContent(Multipart m) { content = (MimeMultipart) m; }

  static void line(OutputStream o, String s) throws IOException { o.write((s + "\r\n").getBytes(StandardCharsets.UTF_8)); }
  private static String host() { try { return InetAddress.getLocalHost().getHostName(); } catch (UnknownHostException e) { return "localhost"; } }
  public void saveChanges() throws MessagingException {
    date = new SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z (z)", Locale.US).format(new Date());
    id = "<" + System.identityHashCode(new Object()) + "." + MimeMultipart.next() + "." + System.currentTimeMillis() + "@" + host() + ">";
  }
  public String[] getHeader(String k) throws MessagingException { String v = k.equalsIgnoreCase("Subject") ? subject : k.equalsIgnoreCase("Date") ? date : k.equalsIgnoreCase("Message-ID") ? id : null; return v == null ? null : new String[] {v.replaceFirst("^[ \t\r\n]+", "")}; }
  public void writeTo(OutputStream o) throws IOException, MessagingException {
    if (date == null) saveChanges();
    line(o, "Date: " + date);
    if (from != null) line(o, "From: " + from);
    StringBuilder b = new StringBuilder();
    for (InternetAddress a : to) b.append(b.length() == 0 ? "" : ", ").append(a);
    if (b.length() > 0) line(o, "To: " + b);
    line(o, "Message-ID: " + id);
    if (subject != null) line(o, "Subject: " + subject);
    line(o, "MIME-Version: 1.0");
    line(o, "Content-Type: multipart/mixed; \r\n\tboundary=\"" + content.mark + "\"");
    line(o, "");
    content.write(o);
  }

  private static String answer(BufferedReader in, char want) throws IOException, MessagingException {
    String l;
    do { l = in.readLine(); if (l == null) throw new MessagingException("[EOF]"); } while (l.length() > 3 && l.charAt(3) == '-');
    if (l.isEmpty() || l.charAt(0) != want) throw new MessagingException(l);
    return l;
  }
  /** Every end of a line becomes CR and LF, and a dot at the start of a line gets a second one. */
  private static byte[] lines(byte[] b) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    boolean start = true;
    for (int i = 0; i < b.length; i++) {
      if (b[i] == '\r' || b[i] == '\n') { if (b[i] == '\r' || i == 0 || b[i - 1] != '\r') { o.write('\r'); o.write('\n'); } start = true; continue; }
      if (start && b[i] == '.') o.write('.');
      start = false;
      o.write(b[i]);
    }
    if (!start) { o.write('\r'); o.write('\n'); }
    return o.toByteArray();
  }
  protected void send() throws MessagingException {
    saveChanges();
    String host = session.getProperty("mail.smtp.host"), port = session.getProperty("mail.smtp.port");
    if (host != null && host.endsWith(".")) host = host.substring(0, host.length() - 1);
    try (Socket s = new Socket(host == null ? "localhost" : host, port == null ? 25 : Integer.parseInt(port))) {
      BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
      OutputStream out = s.getOutputStream();
      answer(in, '2');
      line(out, "EHLO " + host());
      answer(in, '2');
      line(out, "MAIL FROM:<" + from.getAddress() + ">");
      answer(in, '2');
      for (InternetAddress a : to) { line(out, "RCPT TO:<" + a.getAddress() + ">"); answer(in, '2'); }
      line(out, "DATA");
      answer(in, '3');
      ByteArrayOutputStream all = new ByteArrayOutputStream();
      writeTo(all);
      out.write(lines(all.toByteArray()));
      line(out, ".");
      answer(in, '2');
      line(out, "QUIT");
    } catch (MessagingException e) { throw new SendFailedException("Sending failed", e); }
    catch (IOException e) { throw new MessagingException("Couldn't connect to host, port: " + host + ", " + (port == null ? "25" : port) + "; timeout -1", e); }
  }
}
