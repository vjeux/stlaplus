package javax.mail.internet;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import javax.mail.MessagingException;

/** Text or a file, with headers. */
public class MimeBodyPart extends javax.mail.BodyPart {
  private final Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
  private byte[] body = new byte[0];
  private String type = "text/plain"; // what the content says of itself
  private boolean file;

  /** Java writes a text with one byte for each character, and a question mark for those behind the 255th. */
  public void setContent(Object o, String type) throws MessagingException { body = o.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1); this.type = type; file = false; headers.remove("Content-Type"); headers.remove("Content-Transfer-Encoding"); }
  public void attachFile(File f) throws IOException, MessagingException {
    body = Files.readAllBytes(f.toPath());
    file = true;
    type = "application/octet-stream";
    setFileName(f.getName());
  }
  public void setFileName(String n) throws MessagingException { String s = "attachment"; headers.put("Content-Disposition", Mime.parameter(s, "Content-Disposition: ".length() + s.length(), "filename", n)); }
  public void setHeader(String k, String v) throws MessagingException { headers.put(k, v); }
  public String[] getHeader(String k) throws MessagingException { String v = headers.get(k); return v == null ? null : new String[] {v}; }

  void write(OutputStream o) throws IOException {
    String e = headers.get("Content-Transfer-Encoding"), t = headers.get("Content-Type");
    if (e == null) e = Mime.encoding(body, !file);
    if (t == null) t = file || !type.startsWith("text/") || type.contains("charset=") ? type : type + "; charset=" + (e.equals("7bit") ? "us-ascii" : Mime.charset());
    MimeMessage.line(o, "Content-Type: " + t);
    MimeMessage.line(o, "Content-Transfer-Encoding: " + e);
    for (Map.Entry<String, String> h : headers.entrySet()) if (!h.getKey().equalsIgnoreCase("Content-Type") && !h.getKey().equalsIgnoreCase("Content-Transfer-Encoding")) MimeMessage.line(o, h.getKey() + ": " + h.getValue());
    MimeMessage.line(o, "");
    o.write(Mime.encode(body, e));
  }
}
