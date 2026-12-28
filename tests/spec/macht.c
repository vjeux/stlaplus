// Runs the pieces of code that MachT has written, and compares: the result, the words written, the inputs, and that registers which belong to the
// caller come back as they were. Each piece runs again with too little room for its next states. For x86-64 and ARM; -DARM on another machine: the code for ARM with the interpreter of arm.c.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
static unsigned char *p;
#if defined(ARM)
#define NO_JAVA
#include "arm.c"
#define FILL 0
static long after[1]; static const long mine[1]; static int call(long *g, long *o) { return (int) emulate((u64) p, (u64) g, (u64) o, 0); }
#elif defined(__aarch64__)
#define FILL 0
static long after[10]; static const long mine[10] = {0x1111, 0x2222, 0x3333, 0x4444, 0x5555, 0x6666, 0x7777, 0x8888, 0x9999, 0xaaaa};
extern int enter(long *g, long *o, void *p, long *after);
__asm__(".text\n.balign 4\nenter:\n stp x29, x30, [sp, -112]!\n stp x19, x20, [sp, 16]\n stp x21, x22, [sp, 32]\n stp x23, x24, [sp, 48]\n stp x25, x26, [sp, 64]\n stp x27, x28, [sp, 80]\n str x3, [sp, 96]\n mov x9, x2\n"
  " mov x19, 0x1111\n mov x20, 0x2222\n mov x21, 0x3333\n mov x22, 0x4444\n mov x23, 0x5555\n mov x24, 0x6666\n mov x25, 0x7777\n mov x26, 0x8888\n mov x27, 0x9999\n mov x28, 0xaaaa\n mov x2, 0\n blr x9\n"
  " ldr x9, [sp, 96]\n stp x19, x20, [x9]\n stp x21, x22, [x9, 16]\n stp x23, x24, [x9, 32]\n stp x25, x26, [x9, 48]\n stp x27, x28, [x9, 64]\n ldp x19, x20, [sp, 16]\n ldp x21, x22, [sp, 32]\n ldp x23, x24, [sp, 48]\n ldp x25, x26, [sp, 64]\n ldp x27, x28, [sp, 80]\n ldp x29, x30, [sp], 112\n ret\n");
static int call(long *g, long *o) { return enter(g, o, p, after); }
#else
#define FILL 0xcc
static long before[6], after[6]; static const long mine[6] = {0x1111, 0x2222, 0x3333, 0x4444, 0x5555, 0x6666};
__attribute__((noinline)) static int call(long *g, long *o) {
  int r;
  __asm__ volatile("mov $0x1111, %%rbx\n mov $0x2222, %%r12\n mov $0x3333, %%r13\n mov $0x4444, %%r14\n mov $0x5555, %%r15\n push %%rbp\n mov $0x6666, %%rbp\n mov %%rsp, %2\n sub $256, %%rsp\n and $-16, %%rsp\n call *%5\n mov %2, %%rsp\n mov %%rbp, %%rcx\n pop %%rbp\n"
    "mov %%rbx, %1\n mov %%r12, 8+%1\n mov %%r13, 16+%1\n mov %%r14, 24+%1\n mov %%r15, 32+%1\n mov %%rcx, 40+%1\n"
    : "=a"(r), "=m"(after), "=m"(before[0]) : "D"(g), "S"(o), "m"(p) : "rbx", "rcx", "rdx", "r8", "r9", "r10", "r11", "r12", "r13", "r14", "r15", "memory", "cc");
  return r;
}
#endif
int main(int n, char **a) {
  FILE *f = fopen(a[1], "rb"); int len; long cases = 0, runs = 0, bad = 0, room = 0; p = mmap(0, 1 << 24, 7, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  enum { MOST = 400000 }; long *out = malloc(8 * (MOST + 4)), *in[10];
  while (fread(&len, 4, 1, f) == 1) {
    int regs, most, k, size; memset(p, FILL, 1 << 12); fread(p, 1, len, f); p[len] = FILL; __builtin___clear_cache((char *) p, (char *) p + len); fread(&regs, 4, 1, f); fread(&most, 4, 1, f); fread(&k, 4, 1, f); fread(&size, 4, 1, f); cases++;
    long *g[10], *w[10], *left[10], want[10]; int ok[10], words[10];
    for (int t = 0; t < k; t++) {
      g[t] = malloc((regs + 2) * 8); fread(g[t], 8, regs, f); fread(&ok[t], 4, 1, f); fread(&want[t], 8, 1, f); fread(&words[t], 4, 1, f); w[t] = malloc(8 * (words[t] + 1)); fread(w[t], 8, words[t], f); left[t] = malloc(8 * 16);
      if (fread(left[t], 8, size, f) != size) { printf("case %ld: the file can't be read\n", cases); return 2; }
    }
    for (int t = 0; t < k; t++) {
      long *h = malloc((regs + 2) * 8); runs++;
      memcpy(h, g[t], regs * 8); h[regs] = h[regs + 1] = 0x5a5a5a5a5a5aL; out[0] = 2; out[1] = MOST - most; int r = call(h, out);
      int e = r != ok[t] || h[0] != want[t] || h[regs] != 0x5a5a5a5a5a5aL || h[regs + 1] != 0x5a5a5a5a5a5aL || memcmp(after, mine, sizeof mine) || memcmp(h + 1, left[t], 8 * size);
      if (ok[t] && !e) e = out[0] - 2 != words[t] || memcmp(out + 2, w[t], words[t] * 8);
      if (e && bad++ < 5) printf("case %ld run %d: result %d (%d), place 0 %ld (%ld), words %ld (%d), registers %s, inputs %s\n", cases, t, r, ok[t], h[0], want[t], out[0] - 2, words[t], memcmp(after, mine, sizeof mine) ? "changed" : "kept", memcmp(h + 1, left[t], 8 * size) ? "changed" : "kept");
      if (ok[t] && words[t] > 0) {
        memcpy(h, g[t], regs * 8); out[0] = 2; out[1] = 2 + words[t] / 2 - most < 2 ? 2 : 2 + words[t] / 2 - most; long end = out[1] + most; out[end] = 77; r = call(h, out);
        if (r == 2) room++; if (out[end] != 77 && r == 2 || memcmp(after, mine, sizeof mine)) { bad++; printf("case %ld: writes behind the end, or changes registers\n", cases); }
      }
      free(g[t]); free(h); free(w[t]); free(left[t]);
    }
  }
  printf("%ld pieces, %ld runs, %ld different, %ld times no room\n", cases, runs, bad, room); return bad != 0;
}
