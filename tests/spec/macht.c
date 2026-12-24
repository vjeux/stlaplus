// Runs the pieces of code that MachT has written, and compares: the result, the words written, the inputs, and that registers which belong to the
// caller come back as they were. Each piece runs again with too little room for its next states.
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
static unsigned char *p; static long before[6], after[6];
__attribute__((noinline)) static int call(long *g, long *o) {
  int r;
  __asm__ volatile("mov $0x1111, %%rbx\n mov $0x2222, %%r12\n mov $0x3333, %%r13\n mov $0x4444, %%r14\n mov $0x5555, %%r15\n push %%rbp\n mov $0x6666, %%rbp\n mov %%rsp, %2\n sub $256, %%rsp\n and $-16, %%rsp\n call *%5\n mov %2, %%rsp\n mov %%rbp, %%rcx\n pop %%rbp\n"
    "mov %%rbx, %1\n mov %%r12, 8+%1\n mov %%r13, 16+%1\n mov %%r14, 24+%1\n mov %%r15, 32+%1\n mov %%rcx, 40+%1\n"
    : "=a"(r), "=m"(after), "=m"(before[0]) : "D"(g), "S"(o), "m"(p) : "rbx", "rcx", "rdx", "r8", "r9", "r10", "r11", "r12", "r13", "r14", "r15", "memory", "cc");
  return r;
}
int main(int n, char **a) {
  FILE *f = fopen(a[1], "rb"); int len; long cases = 0, runs = 0, bad = 0, room = 0; p = mmap(0, 1 << 24, 7, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  static const long mine[6] = {0x1111, 0x2222, 0x3333, 0x4444, 0x5555, 0x6666}; enum { MOST = 400000 }; long *out = malloc(8 * (MOST + 4)), *in[10];
  while (fread(&len, 4, 1, f) == 1) {
    int regs, most, k, size; memset(p, 0xcc, 1 << 12); fread(p, 1, len, f); p[len] = 0xcc; fread(&regs, 4, 1, f); fread(&most, 4, 1, f); fread(&k, 4, 1, f); cases++;
    long *g[10], *w[10], *left[10], want[10]; int ok[10], words[10]; long here = ftell(f);
    // The number of inputs stands behind the runs, so the file is read twice.
    size = 0; for (int pass = 0; pass < 2; pass++) {
      fseek(f, here, SEEK_SET);
      for (int t = 0; t < k; t++) {
        g[t] = malloc((regs + 2) * 8); fread(g[t], 8, regs, f); fread(&ok[t], 4, 1, f); fread(&want[t], 8, 1, f); fread(&words[t], 4, 1, f); w[t] = malloc(8 * (words[t] + 1)); fread(w[t], 8, words[t], f);
        left[t] = malloc(8 * 16); if (pass) fread(left[t], 8, size, f); else { long at = ftell(f); (void) at; int q; (void) q; fseek(f, 0, SEEK_CUR); }
        if (!pass) { free(g[t]); free(w[t]); free(left[t]); if (t == 0) { break; } }
      }
      if (!pass) { // find the number of inputs: it is the one with which all runs end where a number between 1 and 8 says the same
        for (int s = 1; s <= 8 && !size; s++) {
          fseek(f, here, SEEK_SET); int good = 1;
          for (int t = 0; t < k && good; t++) { int o, m; fseek(f, 8L * regs, SEEK_CUR); if (fread(&o, 4, 1, f) != 1 || o < 0 || o > 1) { good = 0; break; } fseek(f, 8, SEEK_CUR); if (fread(&m, 4, 1, f) != 1 || m < 0 || m > MOST) { good = 0; break; } fseek(f, 8L * m + 8L * s, SEEK_CUR); }
          int m; if (good && fread(&m, 4, 1, f) == 1 && m == s) size = s;
        }
        if (!size) { printf("case %ld: the file can't be read\n", cases); return 2; }
      }
    }
    fread(&size, 4, 1, f);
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
