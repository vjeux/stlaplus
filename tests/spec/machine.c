// The runtime's three functions for machine code, for tests of the compiler in Java: gcc -shared -fPIC -I$JAVA_HOME/include -I$JAVA_HOME/include/linux
#include <jni.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <unistd.h>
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
// The system only promises that a block begins at a page. Large ones nearly always begin at a multiple of 65536 all the same, so whoever counts on that fails once in some hundred runs. Here none of them does, where a page is smaller than that: one page more is asked for, and it stays in front of the block or behind it.
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_room(JNIEnv *e, jclass c, jlong n) {
  long page = sysconf(_SC_PAGESIZE); char *p = mmap(0, n + page, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0); if (p == MAP_FAILED) return 0; if (((uintptr_t) p & 65535) == 0) p += page; there((jlong) p, n); return (jlong) p;
}
// Only whether it lies in a block that is there, and begins where a page can.
JNIEXPORT void JNICALL Java_stla_spec_Machine_large(JNIEnv *e, jclass c, jlong at, jlong n) { if (at & (sysconf(_SC_PAGESIZE) - 1) || n <= 0 || madvise((void *) at, n, MADV_NORMAL)) { fprintf(stderr, "LARGE PAGES FOR WHAT IS NO BLOCK: %ld BYTES AT %lx\n", (long) n, (long) at); abort(); } }
JNIEXPORT void JNICALL Java_stla_spec_Machine_leave(JNIEnv *e, jclass c, jlong at, jlong n) { gone(at, n); munmap((void *) at, n); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_drop(JNIEnv *e, jclass c, jlong at, jlong n) { if (at & (sysconf(_SC_PAGESIZE) - 1) || n & 65535) { fprintf(stderr, "MEMORY GIVEN BACK THAT IS NOT IN WHOLE PIECES: %ld BYTES AT %lx\n", (long) n, (long) at); abort(); } madvise((void *) at, n, MADV_DONTNEED); }
#include "../../runtime/native/times.h"
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_times(JNIEnv *e, jclass c, jlong a, jlong b, jlong p, jlong m) { return stla_times(a, b, p, m); }
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_get(JNIEnv *e, jclass c, jlong at) { return __atomic_load_n((jlong *) at, __ATOMIC_RELAXED); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_put(JNIEnv *e, jclass c, jlong at, jlong v) { __atomic_store_n((jlong *) at, v, __ATOMIC_RELAXED); }
JNIEXPORT jint JNICALL Java_stla_spec_Machine_get32(JNIEnv *e, jclass c, jlong at) { return __atomic_load_n((jint *) at, __ATOMIC_RELAXED); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_put32(JNIEnv *e, jclass c, jlong at, jint v) { __atomic_store_n((jint *) at, v, __ATOMIC_RELAXED); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_save(JNIEnv *e, jclass c, jlongArray a, jint i, jlong at, jint n) { (*e)->GetLongArrayRegion(e, a, i, n, (jlong *) at); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_load(JNIEnv *e, jclass c, jlong at, jlongArray a, jint i, jint n) { (*e)->SetLongArrayRegion(e, a, i, n, (const jlong *) at); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_move(JNIEnv *e, jclass c, jlong to, jlong from, jlong n) { memmove((void *) to, (const void *) from, n * 8); }
JNIEXPORT void JNICALL Java_stla_spec_Machine_fill(JNIEnv *e, jclass c, jlong at, jlong n, jlong v) { for (jlong i = 0; i < n; i++) ((jlong *) at)[i] = v; }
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
// Arrays can move between two calls, so their addresses are only written down for one of them.
JNIEXPORT jint JNICALL Java_stla_spec_Machine_search(JNIEnv *e, jclass c, jlong at, jlongArray words, jlongArray out, jlongArray regs, jlongArray tregs, jlongArray terms, jlongArray cells) {
  enum { N = 6 }; jlongArray a[N] = {out, regs, tregs, terms, words, cells}; jlong *p[N]; for (int i = 0; i < N; i++) p[i] = (*e)->GetPrimitiveArrayCritical(e, a[i], 0);
  for (int i = 0; i < 4; i++) p[4][20 + i] = (jlong) p[i]; p[3][1] = (jlong) p[5];
  jint k = ENTER(at, p[4], 0, 0);
  for (int i = N - 1; i >= 0; i--) (*e)->ReleasePrimitiveArrayCritical(e, a[i], p[i], 0);
  return k;
}
// The heap of Java is none of these: nobody lends anything here. With STLA_LEND=N in the environment, only N bytes can be had, so that a test sees what happens then.
static jlong most(void) { static jlong n = -1; if (n < 0) { char *s = getenv("STLA_LEND"); n = s ? atoll(s) : INT64_MAX; } return n; }
static jlong lent;
JNIEXPORT jboolean JNICALL Java_stla_spec_Machine_lend(JNIEnv *e, jclass c, jlong n) { pthread_mutex_lock(&lock); jboolean ok = n <= most() - lent; if (ok) lent += n; pthread_mutex_unlock(&lock); return ok; }
JNIEXPORT void JNICALL Java_stla_spec_Machine_unlend(JNIEnv *e, jclass c, jlong n) { pthread_mutex_lock(&lock); lent -= n; if (lent < 0) { fprintf(stderr, "MORE MEMORY GIVEN BACK THAN THERE WAS\n"); fflush(stderr); abort(); } pthread_mutex_unlock(&lock); }
JNIEXPORT jlong JNICALL Java_stla_spec_Machine_heap(JNIEnv *e, jclass c) { return INT64_MAX; }
JNIEXPORT jint JNICALL Java_stla_spec_Machine_answered(JNIEnv *e, jclass c, jlongArray table, jint at) { jlong *t = (*e)->GetPrimitiveArrayCritical(e, table, 0); jint k = (jint) __atomic_load_n(t + at, __ATOMIC_ACQUIRE); (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0); return k; }
JNIEXPORT jboolean JNICALL Java_stla_spec_Machine_claim(JNIEnv *e, jclass c, jlongArray table, jint at, jint k) { jlong *t = (*e)->GetPrimitiveArrayCritical(e, table, 0), none = 0; jboolean ok = __atomic_compare_exchange_n(t + at, &none, (jlong) k, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST); (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0); return ok; }
JNIEXPORT void JNICALL Java_stla_spec_Machine_show(JNIEnv *e, jclass c, jintArray a, jint at, jint v) { jint *t = (*e)->GetPrimitiveArrayCritical(e, a, 0); __atomic_store_n(t + at, v, __ATOMIC_RELEASE); (*e)->ReleasePrimitiveArrayCritical(e, a, t, 0); }
JNIEXPORT jint JNICALL Java_stla_spec_Machine_shown(JNIEnv *e, jclass c, jintArray a, jint at) { jint *t = (*e)->GetPrimitiveArrayCritical(e, a, 0); jint v = __atomic_load_n(t + at, __ATOMIC_ACQUIRE); (*e)->ReleasePrimitiveArrayCritical(e, a, t, 0); return v; }
JNIEXPORT jboolean JNICALL Java_stla_spec_Machine_takes(JNIEnv *e, jclass c, jintArray a, jint at, jint v) { jint *t = (*e)->GetPrimitiveArrayCritical(e, a, 0), none = 0; jboolean ok = __atomic_compare_exchange_n(t + at, &none, v, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST); (*e)->ReleasePrimitiveArrayCritical(e, a, t, 0); return ok; }
JNIEXPORT void JNICALL Java_stla_spec_Machine_answer(JNIEnv *e, jclass c, jlongArray table, jint at, jlong k) {
  jlong *t = (*e)->GetPrimitiveArrayCritical(e, table, 0); ANSWERS(t, at); __atomic_store_n(t + at, k, __ATOMIC_RELEASE); (*e)->ReleasePrimitiveArrayCritical(e, table, t, 0);
}
