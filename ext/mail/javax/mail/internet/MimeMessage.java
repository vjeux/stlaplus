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
  private String subject = "";
  private MimeMultipart content;
  public MimeMessage(Session s) { session = s; }
  public void setFrom(Address a) { from = (InternetAddress) a; }
  public void addRecipient(RecipientType t, Address a) { to.add((InternetAddress) a); }
  public void setSubject(String s) { subject = s; }
  public void setContent(Multipart m) { content = (MimeMultipart) m; }

  private static String answer(BufferedReader in, char want) throws IOException, MessagingException {
    String l;
    do { l = in.readLine(); if (l == null) throw new MessagingException("[EOF]"); } while (l.length() > 3 && l.charAt(3) == '-');
    if (l.isEmpty() || l.charAt(0) != want) throw new MessagingException(l);
    return l;
  }
  protected void send() throws MessagingException {
    String host = session.getProperty("mail.smtp.host"), port = session.getProperty("mail.smtp.port");
    if (host != null && host.endsWith(".")) host = host.substring(0, host.length() - 1);
    try (Socket s = new Socket(host == null ? "localhost" : host, port == null ? 25 : Integer.parseInt(port))) {
      BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
      OutputStream out = s.getOutputStream();
      answer(in, '2');
      String[] talk = {"EHLO " + InetAddress.getLocalHost().getHostName(), "MAIL FROM:<" + from.getAddress() + ">"};
      for (String l : talk) { out.write((l + "\r\n").getBytes(StandardCharsets.UTF_8)); answer(in, '2'); }
      for (InternetAddress a : to) { out.write(("RCPT TO:<" + a.getAddress() + ">\r\n").getBytes(StandardCharsets.UTF_8)); answer(in, '2'); }
      out.write("DATA\r\n".getBytes(StandardCharsets.UTF_8));
      answer(in, '3');
      StringBuilder b = new StringBuilder();
      b.append("Date: ").append(new SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z (z)").format(new Date())).append("\r\nFrom: ").append(from).append("\r\nTo: ");
      for (int i = 0; i < to.size(); i++) b.append(i == 0 ? "" : ", ").append(to.get(i));
      b.append("\r\nMessage-ID: <").append(System.identityHashCode(this)).append('.').append(System.currentTimeMillis()).append('@').append(InetAddress.getLocalHost().getHostName()).append(">\r\nSubject: ").append(subject).append("\r\nMIME-Version: 1.0\r\n");
      content.write(b);
      out.write(b.toString().replace("\r\n.", "\r\n..").getBytes(StandardCharsets.UTF_8));
      out.write("\r\n.\r\n".getBytes(StandardCharsets.UTF_8));
      answer(in, '2');
      out.write("QUIT\r\n".getBytes(StandardCharsets.UTF_8));
    } catch (MessagingException e) { throw new SendFailedException("Sending failed", e); }
    catch (IOException e) { throw new MessagingException("Couldn't connect to host, port: " + host + ", " + (port == null ? "25" : port) + "; timeout -1", e); }
  }
}
