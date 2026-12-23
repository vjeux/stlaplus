package javax.mail.internet;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import javax.mail.MessagingException;

/** Text or a file, with headers. */
public class MimeBodyPart extends javax.mail.BodyPart {
  private final Map<String, String> headers = new LinkedHashMap<>();
  private byte[] body = new byte[0];
  private String name;
  public void setContent(Object o, String type) throws MessagingException { body = o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8); headers.put("Content-Type", type + "; charset=UTF-8"); }
  public void attachFile(File f) throws IOException, MessagingException { body = Files.readAllBytes(f.toPath()); name = f.getName(); }
  public void setFileName(String n) throws MessagingException { name = n; }
  public void setHeader(String k, String v) throws MessagingException { headers.put(k, v); }
  void write(StringBuilder b) {
    if (name != null) { if (headers.containsKey("Content-Type")) headers.merge("Content-Type", "; name=\"" + name + "\"", String::concat); headers.put("Content-Disposition", "attachment; filename=\"" + name + "\""); }
    for (Map.Entry<String, String> e : headers.entrySet()) b.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
    b.append("Content-Transfer-Encoding: base64\r\n\r\n");
    String s = Base64.getMimeEncoder().encodeToString(body);
    b.append(s).append("\r\n");
  }
}
