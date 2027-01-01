// Checks runtime/native/memory.c: cc -O2 -march=native tests/memory.c runtime/native/system.c -lm -o memory && ./memory
//
// Copies with all lengths up to 80 elements and all distances up to 90 in both directions, from all places in a word and more,
// and some long ones, against copies made one element at a time by way of another buffer. Everything around the target has to stay
// as it was.
#include "../runtime/native/memory.c"
#include <stdio.h>
#include <stdlib.h>

enum { ROOM = 1 << 20 };
void stla_thread(uint32_t id) { (void) id; } // room.c has threads
static unsigned char want[ROOM], other[ROOM];
static uint64_t seed = 1, count;

static uint64_t next(void) { seed ^= seed << 13; seed ^= seed >> 7; seed ^= seed << 17; return seed; }

static void check(void (*copy)(size_t, size_t, size_t), size_t size, size_t to, size_t from, size_t n, size_t around) {
  size_t low = (to < from ? to : from) * size, high = ((to > from ? to : from) + n) * size;
  low = low > around ? low - around : 0;
  high = high + around < ROOM ? high + around : ROOM;
  for (size_t i = low; i < high; i++) want[i] = (unsigned char) (heap[i] = (char) next());
  memcpy(other, want + from * size, n * size);
  memcpy(want + to * size, other, n * size);
  copy(to, from, n);
  count++;
  if (memcmp(want + low, heap + low, high - low)) { printf("wrong: size %zu to %zu from %zu n %zu\n", size, to, from, n); exit(1); }
}

/// UTF-8 after table 3-7 of the Unicode standard: which bytes may follow which. What can't go on is one U+FFFD.
static size_t plain(const unsigned char *b, size_t n, uint16_t *a) {
  static const unsigned char row[9][6] = {{0xc2, 0xdf, 0x80, 0xbf, 1}, {0xe0, 0xe0, 0xa0, 0xbf, 2}, {0xe1, 0xec, 0x80, 0xbf, 2}, {0xed, 0xed, 0x80, 0xbf, 2}, {0xee, 0xef, 0x80, 0xbf, 2}, {0xf0, 0xf0, 0x90, 0xbf, 3}, {0xf1, 0xf3, 0x80, 0xbf, 3}, {0xf4, 0xf4, 0x80, 0x8f, 3}};
  size_t at = 0;
  for (size_t i = 0; i < n; ) {
    unsigned char c = b[i++]; if (c < 128) { a[at++] = c; continue; } const unsigned char *r = 0; for (int k = 0; k < 8; k++) if (c >= row[k][0] && c <= row[k][1]) r = row[k]; if (!r) { a[at++] = 0xfffd; continue; }
    uint32_t v = c & (r[4] == 1 ? 31 : r[4] == 2 ? 15 : 7); int k = 0; while (k < r[4] && i < n && b[i] >= (k ? 0x80 : r[2]) && b[i] <= (k ? 0xbf : r[3])) { v = v * 64 + b[i++] % 64; k++; }
    if (k < r[4] || v / 0x800 == 0x1b) a[at++] = 0xfffd; else if (v < 0x10000) a[at++] = (uint16_t) v; else { a[at++] = (uint16_t) (0xd7c0 + v / 1024); a[at++] = (uint16_t) (0xdc00 + v % 1024); }
  }
  return at;
}
int main(void) {
  if (stla_reserve((size_t) 1 << 36, ROOM) || stla_commit(ROOM, 1)) { puts("no memory"); return 1; }
  void (*copies[])(size_t, size_t, size_t) = {stla_copy8, stla_copy16, stla_copy32};
  for (int k = 0; k < 3; k++)
    for (size_t place = 100; place < 116; place++)
      for (size_t n = 0; n <= 80; n++)
        for (size_t d = 0; d <= 90; d++) { check(copies[k], (size_t) 1 << k, place + d, place, n, 40); check(copies[k], (size_t) 1 << k, place, place + d, n, 40); }
  for (int i = 0; i < 20000; i++) {
    int k = (int) (next() % 3);
    size_t all = (size_t) ROOM >> k, n = next() % (i % 10 ? 3000 : all / 2), to = next() % (all - n), from = i & 1 ? next() % (all - n) : to + next() % 200;
    if (from + n > all) continue;
    check(copies[k], (size_t) 1 << k, to, from, n, 100);
  }
  for (size_t at = 0; at < 70; at++)
    for (size_t n = 0; n < 300; n++) {
      for (size_t i = 0; i < 2000; i++) want[i] = (unsigned char) (heap[i] = (char) next());
      for (size_t i = at * 4; i < (at + n) * 4; i++) want[i] = 0;
      stla_clear(at, n);
      count++;
      if (memcmp(want, heap, 2000)) { printf("wrong: clear %zu %zu\n", at, n); return 1; }
    }
  for (size_t at = 0; at < 200; at++)
    for (uint32_t v = 0; v < 70000; v += 77) {
      for (size_t i = 0; i < 500; i++) want[i] = (unsigned char) (heap[i] = (char) next());
      want[at] = (unsigned char) v; stla_put8(at, v);
      want[at * 2] = (unsigned char) v; want[at * 2 + 1] = (unsigned char) (v >> 8); stla_put16(at, v);
      count++;
      if (memcmp(want, heap, 500)) { printf("wrong: put %zu %u\n", at, v); return 1; }
    }
  // UTF-8, right and broken, from all places in a word, and with any room for the chars.
  static uint16_t out[2000];
  for (int k = 0; k < 600000; k++) {
    size_t n = next() % (k % 50 ? 70 : 600), from = 64 + next() % 8, to = 1000 + next() % 4; int kind = (int) (next() % 5);
    for (size_t i = 0; i < n; ) {
      uint32_t c = kind == 0 || (kind < 3 && next() % 30) ? next() % 128 : kind == 3 ? next() % 256 : next() % 3 == 0 ? next() % 0x800 : next() % 3 == 0 ? 0xd000 + next() % 0x1000 : next() % 0x110000; unsigned char e[4]; size_t m = 1;
      if (kind == 3 || c < 128) e[0] = (unsigned char) c; else if (c < 0x800) { m = 2; e[0] = (unsigned char) (0xc0 | c >> 6); } else if (c < 0x10000) { m = 3; e[0] = (unsigned char) (0xe0 | c >> 12); } else { m = 4; e[0] = (unsigned char) (0xf0 | c >> 18); }
      for (size_t q = 1; q < m; q++) e[q] = (unsigned char) (0x80 | (c >> 6 * (m - 1 - q) & 63)); if (kind == 4 && next() % 9 == 0) e[next() % m] = (unsigned char) next();
      for (size_t q = 0; q < m && i < n; q++) heap[from + i++] = (char) e[q];
    }
    size_t all = plain((const unsigned char *) heap + from, n, out), most = next() % 3 ? all : next() % (all + 1), made = most; if (made && made < all && out[made - 1] >= 0xd800 && out[made - 1] < 0xdc00) made--;
    uint16_t *a = (uint16_t *) heap + to; for (size_t i = 0; i < all + 20; i++) a[i] = 0x1234; count += 2;
    if (stla_utf8_size(from, n) != all) { printf("wrong: how many chars %zu bytes are\n", n); return 1; }
    if (stla_utf8(to, most, from, n) != made || memcmp(a, out, made * 2)) { printf("wrong: the chars of %zu bytes\n", n); return 1; }
    for (size_t i = made; i < all + 20; i++) if (a[i] != 0x1234) { printf("wrong: a char behind the %zu of %zu bytes\n", made, n); return 1; }
  }
  // A few chars in others, made from few letters, so that they nearly stand there again and again.
  for (int k = 0; k < 400000; k++) {
    uint16_t *v = (uint16_t *) heap + 100 + next() % 8, *w = (uint16_t *) heap + 1000 + next() % 8; size_t n = next() % 90, m = 1 + next() % 12, from = next() % (n + 1); uint16_t few = 2 + next() % 3, high = next() % 4 ? 0 : 0x6100;
    for (size_t i = 0; i < 120; i++) v[i] = (uint16_t) ('a' + next() % few + (next() % 9 ? 0 : high)); for (size_t i = 0; i < m; i++) w[i] = (uint16_t) ('a' + next() % few);
    if (m <= n && next() % 3 == 0) memcpy(w, v + next() % (n - m + 1), m * 2);
    size_t is = n; for (size_t i = from; i + m <= n; i++) if (!memcmp(v + i, w, m * 2)) { is = i; break; }
    size_t got = stla_index((size_t) (v - (uint16_t *) heap), n, (size_t) (w - (uint16_t *) heap), m, from); count++;
    if (got != is) { printf("wrong: index n %zu m %zu from %zu: %zu and not %zu\n", n, m, from, got, is); return 1; }
  }
  printf("%llu checks, all right\n", (unsigned long long) count);
}
