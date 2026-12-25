/* The only C in this program: the stacks of its threads. Blood gives the threads of its pool 8 MiB each and has no way to ask for
 * more, but code that was ML is deeply recursive: some theories need more than 40 MiB. */
#define _GNU_SOURCE
#include <pthread.h>
#include <sys/mman.h>
#include <sys/resource.h>
#include <unistd.h>

/* The lowest part of a stack cannot be used, so that its end is an error and not other memory. */
enum { GUARD = 65536 };

/* Blood calls this function of the C library for each thread that it starts; this one stands in for it. A stack gets 1 GiB of
 * addresses, of which only the used part becomes memory, or a 64th of what the process may have (ulimit -v). */
int pthread_attr_setstacksize(pthread_attr_t *attr, size_t size) {
    static const char text[] = "There is no room for the stack of another thread: the limit on address space (ulimit -v) is too low.\n";
    struct rlimit limit;
    size_t n = (size_t)1 << 30;
    if (getrlimit(RLIMIT_AS, &limit) == 0) while (n > size && n > limit.rlim_cur / 64) n /= 2;
    for (; n >= size && n > 0; n /= 2) {
        char *p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE | MAP_STACK, -1, 0);
        if (p == MAP_FAILED) continue;
        mprotect(p, GUARD, PROT_NONE);
        return pthread_attr_setstack(attr, p, n);
    }
    /* Blood would go on, and others would wait for this thread for ever. */
    _exit(write(2, text, sizeof text - 1) < 0 ? 2 : 1);
}

/* How many bytes the thread that calls this has for its stack, from here on. */
size_t stack_left(void) {
    pthread_attr_t attr;
    void *low;
    size_t n;
    if (pthread_getattr_np(pthread_self(), &attr) != 0) return 0;
    int e = pthread_attr_getstack(&attr, &low, &n);
    pthread_attr_destroy(&attr);
    char *here = __builtin_frame_address(0);
    return e != 0 || here < (char *)low + GUARD ? 0 : (size_t)(here - (char *)low) - GUARD;
}
