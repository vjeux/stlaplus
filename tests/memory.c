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
  printf("%llu checks, all right\n", (unsigned long long) count);
}
