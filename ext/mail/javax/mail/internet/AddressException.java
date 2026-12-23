package javax.mail.internet;

public class AddressException extends javax.mail.MessagingException {
  private final String ref;
  public AddressException(String m, String ref) { super(m); this.ref = ref; }
  public String toString() { return super.toString() + (ref == null ? "" : " in string ``" + ref + "''"); }
}
