// What the C library has and is easier to write in C++ than in Blood.
#include <stdlib.h>
#include <string.h>

/// A merge sort, as in glibc: elements that compare equal stay in their order.
static void sort(char *a, char *b, size_t n, size_t size, int (*cmp)(const void *, const void *)) {
  if (n < 2) return;
  size_t k = n / 2, i = 0, j = k, to = 0;
  sort(a, b, k, size, cmp);
  sort(a + k * size, b, n - k, size, cmp);
  while (i < k && j < n) {
    char *x = cmp(a + i * size, a + j * size) <= 0 ? a + i++ * size : a + j++ * size;
    memcpy(b + to++ * size, x, size);
  }
  memcpy(b + to * size, a + i * size, (k - i) * size);
  memcpy(a, b, (to + k - i) * size);
}
extern "C" void qsort(void *a, size_t n, size_t size, int (*cmp)(const void *, const void *)) {
  char *b = (char *)malloc(n * size);
  sort((char *)a, b, n, size, cmp);
  free(b);
}
