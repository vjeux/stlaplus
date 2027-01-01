/* Two threads, each writes its own word and then looks at the other one's: one of them at least has to see something. The runtime stands on that where threads wait for a monitor and where they stop for a collection (`VM.show` in runtime/thread.blood).
   ./order KIND ROUNDS, and KIND says how the word is written: `exchange` is what the runtime does, `store` is enough by the rules of C and of each processor, and `plain` has no order, which is the mistake that this has to find. It ends with 1 if neither saw the other in some round.
   Programs for ARM that QEMU 10.1 runs on x86-64 have another order: there `store` is wrong, too, in one of some thousand rounds, and `exchange` is right. */
#include <pthread.h>
#include <sched.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>

static struct { _Alignas(128) atomic_int v; } word[2], done[2];
static int *seen[2], rounds; static char kind;

static void *run(void *v) {
  int me = v != 0; volatile int z = 0;
  for (int k = 1; k <= rounds; k++) {
    // Not always at the same moment.
    for (int i = k * (me ? 7 : 3) % 13; i > 0; i--) z++;
    if (kind == 'e') atomic_exchange(&word[me].v, k); else if (kind == 's') atomic_store(&word[me].v, k); else atomic_store_explicit(&word[me].v, k, memory_order_relaxed);
    seen[me][k] = (kind == 'p' ? atomic_load_explicit(&word[!me].v, memory_order_relaxed) : atomic_load(&word[!me].v)) == k;
    atomic_store(&done[me].v, k);
    for (int i = 0; atomic_load(&done[!me].v) < k; i++) if (i > 1000) sched_yield();
  }
  return 0;
}

int main(int n, char **a) {
  if (n != 3) { fprintf(stderr, "order exchange|store|plain ROUNDS\n"); return 2; }
  kind = a[1][0]; rounds = atoi(a[2]); pthread_t t; int wrong = 0;
  for (int i = 0; i < 2; i++) seen[i] = calloc(rounds + 1, sizeof(int));
  pthread_create(&t, 0, run, &kind); run(0); pthread_join(t, 0);
  for (int k = 1; k <= rounds; k++) wrong += !seen[0][k] && !seen[1][k];
  printf("%s: %d rounds, in %d of them neither saw the other\n", a[1], rounds, wrong); return wrong != 0;
}
