#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
int main(int n, char **a) { FILE *f = fopen(a[1], "rb"); int len; long cases = 0, runs = 0, bad = 0, div = 0, room = 0; unsigned char *p = mmap(0, 1 << 24, 7, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  while (fread(&len, 4, 1, f) == 1) { int regs, most, k; fread(p, 1, len, f); fread(&regs, 4, 1, f); fread(&most, 4, 1, f); fread(&k, 4, 1, f); cases++;
    for (int t = 0; t < k; t++) { long *g = malloc((regs + 2) * 8), *out = malloc(8 * 200000); fread(g, 8, regs, f); g[regs] = g[regs + 1] = 0x5a5a5a5a5a5aL; int ok; fread(&ok, 4, 1, f); if (ok < 0) { div++; free(g); free(out); continue; } long want; int words; fread(&want, 8, 1, f); fread(&words, 4, 1, f); long *w = malloc(8 * (words + 1)); fread(w, 8, words, f); runs++;
      long *h = malloc((regs + 2) * 8); memcpy(h, g, (regs + 2) * 8); out[0] = 2; out[1] = 200000 - most; int r = ((int (*)(long *, long *)) p)(h, out);
      int e = r != ok || h[0] != want || h[regs] != g[regs] || h[regs + 1] != g[regs + 1]; if (ok && !e) e = out[0] - 2 != words || memcmp(out + 2, w, words * 8);
      if (e && bad++ < 5) printf("case %ld run %d: result %d (%d), place 0 %ld (%ld), words %ld (%d)\n", cases, t, r, ok, h[0], want, out[0] - 2, words);
      if (ok && words > 0) { memcpy(h, g, (regs + 2) * 8); out[0] = 2; out[1] = 2 + words / 2 - most < 2 ? 2 : 2 + words / 2 - most; long end = out[1] + most; out[end] = 77; r = ((int (*)(long *, long *)) p)(h, out); if (r == 2) room++; if (out[end] != 77 && r == 2) { bad++; printf("writes behind the end\n"); } }
      free(g); free(out); free(h); free(w); } }
  printf("%ld pieces, %ld runs, %ld different, %ld skipped (division), %ld times no room\n", cases, runs, bad, div, room); return bad != 0; }
