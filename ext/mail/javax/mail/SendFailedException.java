package javax.mail;

public class SendFailedException extends MessagingException { public SendFailedException(String m, Exception e) { super(m, e); } }
