package org.jline.reader;

public interface LineReader {
  String HISTORY_FILE = "history-file";
  String readLine(String prompt) throws UserInterruptException, EndOfFileException;
  void setVariable(String name, Object value);
  History getHistory();
}
