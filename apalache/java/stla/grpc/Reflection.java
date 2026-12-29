package stla.grpc;

import java.util.*;

/** gRPC's service that tells clients about the others, for the three files that Apalache's server has. */
public final class Reflection implements Server.Method {
  public static final String NAME = "grpc.reflection.v1alpha.ServerReflection/ServerReflectionInfo";
  /** Each file as protoc describes it, its name, and the names in it that can be asked for. */
  private static final byte[][] FILES = {Base64.getDecoder().decode(
      "ChFjbWRFeGVjdXRvci5wcm90bxIQc2hhaS5jbWRFeGVjdXRvciINCgtQaW5nUmVxdWVzdCIOCgxQb25nUmVzcG9uc2UiZAoKQ21kUmVxdWVzdBIxCgNjbWQYASABKA4yFS5zaGFpLmNtZEV4ZWN1dG" +
      "9yLkNtZEII4j8FEgNjbWRSA2NtZBIjCgZjb25maWcYAiABKAlCC+I/CBIGY29uZmlnUgZjb25maWcidwoIQ21kRXJyb3ISTAoJZXJyb3JUeXBlGAEgASgOMh4uc2hhaS5jbWRFeGVjdXRvci5DbWRF" +
      "cnJvclR5cGVCDuI/CxIJZXJyb3JUeXBlUgllcnJvclR5cGUSHQoEZGF0YRgCIAEoCUIJ4j8GEgRkYXRhUgRkYXRhIocBCgtDbWRSZXNwb25zZRIoCgdzdWNjZXNzGAEgASgJQgziPwkSB3N1Y2Nlc3" +
      "NIAFIHc3VjY2VzcxJECgdmYWlsdXJlGAIgASgLMhouc2hhaS5jbWRFeGVjdXRvci5DbWRFcnJvckIM4j8JEgdmYWlsdXJlSABSB2ZhaWx1cmVCCAoGcmVzdWx0KmUKA0NtZBIVCgVQQVJTRRAAGgri" +
      "PwcSBVBBUlNFEhUKBUNIRUNLEAEaCuI/BxIFQ0hFQ0sSHQoJVFlQRUNIRUNLEAMaDuI/CxIJVFlQRUNIRUNLEhEKA1RMQRAEGgjiPwUSA1RMQSpUCgxDbWRFcnJvclR5cGUSIwoMUEFTU19GQUlMVV" +
      "JFEAAaEeI/DhIMUEFTU19GQUlMVVJFEh8KClVORVhQRUNURUQQARoP4j8MEgpVTkVYUEVDVEVEMpgBCgtDbWRFeGVjdXRvchJCCgNydW4SHC5zaGFpLmNtZEV4ZWN1dG9yLkNtZFJlcXVlc3QaHS5z" +
      "aGFpLmNtZEV4ZWN1dG9yLkNtZFJlc3BvbnNlEkUKBHBpbmcSHS5zaGFpLmNtZEV4ZWN1dG9yLlBpbmdSZXF1ZXN0Gh4uc2hhaS5jbWRFeGVjdXRvci5Qb25nUmVzcG9uc2VCNwobYXQuZm9yc3l0ZS" +
      "5hcGFsYWNoZS5zaGFpLnYxQhBDbWRFeGVjdXRvclByb3RvUAGiAgNURVBiBnByb3RvMw=="), Base64.getDecoder().decode(
      "ChN0cmFuc0V4cGxvcmVyLnByb3RvEhJzaGFpLnRyYW5zRXhwbG9yZXIiDQoLUGluZ1JlcXVlc3QiDgoMUG9uZ1Jlc3BvbnNlIhAKDkNvbm5lY3RSZXF1ZXN0IiUKCkNvbm5lY3Rpb24SFwoCaWQYAS" +
      "ABKAlCB+I/BBICaWRSAmlkIowBChBMb2FkTW9kZWxSZXF1ZXN0Ej0KBGNvbm4YASABKAsyHi5zaGFpLnRyYW5zRXhwbG9yZXIuQ29ubmVjdGlvbkIJ4j8GEgRjb25uUgRjb25uEh0KBHNwZWMYAiAB" +
      "KAlCCeI/BhIEc3BlY1IEc3BlYxIaCgNhdXgYAyADKAlCCOI/BRIDYXV4UgNhdXgijQEKElRyYW5zRXhwbG9yZXJFcnJvchJYCgllcnJvclR5cGUYASABKA4yKi5zaGFpLnRyYW5zRXhwbG9yZXIuVH" +
      "JhbnNFeHBsb3JlckVycm9yVHlwZUIO4j8LEgllcnJvclR5cGVSCWVycm9yVHlwZRIdCgRkYXRhGAIgASgJQgniPwYSBGRhdGFSBGRhdGEihAEKEUxvYWRNb2RlbFJlc3BvbnNlEh8KBHNwZWMYASAB" +
      "KAlCCeI/BhIEc3BlY0gAUgRzcGVjEkQKA2VychgCIAEoCzImLnNoYWkudHJhbnNFeHBsb3Jlci5UcmFuc0V4cGxvcmVyRXJyb3JCCOI/BRIDZXJySABSA2VyckIICgZyZXN1bHQqXgoWVHJhbnNFeH" +
      "Bsb3JlckVycm9yVHlwZRIjCgxQQVNTX0ZBSUxVUkUQABoR4j8OEgxQQVNTX0ZBSUxVUkUSHwoKVU5FWFBFQ1RFRBABGg/iPwwSClVORVhQRUNURUQyigIKDVRyYW5zRXhwbG9yZXISVAoOb3BlbkNv" +
      "bm5lY3Rpb24SIi5zaGFpLnRyYW5zRXhwbG9yZXIuQ29ubmVjdFJlcXVlc3QaHi5zaGFpLnRyYW5zRXhwbG9yZXIuQ29ubmVjdGlvbhJYCglsb2FkTW9kZWwSJC5zaGFpLnRyYW5zRXhwbG9yZXIuTG" +
      "9hZE1vZGVsUmVxdWVzdBolLnNoYWkudHJhbnNFeHBsb3Jlci5Mb2FkTW9kZWxSZXNwb25zZRJJCgRwaW5nEh8uc2hhaS50cmFuc0V4cGxvcmVyLlBpbmdSZXF1ZXN0GiAuc2hhaS50cmFuc0V4cGxv" +
      "cmVyLlBvbmdSZXNwb25zZUIzChthdC5mb3JzeXRlLmFwYWxhY2hlLnNoYWkudjFCElRyYW5zRXhwbG9yZXJQcm90b1ABYgZwcm90bzM="), Base64.getDecoder().decode(
      "CihncnBjL3JlZmxlY3Rpb24vdjFhbHBoYS9yZWZsZWN0aW9uLnByb3RvEhdncnBjLnJlZmxlY3Rpb24udjFhbHBoYSKKAgoXU2VydmVyUmVmbGVjdGlvblJlcXVlc3QSDAoEaG9zdBgBIAEoCRIaCh" +
      "BmaWxlX2J5X2ZpbGVuYW1lGAMgASgJSAASIAoWZmlsZV9jb250YWluaW5nX3N5bWJvbBgEIAEoCUgAEk4KGWZpbGVfY29udGFpbmluZ19leHRlbnNpb24YBSABKAsyKS5ncnBjLnJlZmxlY3Rpb24u" +
      "djFhbHBoYS5FeHRlbnNpb25SZXF1ZXN0SAASJwodYWxsX2V4dGVuc2lvbl9udW1iZXJzX29mX3R5cGUYBiABKAlIABIXCg1saXN0X3NlcnZpY2VzGAcgASgJSABCEQoPbWVzc2FnZV9yZXF1ZXN0Ik" +
      "UKEEV4dGVuc2lvblJlcXVlc3QSFwoPY29udGFpbmluZ190eXBlGAEgASgJEhgKEGV4dGVuc2lvbl9udW1iZXIYAiABKAUi0QMKGFNlcnZlclJlZmxlY3Rpb25SZXNwb25zZRISCgp2YWxpZF9ob3N0" +
      "GAEgASgJEkoKEG9yaWdpbmFsX3JlcXVlc3QYAiABKAsyMC5ncnBjLnJlZmxlY3Rpb24udjFhbHBoYS5TZXJ2ZXJSZWZsZWN0aW9uUmVxdWVzdBJTChhmaWxlX2Rlc2NyaXB0b3JfcmVzcG9uc2UYBC" +
      "ABKAsyLy5ncnBjLnJlZmxlY3Rpb24udjFhbHBoYS5GaWxlRGVzY3JpcHRvclJlc3BvbnNlSAASWgoeYWxsX2V4dGVuc2lvbl9udW1iZXJzX3Jlc3BvbnNlGAUgASgLMjAuZ3JwYy5yZWZsZWN0aW9u" +
      "LnYxYWxwaGEuRXh0ZW5zaW9uTnVtYmVyUmVzcG9uc2VIABJOChZsaXN0X3NlcnZpY2VzX3Jlc3BvbnNlGAYgASgLMiwuZ3JwYy5yZWZsZWN0aW9uLnYxYWxwaGEuTGlzdFNlcnZpY2VSZXNwb25zZU" +
      "gAEkAKDmVycm9yX3Jlc3BvbnNlGAcgASgLMiYuZ3JwYy5yZWZsZWN0aW9uLnYxYWxwaGEuRXJyb3JSZXNwb25zZUgAQhIKEG1lc3NhZ2VfcmVzcG9uc2UiNwoWRmlsZURlc2NyaXB0b3JSZXNwb25z" +
      "ZRIdChVmaWxlX2Rlc2NyaXB0b3JfcHJvdG8YASADKAwiSwoXRXh0ZW5zaW9uTnVtYmVyUmVzcG9uc2USFgoOYmFzZV90eXBlX25hbWUYASABKAkSGAoQZXh0ZW5zaW9uX251bWJlchgCIAMoBSJQCh" +
      "NMaXN0U2VydmljZVJlc3BvbnNlEjkKB3NlcnZpY2UYASADKAsyKC5ncnBjLnJlZmxlY3Rpb24udjFhbHBoYS5TZXJ2aWNlUmVzcG9uc2UiHwoPU2VydmljZVJlc3BvbnNlEgwKBG5hbWUYASABKAki" +
      "OgoNRXJyb3JSZXNwb25zZRISCgplcnJvcl9jb2RlGAEgASgFEhUKDWVycm9yX21lc3NhZ2UYAiABKAkykwEKEFNlcnZlclJlZmxlY3Rpb24SfwoUU2VydmVyUmVmbGVjdGlvbkluZm8SMC5ncnBjLn" +
      "JlZmxlY3Rpb24udjFhbHBoYS5TZXJ2ZXJSZWZsZWN0aW9uUmVxdWVzdBoxLmdycGMucmVmbGVjdGlvbi52MWFscGhhLlNlcnZlclJlZmxlY3Rpb25SZXNwb25zZSgBMAFCOAoaaW8uZ3JwYy5yZWZs" +
      "ZWN0aW9uLnYxYWxwaGFCFVNlcnZlclJlZmxlY3Rpb25Qcm90b1ABuAEBYgZwcm90bzM=")};
  private static final String[] NAMES = {"cmdExecutor.proto", "transExplorer.proto", "grpc/reflection/v1alpha/reflection.proto"}, WHAT = {
    "shai.cmdExecutor. CmdExecutor CmdExecutor.run CmdExecutor.ping PingRequest PongResponse CmdRequest CmdError CmdResponse",
    "shai.transExplorer. TransExplorer TransExplorer.openConnection TransExplorer.loadModel TransExplorer.ping PingRequest PongResponse ConnectRequest Connection LoadModelRequest TransExplorerError LoadModelResponse",
    "grpc.reflection.v1alpha. ServerReflection ServerReflection.ServerReflectionInfo ServerReflectionRequest ExtensionRequest ServerReflectionResponse FileDescriptorResponse ExtensionNumberResponse ListServiceResponse ServiceResponse ErrorResponse"};
  private static final Map<String, Integer> SYMBOLS = new HashMap<>();
  static { for (int i = 0; i < 3; i++) { String[] w = WHAT[i].split(" "); for (int k = 1; k < w.length; k++) SYMBOLS.put(w[0] + w[k], i); } }

  @Override public void run(Call c) throws Exception { for (byte[] b; (b = c.next()) != null; ) { byte[] a = answer(new Message(b)); c.send(a); } c.close(0, null); }

  private static byte[] answer(Message m) {
    String host = ""; int kind = 0; byte[] what = null; Message.Out more = new Message.Out();
    while (m.next()) {
      if (m.kind == 2 && m.field == 1) host = m.text();
      else if (m.kind == 2 && (m.field == 3 || m.field == 4 || m.field == 6 || m.field == 7)) { kind = m.field; what = new Message.Out().text(kind, m.text()).done(); }
      else if (m.kind == 2 && m.field == 5) { String type = ""; long n = 0; Message x = m.inner(); while (x.next()) if (x.kind == 2 && x.field == 1) type = x.text(); else if (x.kind == 0 && x.field == 2) n = (int) x.number(); else x.skip(); Message.Out o = new Message.Out(); if (!type.isEmpty()) o.text(1, type); if (n != 0) o.number(2, n); kind = 5; what = new Message.Out().bytes(5, o.done()).done(); }
      else more.raw(m.skip());
    }
    Message.Out q = new Message.Out(), r = new Message.Out(); if (!host.isEmpty()) { q.text(1, host); r.text(1, host); } if (what != null) q.raw(what); q.raw(more.done()); r.bytes(2, q.done());
    String s = ""; if (what != null && kind != 5) { Message x = new Message(what); x.next(); s = x.text(); }
    switch (kind) {
      case 3: { int i = Arrays.asList(NAMES).indexOf(s); return i < 0 ? wrong(r, Failure.NOT_FOUND, "File not found.") : file(r, i); }
      case 4: { Integer i = SYMBOLS.get(s); return i == null ? wrong(r, Failure.NOT_FOUND, "Symbol not found.") : file(r, i); }
      case 5: return wrong(r, Failure.NOT_FOUND, "Extension not found.");
      case 6: return wrong(r, Failure.NOT_FOUND, "Type not found.");
      case 7: { Message.Out l = new Message.Out(); for (String n : new String[] {"grpc.reflection.v1alpha.ServerReflection", "shai.transExplorer.TransExplorer", "shai.cmdExecutor.CmdExecutor"}) l.bytes(1, new Message.Out().text(1, n).done()); return r.bytes(6, l.done()).done(); }
      default: return wrong(r, Failure.UNIMPLEMENTED, "not implemented MESSAGEREQUEST_NOT_SET");
    }
  }
  private static byte[] file(Message.Out r, int i) { return r.bytes(4, new Message.Out().bytes(1, FILES[i]).done()).done(); }
  private static byte[] wrong(Message.Out r, int code, String text) { return r.bytes(7, new Message.Out().number(1, code).text(2, text).done()).done(); }
}
