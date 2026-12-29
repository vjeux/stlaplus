// The parts of the C++ standard library that are no templates, written for this project.
#include <charconv>
#include <condition_variable>
#include <format>
#include <fstream>
#include <functional>
#include <iostream>
#include <optional>
#include <sstream>
#include <stla_hash>
#include <string>
#include <thread>
#include <variant>
#include <stdexcept>
#include <stdlib.h>
#include <unistd.h>

void *operator new(size_t n) { void *p = malloc(n); if (!p) throw std::bad_alloc(); return p; }
void *operator new[](size_t n) { return operator new(n); }
void operator delete(void *p) noexcept { free(p); }
void operator delete[](void *p) noexcept { free(p); }
void operator delete(void *p, size_t) noexcept { free(p); }
void operator delete[](void *p, size_t) noexcept { free(p); }

namespace std {
void __throw_out_of_range(const char *s) { throw out_of_range(s); }
void __throw_bad_function_call() { throw bad_function_call(); }
void __throw_bad_optional_access() { throw bad_optional_access(); }
void __throw_bad_variant_access() { throw bad_variant_access(); }
void stla_no_threads() { fflush(stdout); fputs("work in several threads is not ported\n", stderr); _Exit(3); }
#ifdef STLA_THREADS_IN_TURN
stla_work *stla_waiting;
void stla_work_all() noexcept { while (stla_work *w = stla_waiting) { stla_waiting = w->m_next; w->m_f(); w->m_done = true; } }
/// As on a machine with one processor: a program that would start one thread for each then starts one.
unsigned thread::hardware_concurrency() noexcept { return 1; }
#else
unsigned thread::hardware_concurrency() noexcept { return unsigned(sysconf(_SC_NPROCESSORS_ONLN)); }
#endif

/// MurmurHash64A by Austin Appleby, which is in the public domain.
size_t stla_hash_bytes(const void *p, size_t n, size_t seed) noexcept {
  const size_t mul = 0xc6a4a7935bd1e995ul;
  const char *s = static_cast<const char *>(p), *end = s + (n & ~size_t(7));
  size_t h = seed ^ (n * mul);
  for (; s != end; s += 8) {
    size_t w;
    memcpy(&w, s, 8);
    w *= mul;
    w ^= w >> 47;
    h ^= w * mul;
    h *= mul;
  }
  if (n & 7) {
    size_t w = 0;
    for (int i = int(n & 7) - 1; i >= 0; --i) w = (w << 8) + (unsigned char)s[i];
    h ^= w;
    h *= mul;
  }
  h ^= h >> 47;
  h *= mul;
  h ^= h >> 47;
  return h;
}

/// The sizes that tables take, each about 1/8 larger than the one before.
static const size_t primes[] = {  17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67, 71, 73, 79,
  83, 89, 97, 103, 109, 113, 127, 137, 139, 149, 157, 167, 179, 193, 199, 211,
  227, 241, 257, 277, 293, 313, 337, 359, 383, 409, 439, 467, 503, 541, 577, 619,
  661, 709, 761, 823, 887, 953, 1031, 1109, 1193, 1289, 1381, 1493, 1613, 1741, 1879, 2029,
  2179, 2357, 2549, 2753, 2971, 3209, 3469, 3739, 4027, 4349, 4703, 5087, 5503, 5953, 6427, 6949,
  7517, 8123, 8783, 9497, 10273, 11113, 12011, 12983, 14033, 15173, 16411, 17749, 19183, 20753, 22447, 24281,
  26267, 28411, 30727, 33223, 35933, 38873, 42043, 45481, 49201, 53201, 57557, 62233, 67307, 72817, 78779, 85229,
  92203, 99733, 107897, 116731, 126271, 136607, 147793, 159871, 172933, 187091, 202409, 218971, 236897, 256279, 277261, 299951,
  324503, 351061, 379787, 410857, 444487, 480881, 520241, 562841, 608903, 658753, 712697, 771049, 834181, 902483, 976369, 1056323,
  1142821, 1236397, 1337629, 1447153, 1565659, 1693859, 1832561, 1982627, 2144977, 2320627, 2510653, 2716249, 2938679, 3179303, 3439651, 3721303,
  4026031, 4355707, 4712381, 5098259, 5515729, 5967347, 6456007, 6984629, 7556579, 8175383, 8844859, 9569143, 10352717, 11200489, 12117689, 13109983,
  14183539, 15345007, 16601593, 17961079, 19431899, 21023161, 22744717, 24607243, 26622317, 28802401, 31160981, 33712729, 36473443, 39460231, 42691603, 46187573,
  49969847, 54061849, 58488943, 63278561, 68460391, 74066549, 80131819, 86693767, 93793069, 101473717, 109783337, 118773397, 128499677, 139022417, 150406843, 162723577,
  176048909, 190465427, 206062531, 222936881, 241193053, 260944219, 282312799, 305431229, 330442829, 357502601, 386778277, 418451333, 452718089, 489790921, 529899637, 573292817,
  620239453, 671030513, 725980837, 785430967, 849749479, 919334987, 994618837, 1076067617, 1164186217, 1259520799, 1362662261, 1474249943, 1594975441, 1725587117, 1866894511, 2019773507,
  2185171673, 2364114217, 2557710269, 2767159799, 2993761039, 3238918481, 3504151727, 3791104843, 4101556399, 4294967291, 6442450933, 8589934583, 12884901857, 17179869143, 25769803693, 34359738337,
  51539607367, 68719476731, 103079215087, 137438953447, 206158430123, 274877906899, 412316860387, 549755813881, 824633720731, 1099511627689, 1649267441579,
};
static const unsigned char small_primes[] = {2, 2, 2, 3, 5, 5, 7, 7, 11, 11, 11, 11, 13, 13};
size_t stla_next_size(size_t n, float max_load, size_t &resize) {
  size_t r;
  if (n < sizeof small_primes) {
    if (n == 0) return 1;
    r = small_primes[n];
  } else {
    const size_t *a = primes, *b = primes + sizeof primes / sizeof *primes;
    while (a != b) { const size_t *m = a + (b - a) / 2; if (*m < n) a = m + 1; else b = m; }
    r = *a;
  }
  resize = size_t(__builtin_floor(double(r) * double(max_load)));
  return r;
}

// ---------------------------------------------------------------- streams

void ostream::padded(const char *s, size_t n) {
  streamsize pad = m_width - streamsize(n);
  m_width = 0;
  if (!(m_flags & left)) for (; pad > 0; --pad) put_bytes(&m_fill, 1);
  put_bytes(s, n);
  for (; pad > 0; --pad) put_bytes(&m_fill, 1);
}
ostream &ostream::number(unsigned long long v, bool negative, unsigned) {
  char b[32];
  int i = 32;
  unsigned base = m_flags & hex ? 16 : m_flags & oct ? 8 : 10;
  const char *digits = m_flags & uppercase ? "0123456789ABCDEF" : "0123456789abcdef";
  bool zero = v == 0;
  do { b[--i] = digits[v % base]; v /= base; } while (v);
  if (base != 10) {
    if ((m_flags & showbase) && !zero) { if (base == 16) b[--i] = m_flags & uppercase ? 'X' : 'x'; b[--i] = '0'; }
  } else if (negative) b[--i] = '-';
  else if (m_flags & showpos) b[--i] = '+';
  padded(b + i, 32 - i);
  return *this;
}
ostream &ostream::operator<<(bool b) { if (m_flags & boolalpha) return *this << (b ? "true" : "false"); return number(b, false, 32); }
ostream &ostream::operator<<(const void *p) { char b[32]; int n = snprintf(b, sizeof b, "%p", p); padded(p ? b : "0", p ? n : 1); return *this; }
ostream &ostream::operator<<(double v) {
  char f[16], b[1100];
  int i = 0;
  f[i++] = '%';
  if (m_flags & showpos) f[i++] = '+';
  if (m_flags & showpoint) f[i++] = '#';
  unsigned kind = m_flags & floatfield;
  bool up = (m_flags & uppercase) != 0;
  if (kind != floatfield) { f[i++] = '.'; f[i++] = '*'; }
  f[i++] = kind == fixed ? (up ? 'F' : 'f') : kind == scientific ? (up ? 'E' : 'e') : kind == floatfield ? (up ? 'A' : 'a') : up ? 'G' : 'g';
  f[i] = 0;
  int n = kind == floatfield ? snprintf(b, sizeof b, f, v) : snprintf(b, sizeof b, f, int(m_precision), v);
  padded(b, n);
  return *this;
}

int istream::get() { m_count = 0; if (!good()) { setstate(failbit); return -1; } int x = look(); if (x < 0) setstate(eofbit | failbit); else { skip(); m_count = 1; } return x; }
size_t istream::get_bytes(char *to, size_t n) { size_t i = 0; for (; i < n; ++i) { int x = look(); if (x < 0) break; to[i] = char(x); skip(); } return i; }
bool istream::word(string &s) {
  if (!good()) { setstate(failbit); return false; }
  int x;
  while (isspace(x = look())) skip();
  if (x < 0) { setstate(eofbit | failbit); return false; }
  s.clear();
  while ((x = look()) >= 0 && !isspace(x)) { s.push_back(char(x)); skip(); }
  if (x < 0) setstate(eofbit);
  return true;
}
bool istream::integer(unsigned long long &v, bool &negative) {
  if (!good()) { setstate(failbit); return false; }
  int x;
  while (isspace(x = look())) skip();
  negative = x == '-';
  if (x == '-' || x == '+') { skip(); x = look(); }
  bool any = false;
  v = 0;
  for (; x >= '0' && x <= '9'; x = look()) { v = v * 10 + (x - '0'); any = true; skip(); }
  if (x < 0) setstate(eofbit);
  if (!any) { setstate(failbit); return false; }
  return true;
}
istream &istream::operator>>(double &v) { string s; if (word(s)) { char *e; v = strtod(s.c_str(), &e); if (*e) setstate(failbit); } return *this; }
istream &getline(istream &i, string &s, char stop) {
  if (!i.good()) { i.setstate(ios_base::failbit); return i; }
  s.clear();
  int x;
  bool any = false;
  while ((x = i.look()) >= 0) { i.skip(); any = true; if (x == (unsigned char)stop) return i; s.push_back(char(x)); }
  i.setstate(any ? ios_base::eofbit : ios_base::eofbit | ios_base::failbit);
  return i;
}
ostream &operator<<(ostream &o, istream *i) { int c; bool any = false; while ((c = i->get()) >= 0) { o.put(char(c)); any = true; } if (!any) o.setstate(ios_base::failbit); return o; }
size_t ifstream::get_bytes(char *to, size_t n) { if (!m_f || n == 0) return 0; size_t i = 0; if (m_next >= 0) { to[i++] = char(m_next); m_next = -2; } else if (m_next == -1) return 0; i += fread(to + i, 1, n - i, m_f); if (i) m_last = (unsigned char)to[i - 1]; return i; }

/// Standard output and errors, through the C library.
class stla_c_ostream : public ostream {
  bool m_err;
protected:
  void put_bytes(const char *s, size_t n) override { fwrite(s, 1, n, m_err ? stderr : stdout); }
public:
  explicit stla_c_ostream(bool err) : m_err(err) {}
  ostream &flush() override { fflush(m_err ? stderr : stdout); return *this; }
};
class stla_c_istream : public istream {
  int m_next = -2, m_last = -1;
protected:
  int look() override { if (m_next == -2) m_next = fgetc(stdin); return m_next; }
  void skip() override { m_last = m_next; m_next = -2; }
  bool back() override { if (m_last < 0 || m_next >= 0) return false; m_next = m_last; m_last = -1; return true; }
};
static stla_c_ostream out(false), err(true), log(true);
static stla_c_istream in;
ostream &cout = out;
ostream &cerr = err;
ostream &clog = log;
istream &cin = in;

string stla_format(string_view f, const string *args, size_t n) {
  string r;
  size_t k = 0;
  for (size_t i = 0; i < f.size(); ++i) {
    char c = f[i];
    if ((c == '{' || c == '}') && i + 1 < f.size() && f[i + 1] == c) { r.push_back(c); ++i; }
    else if (c == '{') { if (i + 1 >= f.size() || f[i + 1] != '}' || k >= n) { fputs("std::format with this format is not ported\n", stderr); _Exit(3); } r += args[k++]; ++i; }
    else r.push_back(c);
  }
  return r;
}

from_chars_result from_chars(const char *a, const char *b, double &v) {
  string s(a, b - a);
  char *e;
  if (s.empty() || s[0] == '+' || istream::isspace(s[0])) return {a, errc::invalid_argument};
  double x = strtod(s.c_str(), &e);
  if (e == s.c_str()) return {a, errc::invalid_argument};
  v = x;
  return {a + (e - s.c_str()), errc{}};
}
} // namespace std
