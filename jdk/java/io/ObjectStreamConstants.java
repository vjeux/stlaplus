package java.io;

/** The numbers of the object serialization protocol. */
public interface ObjectStreamConstants {
  short STREAM_MAGIC = (short) 0xaced, STREAM_VERSION = 5;
  byte TC_NULL = 0x70, TC_REFERENCE = 0x71, TC_CLASSDESC = 0x72, TC_OBJECT = 0x73, TC_STRING = 0x74, TC_ARRAY = 0x75, TC_CLASS = 0x76, TC_BLOCKDATA = 0x77,
      TC_ENDBLOCKDATA = 0x78, TC_RESET = 0x79, TC_BLOCKDATALONG = 0x7a, TC_EXCEPTION = 0x7b, TC_LONGSTRING = 0x7c, TC_PROXYCLASSDESC = 0x7d, TC_ENUM = 0x7e;
  int baseWireHandle = 0x7e0000;
  byte SC_WRITE_METHOD = 1, SC_SERIALIZABLE = 2, SC_EXTERNALIZABLE = 4, SC_BLOCK_DATA = 8, SC_ENUM = 16;
}
