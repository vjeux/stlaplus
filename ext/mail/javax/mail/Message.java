package javax.mail;

public abstract class Message implements Part {
  public static class RecipientType { public static final RecipientType TO = new RecipientType(), CC = new RecipientType(), BCC = new RecipientType(); }
  public abstract void setFrom(Address a) throws MessagingException;
  public abstract void addRecipient(RecipientType t, Address a) throws MessagingException;
  public abstract void setSubject(String s) throws MessagingException;
  protected abstract void send() throws MessagingException;
}
