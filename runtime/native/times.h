// One step of a fingerprint for a whole value, see spec/stla/spec/Stamp.java. In a file of its own because the library for tests in Java has it, too.
#include <stdint.h>
#if defined(__x86_64__)
#include <immintrin.h>
#elif defined(__aarch64__)
#include <arm_neon.h>
#if defined(__linux__)
#include <sys/auxv.h>
#endif
#endif
#if defined(__x86_64__)
__attribute__((target("pclmul"))) static uint64_t times(uint64_t a, uint64_t b, uint64_t p, uint64_t m) {
#define BY(x, y) ({ __m128i v_ = _mm_clmulepi64_si128(_mm_cvtsi64_si128((long long) (x)), _mm_cvtsi64_si128((long long) (y)), 0); (unsigned __int128) (uint64_t) _mm_cvtsi128_si64(_mm_unpackhi_epi64(v_, v_)) << 64 | (uint64_t) _mm_cvtsi128_si64(v_); })
#elif defined(__aarch64__)
#if defined(__clang__)
__attribute__((target("aes")))
#else
__attribute__((target("+aes")))
#endif
static uint64_t times(uint64_t a, uint64_t b, uint64_t p, uint64_t m) {
#define BY(x, y) ((unsigned __int128) vmull_p64((poly64_t) (x), (poly64_t) (y)))
#endif
#if defined(BY)
  // In a product of two numbers whose highest bit has no x, the highest bit is empty: `<< 1` makes it one of them again, with 128 bits. Its lower half has a factor x^64, and is divided by the polynomial.
  unsigned __int128 z = BY(a, b) << 1; uint64_t l = (uint64_t) z, q = l ^ (uint64_t) (BY(l, m) << 1);
  return (uint64_t) (z >> 64) ^ (uint64_t) (BY(q, p) << 1 >> 64);
}
static int can(void) {
  static int is; int k = __atomic_load_n(&is, __ATOMIC_RELAXED); if (k) return k > 1;
#if defined(__APPLE__)
  k = 2; // all Macs
#elif defined(__x86_64__)
  k = __builtin_cpu_supports("pclmul") ? 2 : 1;
#else
  k = getauxval(AT_HWCAP) & 1 << 4 ? 2 : 1; // HWCAP_PMULL
#endif
  __atomic_store_n(&is, k, __ATOMIC_RELAXED); return k > 1;
}
#endif
/// `a` times `b` modulo the polynomial `p` of a fingerprint (see FP64): the highest bit of each number is the one without x, the lowest one is x^63. `p` is without its x^64, and `m` is x^128 divided by it, without its x^64.
uint64_t stla_times(uint64_t a, uint64_t b, uint64_t p, uint64_t m) {
#if defined(BY)
  if (can()) return times(a, b, p, m);
#endif
  uint64_t r = 0; for (int i = 0; i < 64; i++) { r = r >> 1 ^ (-(r & 1) & p); r ^= a & -(b >> i & 1); } return r;
}
