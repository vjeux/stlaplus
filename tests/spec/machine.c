// The runtime's three functions for machine code, for tests of the compiler in Java: gcc -shared -fPIC -I$JAVA_HOME/include -I$JAVA_HOME/include/linux
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#ifndef KIND // else arm.c runs the code
#if defined(__aarch64__)
#define KIND 2
#else
#define KIND 1
#endif
#define ENTER(at, a, b, c) ((jint (*)(jlong *, jlong *, jlong *)) (at))(a, b, c)
#define ANSWERS(t, at)
#endif
JNIEXPORT jint JNICALL Java_stla_spec_Machine_kind(JNIEnv *e, jclass c) { return KIND; }
// Each piece has to be given back once, with its own length. In the built program, whoever gives one back twice takes the memory of somebody else, and nobody sees it: here it ends the run.
static struct { jlong at, n; } *had; static int pieces, room; static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static void there(jlong at, jlong n) { pthread_mutex_lock(&lock); if (pieces == room) had = realloc(had, (room = room * 2 + 1024) * sizeof *had); had[pieces].at = at; had[pieces++].n = n; pthread_mutex_unlock(&lock); }
static void gone(jlong at, jlong n) {
  pthread_mutex_lock(&lock); int i = pieces - 1; while (i >= 0 && had[i].at != at) i--;
  if (i < 0 || had[i].n != n) { fprintf(stderr, "MACHINE CODE GIVEN BACK %s\n", i < 0 ? "THAT IS NOT THERE" : "WITH ANOTHER LENGTH"); fflush(stderr); abort(); }
  had[i] = had[--pieces]; pthread_mutex_unlock(&lock);
}
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_code(JNIEnv *e, jclass c, jbyteArray b) {
  jsize n = (*e)->GetArrayLength(e, b); char *p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  if (p == MAP_FAILED) return 0;
  (*e)->GetByteArrayRegion(e, b, 0, n, (jbyte *) p);
  __builtin___clear_cache(p, p + n); if (mprotect(p, n, PROT_READ | PROT_EXEC)) return 0; there((jlong) p, n); return (jlong) p;
}
JNIEXPORT void JNICALL Java_stla_spec_Machine_free(JNIEnv *e, jclass c, jlong at, jlong n) { gone(at, n); munmap((void *) at, n); }
JNIEXPORT jint JNICALL Java_stla_spec_Machine_run__J_3J_3J_3J(JNIEnv *e, jclass c, jlong at, jlongArray regs, jlongArray out, jlongArray table) {
  jlong *r = (*e)->GetPrimitiveArrayCritical(e, regs, 0), *o = (*e)->GetPrimitiveArrayCritical(e, out, 0), *t = (*e)->GetPrimitiveArrayCritical(e, table, 0);
  jint k = ENTER(at, r, o, t);
  (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0);  (*e)->ReleasePrimitiveArrayCritical(e, out, o, 0); (*e)->ReleasePrimitiveArrayCritical(e, regs, r, 0); return k;
}
// The code finds the cells of values by the second word of the table. That is written down for each call.
JNIEXPORT jint JNICALL Java_stla_spec_Machine_exec(JNIEnv *e, jclass c, jlong at, jlongArray regs, jlongArray out, jlongArray table, jlongArray cells) {
  jlong *r = (*e)->GetPrimitiveArrayCritical(e, regs, 0), *o = (*e)->GetPrimitiveArrayCritical(e, out, 0), *t = (*e)->GetPrimitiveArrayCritical(e, table, 0), *q = (*e)->GetPrimitiveArrayCritical(e, cells, 0); t[1] = (jlong) q;
  jint k = ENTER(at, r, o, t);
  (*e)->ReleasePrimitiveArrayCritical(e, cells, q, 0); (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0); (*e)->ReleasePrimitiveArrayCritical(e, out, o, 0); (*e)->ReleasePrimitiveArrayCritical(e, regs, r, 0); return k;
}
JNIEXPORT void JNICALL Java_stla_spec_Machine_cells(JNIEnv *e, jclass c, jlongArray table, jlongArray cells) {}
// Here arrays can move between two calls, so their addresses are only written down for one of them.
JNIEXPORT void JNICALL Java_stla_spec_Machine_places(JNIEnv *e, jclass c, jobjectArray rows, jobjectArray parents, jint from, jint to, jlongArray places) {}
JNIEXPORT jint JNICALL Java_stla_spec_Machine_search(JNIEnv *e, jclass c, jlong at, jlongArray words, jlongArray places, jobjectArray rows, jobjectArray parents, jint parts, jlongArray table, jlongArray out, jlongArray regs, jlongArray tregs, jlongArray terms, jlongArray cells) {
  int z = 2 * parts + 7, n = z + 1; if ((*e)->PushLocalFrame(e, n + 8)) return -1;
  jarray *a = malloc(n * sizeof *a), first[7] = {table, places, out, regs, tregs, terms, words}; void **p = malloc(n * sizeof *p); memcpy(a, first, sizeof first);
  for (int i = 0; i < parts; i++) { a[7 + 2 * i] = (*e)->GetObjectArrayElement(e, rows, i); a[8 + 2 * i] = (*e)->GetObjectArrayElement(e, parents, i); }
  a[z] = cells;
  for (int i = 0; i < n; i++) p[i] = (*e)->GetPrimitiveArrayCritical(e, a[i], 0);
  jlong *w = p[6], *q = p[1]; for (int i = 0; i < 6; i++) w[18 + i] = (jlong) p[i];
  for (int i = 0; i < 2 * parts; i++) q[i] = (jlong) p[7 + i] | (q[i] & 1); // for a piece with thin rows, see Store.places
  ((jlong *) p[5])[1] = (jlong) p[z];
  jint k = ENTER(at, w, 0, 0);
  for (int i = n - 1; i >= 0; i--) (*e)->ReleasePrimitiveArrayCritical(e, a[i], p[i], 0);
  free(p); free(a); (*e)->PopLocalFrame(e, 0); return k;
}
JNIEXPORT void JNICALL Java_stla_spec_Machine_answer(JNIEnv *e, jclass c, jlongArray table, jint at, jlong k) {
  jlong *t = (*e)->GetPrimitiveArrayCritical(e, table, 0); ANSWERS(t, at); __atomic_store_n(t + at, k, __ATOMIC_RELEASE); (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0);
}
