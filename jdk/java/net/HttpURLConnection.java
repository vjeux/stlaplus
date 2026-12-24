package java.net;

import java.io.*;

/** Plain HTTP requests without a body. */
public class HttpURLConnection extends URLConnection {
  public static final int HTTP_OK = 200;
  private String method = "GET";
  private int code = -1;
  private String message;
  protected HttpURLConnection(URL u) { super(u); }
  public void setRequestMethod(String m) { method = m; }
  public String getRequestMethod() { return method; }
  public void setInstanceFollowRedirects(boolean b) {}
  public void setRequestProperty(String k, String v) {}
  public void disconnect() {}
  public int getResponseCode() throws IOException {
    if (code >= 0) return code;
    if (!url.getProtocol().equals("http")) throw new IOException("Cannot connect to " + url);
    try (Socket s = new Socket(url.getHost(), url.getPort() < 0 ? 80 : url.getPort())) {
      s.getOutputStream().write((method + " " + (url.getFile().isEmpty() ? "/" : url.getFile()) + " HTTP/1.0\r\nHost: " + url.getHost() + "\r\nConnection: close\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
      String l = new BufferedReader(new InputStreamReader(s.getInputStream(), java.nio.charset.StandardCharsets.ISO_8859_1)).readLine();
      if (l == null || l.length() < 12) throw new SocketException("Unexpected end of file from server");
      message = l.length() > 13 ? l.substring(13) : "";
      return code = Integer.parseInt(l.substring(9, 12));
    }
  }
  public String getResponseMessage() throws IOException { getResponseCode(); return message; }
}
