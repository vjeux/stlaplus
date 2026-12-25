// The runtime's three functions for machine code, for tests of the compiler in Java: gcc -shared -fPIC -I$JAVA_HOME/include -I$JAVA_HOME/include/linux
#include <jni.h>
#include <string.h>
#include <sys/mman.h>
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_code(JNIEnv *e, jclass c, jbyteArray b) {
  jsize n = (*e)->GetArrayLength(e, b); char *p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  if (p == MAP_FAILED) return 0;
  (*e)->GetByteArrayRegion(e, b, 0, n, (jbyte *) p);
  return mprotect(p, n, PROT_READ | PROT_EXEC) ? 0 : (jlong) p;
}
JNIEXPORT void JNICALL Java_stla_spec_Machine_free(JNIEnv *e, jclass c, jlong at, jlong n) { munmap((void *) at, n); }
JNIEXPORT jint JNICALL Java_stla_spec_Machine_run__J_3J_3J_3J(JNIEnv *e, jclass c, jlong at, jlongArray regs, jlongArray out, jlongArray table) {
  jlong *r = (*e)->GetPrimitiveArrayCritical(e, regs, 0), *o = (*e)->GetPrimitiveArrayCritical(e, out, 0), *t = (*e)->GetPrimitiveArrayCritical(e, table, 0);
  jint k = ((jint (*)(jlong *, jlong *, jlong *)) at)(r, o, t);
  (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0);  (*e)->ReleasePrimitiveArrayCritical(e, out, o, 0); (*e)->ReleasePrimitiveArrayCritical(e, regs, r, 0); return k;
}
