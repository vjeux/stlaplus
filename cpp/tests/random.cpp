// Writes random C++ programs, to compare what a compiler and the translator make of them.
//
//   random DIRECTORY COUNT [SEED [RUNTIME]]
//
// writes p0.cpp ... and main.cpp; they are one program: `main N` runs the N-th, and `main init` prints what happened
// before `main`. With the directory of the runtime (cpp/runtime) it also writes what the translator and Blood need:
//
//   random T/src 100 1 cpp/runtime
//   g++ -march=x86-64 -std=gnu++20 -fwrapv -w T/src/main.cpp T/src/p{0..99}.cpp -o T/original
//   translator all T/src/translate.txt T/src T/units
//   cd T/src/blood && blood build --dev -o ../../port
//
// Nearly every operand, argument, index, condition and initializer prints, changes something, or throws when its turn
// comes, so that a wrong order or a lost evaluation shows at once. Where C++ leaves the order open the programs use it
// all the same: the port has to do what GCC does, which the originals are compiled with. Signed overflow wraps (-fwrapv).
// What GCC does with nested sums and with sums that are stored in a smaller type depends on more than the C++ code shows;
// the programs keep such operands apart, see `own`. Some GCCs make code for newer processors by default; with -O2 they join
// a multiplication and an addition into one instruction, which rounds once instead of twice. So -march=x86-64 is there.

#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>
#include <vector>
using std::string;

static uint64_t state;
static uint64_t rnd() { state ^= state << 13; state ^= state >> 7; state ^= state << 17; return state * 0x2545F4914F6CDD1Dull; }
static int R(int n) { return int((rnd() >> 33) % uint64_t(n)); }
static bool one(int n) { return R(n) == 0; }
template <class T> static const T &pick(const std::vector<T> &v) { return v[R(v.size())]; }
static string S(long n) { return std::to_string(n); }

static const char *const prelude = R"(// Written by random.cpp.
#include <exception>
#include <functional>
#include <initializer_list>
#include <math.h>
#include <new>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <string>
#include <utility>
#include <vector>

extern bool quiet;
extern int fuse, count, budget;
extern long total;
extern int early[200000];
extern int earlies;
void show(int id, long long v);
#include "zoo.h"
void showd(int id, double v);
void tick();

struct Broken { int n; Broken(int n) : n(n) {} Broken(const Broken &o) : n(o.n) { show(9001, n); } virtual ~Broken() { show(9002, n); } virtual int kind() const { return 1; } };
struct Worse : Broken { long more; Worse(int n) : Broken(n), more(n * 3l) {} int kind() const override { return 2; } };
struct Other { int a, b; };

// Throws when its turn comes.
inline void boom(int id) { tick(); if (++count == fuse) { switch (id & 7) { case 0: throw id; case 1: throw Worse(id); case 2: throw std::string("text ") + std::to_string(id); case 3: throw Other{id, -id}; case 4: throw (long)id; default: throw Broken(id); } } }
template <class T> T t(int id, T v) { show(id, (long long)v); return v; }
inline double t(int id, double v) { showd(id, v); return v; }
inline float t(int id, float v) { showd(id, v); return v; }
template <class T> T b(int id, T v) { boom(id); return t(id, v); }
template <class T> T &r(int id, T &v) { boom(id); show(id, (long long)v); return v; }
template <class T> T bump(int id, T &v) { v = T(v * 3 + 1); show(id, (long long)v); return v; }
template <class T> T *adr(int id, T &v) { show(id, 0); return &v; }
#ifdef __clang__
#define ALONE __attribute__((noinline))
#else
#define ALONE __attribute__((noipa))
#endif
// Shifts by too much: not in C++, but the processor does something, and a program compiled without knowing the number, too.
template <class A, class B> ALONE A over(A a, B n) { return a << n; }
template <class A> ALONE A down(A a, int n) { return a >> n; }
inline int whole(double d) { return d >= -1e9 && d <= 1e9 ? (int)d : -7; }
template <class T> inline T own(T v) { return v; }

// Says what happens to it.
struct N {
  int v;
  N() : v(0) { show(9010, v); }
  N(int x) : v(x) { boom(x & 1023); show(9011, v); }
  N(int id, int x) : v(x) { boom(id); show(id, v); }
  N(const N &o) : v(o.v) { boom(v & 1023); show(9012, v); }
  N(N &&o) : v(o.v) { o.v = -1; show(9013, v); }
  ~N() { show(9014, v); v = -99; }
  N &operator=(const N &o) { boom(9 + (v & 511)); show(9015, v); v = o.v; return *this; }
  N &operator=(N &&o) { show(9016, v); v = o.v; o.v = -2; return *this; }
  N &operator+=(const N &o) { show(9017, o.v); v += o.v; return *this; }
  N operator+(const N &o) const { show(9018, v); return N(v + o.v); }
  N &operator++() { show(9019, v); ++v; return *this; }
  N operator++(int) { show(9020, v); N old(*this); ++v; return old; }
  bool operator==(const N &o) const { show(9021, v); return v == o.v; }
  bool operator<(const N &o) const { show(9022, v); return v < o.v; }
  int &operator[](int i) { show(9023, i); return v; }
  int operator()(int a, int c) const { show(9024, a); return v ^ (a + 2 * c); }
  explicit operator bool() const { show(9025, v); return v & 1; }
  int get() const { return v; }
  N &self() { show(9026, v); return *this; }
  N twice() const & { show(9027, v); return N(v * 2); }
  N twice() && { show(9028, v); v *= 2; return std::move(*this); }
};
// A number with a name, and a pair of them.
struct Lit { int x; Lit() : x(-2) {} explicit Lit(int x) : x(x) {} Lit(int v, bool s) : x(v + v + (int)s) {} Lit operator~() const { return Lit(x ^ 1); } Lit operator^(bool s) const { Lit q; q.x = x ^ (unsigned)s; return q; } bool sign() const { return x & 1; } int var() const { return x >> 1; } bool operator==(Lit o) const { return x == o.x; } Lit &flip() { x ^= 1; return *this; } Lit &join(const Lit &o) { x += o.x; x = x * 2 + o.x; return *this; } void set(int v) { x = v; } unsigned index() const { return unsigned(x); } };
struct Two { int a; unsigned c; Two(int a, unsigned c) : a(a), c(c) {} Two() : a(1), c(2) {} int sum() const { return a + int(c); } Two swap() const { return Two(int(c), unsigned(a)); } Two &add(int k) { a += k; c -= k; return *this; } Two &mix(const Two &o) { a += o.a; c += o.a; a ^= int(o.c); return *this; } Two &operator+=(const Two &o) { a += int(o.c); c += o.a; return *this; } bool operator==(const Two &o) const { return a == o.a && c == o.c; } };
struct Bits { unsigned lo : 3; int mid : 9; unsigned long hi : 40; bool on : 1; signed char c : 4; };
union Mix { int i; unsigned u; unsigned char b[8]; float f; double d; };
template <class T> struct Box {
  T v; static int made;
  Box(T x) : v(x) { made++; }
  Box(const Box &o) : v(o.v) { made += 10; }
  ALONE ~Box() { made--; }      // from -O1 on, GCC 14 and 15 lose the decrement when it is inlined and runs because of an exception
  const T &get() const { return v; }
  T take() { T x = v; v = T(); return x; }
  template <class U> U as(int id) const { return U(t(id, v)); }
  Box &operator=(const Box &o) = default;
};
template <class T> int Box<T>::made = 0;
struct Shape { int w; Shape(int id, int w) : w(w) { show(id, area(1)); } virtual ~Shape() { show(9030, area(2)); } virtual int area(int k) const { return w * k; } virtual Shape &grow(int k) { w += k; return *this; } int twice(int k) { return area(k) + area(k + 1); } };
struct Named { int tag; Named(int g) : tag(g) { show(9031, name()); } virtual ~Named() { show(9032, tag); } virtual int name() const { return tag; } };
struct Square : Shape { int h; Square(int id, int w, int h) : Shape(id, w), h(h) { show(id, area(1)); } ~Square() { show(9033, area(2)); } int area(int k) const override { return w * h * k; } Square &grow(int k) override { Shape::grow(k); h -= k; return *this; } };
struct Both : Square, Named { N n; Both(int id, int a, int c) : Square(id, a, c), Named(c), n(id, a) {} int name() const override { return tag + area(1) + n.v; } int area(int k) const override { return Square::area(k) + h; } };
enum Color { Red, Green = 5, Blue, Last = -3 };
enum class Level : unsigned char { Low = 3, High = 250 };
struct Agg { int a; N n; long b = 7; Two t; };
struct Many { N a; N arr[3]; Lit l; N c; Many(int id, int k) : a(id, k), arr{N(id + 1, k), N(id + 2, 3), N(id + 3, 4)}, l(k), c(id + 4, 5) { boom(id); } };
struct Mem {
  int x, y; Mem(int x) : x(x), y(1) {} virtual ~Mem() {}
  int get(int k) const { return x * k + y; }
  int set(int k) { show(9040, k); y += k; return x = k; }
  virtual int virt(int k) { show(9041, k); return y - k; }
};
struct Mem2 : Mem { Mem2(int x) : Mem(x + 1) {} int virt(int k) override { show(9042, k); return y + k; } };
struct Rule { bool less(int a, int b) const { return a < b; } };
struct Back { Back() = default; Back(const Back &) = default; bool less(int a, int b) const { return b < a; } };
struct Noisy { Noisy(int id) { show(9060, id); } bool less(int a, int b) const { return (a ^ b) & 1; } };
inline Rule rule(int id) { boom(id); show(9061, id); return Rule(); }
inline const Back &backwards(int id, int &x) { static Back b; boom(id); x++; return b; }
template <class R> struct Sorted : private R { int a, b; Sorted(const R &r, int a, int b) : R(r), a(a), b(b) {} int best() const { return R::less(a, b) ? a : b; } };
struct Ruled : private Rule, private Back { int k; Ruled(int id, int &x) : Rule(rule(id)), Back(backwards(id, x)), k(x) {} int get(int y) const { return Rule::less(k, y) * 2 + Back::less(k, y); } };
struct Loudly : private Noisy { int k; Loudly(int id, int k) : Noisy(id), k(k) {} int get(int y) const { return less(k, y) ? k : y; } };
struct Deft { int a = 3; int b = a * 2; N n{b}; long c = n.v + a; Deft(int id, int a) : a(a) { boom(id); } Deft(int id) : b(id & 7) {} };
struct Num { long v; Num(long v) : v(v) { show(9048, v); } operator long() const { show(9049, v); return v; } Num operator-() const { return Num(-v); } bool operator!() const { return v == 0; } bool operator==(const Num &o) const = default; };
// Places that move: a call on the right side of an assignment changes the pointer or the index on its left.
struct Flat { int a, b; }; struct Tail { int a; signed char c; Tail(int a = 0, int c = 0) : a(a), c((signed char)c) {} }; struct Wide { int v[6]; }; struct Nest { int k; Flat in; long z; }; struct Solo { int v; };
struct Walk {
  Flat f[4] = {}, *pf = f; Tail t[4], *pt = t; Wide w[4] = {}, *pw = w; Nest n[4] = {}, *pn = n; Solo s[4] = {}, *ps = s; std::pair<int, int> p[4], *pp = p; int i[4] = {}, *pi = i, at = 0;
  Walk() = default;
  Walk(const Walk &) = delete;
  int go(int id, int v) { boom(id); show(id, v); if (at < 2) { pf++; pt++; pw++; pn++; ps++; pp++; pi++; at++; } return v; }
  template <class T> T make(int id, int v) { v = go(id, v); T r = T(); int m[2] = {v, v ^ 5}; __builtin_memcpy(static_cast<void *>(&r), m, sizeof(T) < 8 ? sizeof(T) : 8); return r; }
  void all(int id) {
    show(id, at);
    for (int k = 0; k < 4; k++) { show(id, f[k].a * 7l + f[k].b); show(id, t[k].a * 7l + t[k].c); show(id, w[k].v[0] * 7l + w[k].v[1] + w[k].v[5]); show(id, n[k].k * 49l + n[k].in.a * 7l + n[k].in.b + n[k].z); show(id, s[k].v); show(id, p[k].first * 7l + p[k].second); show(id, i[k]); }
  }
};
template <class... A> long sum(int id, A... a) { boom(id); (show(9054, (long long)a), ...); return (0l + ... + (long)a); }
template <int K, class T> T times(T v) { if constexpr (K > 2) return T(v * K + 1); else return T(v + K); }
inline int list(int id, std::initializer_list<int> l) { int r = 0; boom(id); for (int x : l) r = r * 3 + x; return r; }
inline int back(int (*f)(void *, int), void *p, int k) { return f(p, k) + f(p, k + 1); }
inline int grid(int id, int (*m)[3], int k) { boom(id); return m[k & 1][k % 3 < 0 ? 0 : k % 3]++; }
inline int fact(int id, int k) { if (k <= 0) { boom(id); return 1; } N n(k); return n.v * fact(id, k - 1) + 1; }
inline int byval(N n, Two t, Lit l, const Lit &m) { show(9044, n.v); n.v += t.a; t.add(3); l.flip(); return n.v + t.sum() + l.x * 3 + m.x; }
inline N pass(N n) { boom(n.v & 1023); n.v++; return n; }
inline N made(int id, int k) { N n(id, k); if (k & 1) return n; N other(id, k + 2); boom(id); n = other; return n; }
inline Two two(int id, Two &t) { boom(id); t.a += 2; return t; }
inline Two &same(int id, Two &t) { boom(id); t.c ^= 5; return t; }
inline Lit &same(int id, Lit &l) { boom(id); l.x += 4; return l; }
struct Pack { char tag; Two t; short s[3]; Lit l; double d; Pack(int k) : tag(char(k)), t(k, 1), s{1, short(k), 3}, l(k), d(k / 4.0) {} int sum() const { return tag + t.sum() + s[1] + l.x + whole(d); } };
struct Cell { Two t; Lit l; int n = 3; };
inline Cell cell(int id, const Two &t) { boom(id); Cell c; c.t = t; c.l.set(id); return c; }
template <class T, class U> auto plus2(const T &a, U b) -> decltype(a + b) { return a + b; }
// An exception out of a destructor, unless there is one on its way already.
struct Loud { int id; ~Loud() noexcept(false) { show(9045, id); if (std::uncaught_exceptions() == 0) boom(id); } int get() const { return id; } };
struct Quiet { int id; ~Quiet() { try { boom(id); show(9046, std::uncaught_exceptions()); } catch (...) { show(9047, id); } } };
struct Counter { static int alive; int k; Counter(int id, int k) : k(k) { alive++; boom(id); } Counter(const Counter &o) : k(o.k) { alive++; } ~Counter() { alive--; } static int now() { return alive; } Counter &up() { ++k; return *this; } };
struct Mixed : Rule, Counter { Mixed(int id, int k) : Rule((show(9062, k), rule(id))), Counter(id, k) {} };
inline int Counter::alive = 0;
inline Counter count_(int id, int k) { Counter c(id, k); return c; }
inline int alias(int id, int &x, const int &y) { boom(id); x += y; x = x * 2 + y; return x; }
inline int free1(int k) { show(9043, k); return k + 1; }
inline int free2(int k) { boom(k & 1023); return k ^ 77; }
template <class F> int apply(int id, F f) { boom(id); return f(id & 3) + f(2); }
inline int hold(int id, const std::function<int(int)> &f) { boom(id); return f ? f(id & 7) * 3 + f(1) : -1; }
// Numbers that do not fit: not in C++ either, but the processor does something.
template <class T> ALONE T cut(double d) { return T(d); }
template <class T> ALONE T cut(float d) { return T(d); }
)";

/// The file zoo.h: classes that all files use. main.cpp instantiates some of them by hand, by the short names that hold there, makes
/// objects of them and throws them. Other names stand for something else in another namespace, function or file.
static const char *const zoo = R"(// Written by random.cpp.
#pragma once
#include <typeinfo>
void show(int id, long long v);
namespace farm { struct cat { int a, b, c; static int n(int k) { return k + 11; } }; }
namespace zoo {
struct cat { short a; static int n(int k) { return k * 3; } };
class dog { public: char a; static int n(int k) { return k ^ 9; } };
template <class T> constexpr bool small_v = sizeof(T) < 4;
template <class T> inline constexpr int size_v = int(sizeof(T)) * 7;
struct animal { int k; animal(int k) : k(k) {} virtual ~animal() { show(9070, k); } virtual int sound(int z) const { return z - k; } int plain(int z) const { return z ^ k; } };
struct tail { long len = 4; virtual ~tail() { show(9071, len); } virtual int wag(int z) { return int(len += z); } };
template <class K> struct pet : animal {
  static int made; static constexpr int tag = int(sizeof(K)); enum { twice = tag * 2 };
  pet(int k) : animal(k) { made++; }
  int sound(int z) const override { return K::n(z) + k; }
  virtual int extra(int z) const { return tag * z + twice; }
};
template <class K> int pet<K>::made = 0;
template <class K, int S> struct owned : tail, pet<K> {
  int s = S; owned(int k) : pet<K>(k) {}
  int sound(int z) const override { return pet<K>::sound(z) * S; }
  int wag(int z) override { return s += z; }
};
using first = pet<cat>;
typedef int (*keeper)(first &, int);
typedef int (animal::*voice)(int) const;
// All of this is in main.cpp.
animal *make(int kind, int k);
void lose(int kind, int k);
int which(const animal *a);
keeper keep(int kind);
voice speak(int kind);
int counting(int k);
// Two classes with one name.
inline int twin1(int k, int (*g)(int)) { struct twin { long a; int b; int get() const { return int(a) * 2 + b; } }; try { if (k & 1) throw twin{k, 5}; return g(k); } catch (twin &t) { return t.get(); } }
inline int twin2(int k) { struct twin { char c; int a, b; int get() const { return c - a + b; } }; try { if (k & 2) throw twin{'x', k, 9}; } catch (const twin &t) { if (k & 4) throw; return t.get(); } return k + 1; }
template <class T> int held(int k) { struct in { T a; int b; in(int k) : a(T(k)), b(k) {} virtual ~in() {} virtual int get(int z) const { return b * z + (a ? 1 : 2); } }; in x(k); const in *p = &x; return p->get(k) + int(sizeof(in)); }
template <class F> int twice(F f, int k) { int r = f(k); return r * 5 + f(k + 1); }
inline int lambdas(int k) { auto f = [&](int z) { return z * 2 + k; }; auto g = [=](int z) { return z - k; }; int r = twice(f, k); return r * 3 + twice(g, 2); }
// Every file has these two for itself, with a variable of its own.
static inline int counted(int k) { static int n = 0; return n += k; }
static inline int more(int k) { auto f = [&](int z) { return z ^ k; }; auto g = [=](int z) { return counted(z) + k; }; int r = twice(g, k); return r * 3 + twice(f, 2); }
}
)";
/// What main.cpp has of it.
static const char *const keepers = R"(#include "zoo.h"
namespace { struct hidden { long x[3]; hidden(int k) : x{k, 1, k * 3l} {} static int n(int k) { return k - 40; } int get() const { return int(x[2]); } }; }
namespace zoo {
template struct pet<dog>;
template struct pet<cat>;
template struct owned<cat, 2>;
template struct pet<farm::cat>;
animal *make(int kind, int k) {
  switch (kind) {
    case 0: return new pet<cat>(k); case 1: return new pet<dog>(k); case 2: return new owned<cat, 2>(k); case 3: return new owned<dog, 3>(k);
    case 4: return new pet<farm::cat>(k); case 5: return new pet<hidden>(k); case 6: return new owned<farm::cat, 2>(k); default: return new animal(k);
  }
}
void lose(int kind, int k) {
  switch (kind) {
    case 0: throw pet<cat>(k); case 1: throw pet<dog>(k); case 2: throw owned<cat, 2>(k); case 3: throw owned<dog, 3>(k);
    case 4: throw pet<farm::cat>(k); case 5: throw hidden(k); case 6: throw owned<farm::cat, 2>(k); default: throw pet<hidden>(k);
  }
}
int which(const animal *a) {
  int r = 0;
  if (dynamic_cast<const pet<cat> *>(a)) r += 1;
  if (dynamic_cast<const pet<dog> *>(a)) r += 2;
  if (dynamic_cast<const owned<cat, 2> *>(a)) r += 4;
  if (dynamic_cast<const owned<dog, 3> *>(a)) r += 8;
  if (dynamic_cast<const pet<farm::cat> *>(a)) r += 16;
  if (dynamic_cast<const pet<hidden> *>(a)) r += 32;
  if (dynamic_cast<const tail *>(a)) r += 64;
  if (typeid(*a) == typeid(pet<cat>)) r += 128;
  return r;
}
static int feed(pet<cat> &p, int z) { return p.sound(z) + p.extra(1); }
template <class K> int groom(pet<K> &p, int z) { return p.k * z - pet<K>::tag; }
keeper keep(int kind) { return kind & 1 ? &feed : &groom<cat>; }
voice speak(int kind) { return kind & 1 ? &animal::sound : &animal::plain; }
int counting(int k) { int r = lambdas(k); return more(k) + r + counted(1); }
}
)";

/// Everything about one program.
struct Gen {
  std::ostream &o;
  int ids = 0;
  struct V { string s; char k; };     // k: i int, u unsigned, l long, m unsigned long, c signed char, y unsigned char, h short, w unsigned short, B bool
  std::vector<V> vars;                // numbers that can be changed
  std::vector<string> doubles, floats, objects, lits, twos, shapes, arrays;
  std::vector<string> functions;      // of (int, unsigned, long &) -> int
  std::vector<string> methods;        // of the class that is being written
  int loops = 0, ind = 1, fn = 0, nest = 0;
  bool inSwitch = false, inTry = false, result = true;
  // No temporary object may throw in its destructor while a variable, a member or a thrown object gets its value: GCC destroys
  // what has just been built then, or ends the program, and Clang and the port do not.
  bool still = false;
  explicit Gen(std::ostream &o) : o(o) {}

  string id() { return S(++ids % 8999 + 1); }
  void line(const string &s) { o << string(2 * ind, ' ') << s << "\n"; }
  static string type(char k) { switch (k) { case 'i': return "int"; case 'u': return "unsigned"; case 'l': return "long"; case 'm': return "unsigned long"; case 'c': return "signed char"; case 'y': return "unsigned char"; case 'h': return "short"; case 'w': return "unsigned short"; default: return "bool"; } }
  static char kind() { return "iiiiuullmmcyhwB"[R(15)]; }

  string literal() {
    static const std::vector<string> v = {"0", "1", "2", "3", "7", "-1", "-5", "100", "255", "256", "65535", "2147483647", "(-2147483647 - 1)", "4294967295u", "4000000000u", "9223372036854775807l", "(-9223372036854775807l - 1)", "18446744073709551615ul", "'a'", "'\\xff'", "true", "false", "0x80u", "(1ul << 40)"};
    return one(3) ? pick(v) : S(R(40) - 10);
  }
  /// A sum of variables and numbers, which does nothing else.
  string pure(int d) {
    if (d <= 0) return one(3) ? literal() : place(0);
    switch (R(6)) {
      case 0: return "-(" + pure(d - 1) + ")";
      case 1: return "~(" + pure(d - 1) + ")";
      case 2: return "(" + type(kind()) + ")(" + pure(d - 1) + ")";
      default: return "(" + pure(d - 1) + pick<string>({" + ", " - ", " * ", " & ", " | ", " ^ ", " < ", " == "}) + pure(d - 1) + ")";
    }
  }
  /// An operand of a sum. GCC rearranges sums with a comma, a minus sign or another sum in them, and calculates a sum in the
  /// type in which it is stored; then its order depends on more than the C++ code shows. `own` keeps it from that. An object in
  /// front of a static member counts as a comma, and so does `c ? x : x`, also inside of `fabs`.
  static string own(const string &s) {
    auto ends = [&](const string &e) { return s.size() > e.size() && s.compare(s.size() - e.size(), e.size(), e) == 0; };
    return s[0] == '(' || s.rfind("fabs(", 0) == 0 || s[0] == '-' || s[0] == '~' || s[0] == '!' || s[0] == '+' || ends(".now()") || ends(".alive") ? "own(" + s + ")" : s;
  }
  string A(int d) { return own(one(6) ? pure(d) : I(d)); }
  string DA(int d) { return own(D(d)); }
  /// A number that is an integer, of any type.
  string I(int d) {
    if (d <= 0) {
      switch (R(5)) {
        case 0: return literal();
        case 1: return "t(" + id() + ", " + literal() + ")";
        case 2: return "b(" + id() + ", " + place(0) + ")";
        case 3: return "bump(" + id() + ", " + place(0) + ")";
        default: return place(0);
      }
    }
    switch (R(66)) {
      case 62: return "zoo::" + pick<string>({"size_v<", "small_v<"}) + kinds() + ">";
      case 63: return "zoo::pet<" + pick<string>({"zoo::cat", "farm::cat", "zoo::dog", "hidden"}) + ">::" + pick<string>({"tag", "twice", "made"});
      case 64: return "zoo::held<" + kinds(true) + ">((int)" + I(d - 1) + ")";
      case 65: return "zoo::" + pick<string>({"counted", "counting", "more", "lambdas"}) + "((int)" + I(d - 1) + ")";
      case 50: return "sum(" + id() + ", " + I(d - 1) + ", " + I(d - 1) + ", " + I(d - 1) + ")";
      case 51: return "times<" + S(1 + R(5)) + ">(" + I(d - 1) + ")";
      case 52: return "list(" + id() + ", {(int)" + I(d - 1) + ", (int)" + I(d - 1) + ", (int)" + I(d - 1) + "})";
      case 53: return "back([](void *p, int k) { return ++*(int *)p * k; }, &" + ints(0) + ", (int)" + I(d - 1) + ")";
      case 54: return "own(Num((long)" + I(d - 1) + ") + " + A(d - 1) + ")";
      case 55: return "(long)-Num((long)" + I(d - 1) + ")";
      case 56: return "fact(" + id() + ", (int)" + I(d - 1) + " & 3)";
      case 58: return "Sorted<Rule>(rule(" + id() + "), (int)" + I(d - 1) + ", (int)" + I(d - 1) + ").best()";
      case 59: return "Ruled(" + id() + ", " + ints(0) + ").get((int)" + I(d - 1) + ")";
      case 60: return "Loudly(" + id() + ", (int)" + I(d - 1) + ").get((int)" + I(d - 1) + ")";
      case 61: return "Mixed(" + id() + ", (int)" + I(d - 1) + ").up().k";
      case 57: return "Deft(" + id() + (one(2) ? ", (int)" + I(d - 1) : "") + ")" + pick<string>({".b", ".n.v", ".c"});
      case 40: return "byval(" + O(d - 1) + ", " + T2(d - 1) + ", " + L(d - 1) + ", " + L(d - 1) + ")";
      case 41: return pick<string>({"pass(", "std::move("}) + O(d - 1) + ").v";
      case 42: return "made(" + id() + ", (int)" + I(d - 1) + ")(" + I(d - 1) + ", 2)";
      case 43: return "cell(" + id() + ", " + T2(d - 1) + ")" + pick<string>({".t.sum()", ".l.x", ".n"});
      case 44: return "plus2(" + I(d - 1) + ", " + I(d - 1) + ")";
      case 46: return still ? "free1((int)" + I(d - 1) + ")" : "Loud{(int)" + id() + "}.get()";
      case 47: return "count_(" + id() + ", (int)" + I(d - 1) + ").now()";
      case 48: return "Counter(" + id() + ", (int)" + I(d - 1) + ")" + pick<string>({".up().up().k", ".up().now()", ".alive"});
      case 49: return "(" + O(d - 1) + ", " + I(d - 1) + ")";
      case 45: return "own(sizeof(int) * " + A(d - 1) + ")";
      case 34: return "alias(" + id() + ", " + ints(d - 1) + ", " + ints(d - 1) + ")";
      case 35: return "cut<" + type("iulmchyw"[R(8)]) + ">((" + pick<string>({"double", "float"}) + ")" + D(d - 1) + ")";
      case 36: return "apply(" + id() + ", " + grab + "(int z) { show(" + id() + ", z); return z + (int)" + I(d - 1) + "; })";
      case 37: return "hold(" + id() + ", " + grab + "(int z) { return z * 2 + (int)" + I(d - 1) + "; })";
      case 38: return "dflt" + tag + "((int)" + I(d - 1) + (one(2) ? ", (int)" + I(d - 1) : "") + ")";
      case 39: return pick<string>({"free1", "free2"}) + "((int)" + I(d - 1) + ")";
      case 0: case 1: return "own(" + A(d - 1) + " + " + A(d - 1) + ")";
      case 2: return "own(" + A(d - 1) + " - " + A(d - 1) + ")";
      case 3: return "own(" + A(d - 1) + " * " + A(d - 1) + ")";
      case 4: return "own(" + A(d - 1) + " / ((" + A(d - 1) + " & 15) + 1))";
      case 5: return "own(" + A(d - 1) + " % ((" + A(d - 1) + " & 31) + 3))";
      case 6: return "own(" + A(d - 1) + pick<string>({" & ", " | ", " ^ "}) + A(d - 1) + ")";
      case 7: return "own(" + A(d - 1) + " << (" + A(d - 1) + " & 31))";
      case 8: return "own(" + A(d - 1) + " >> (" + A(d - 1) + " & 31))";
      case 9: return pick<string>({"-", "~", "+", "!"}) + "(" + A(d - 1) + ")";
      case 10: return "(" + C(d - 1) + " ? " + I(d - 1) + " : " + I(d - 1) + ")";
      case 11: return "(" + I(d - 1) + ", " + I(d - 1) + ")";
      case 12: case 13: return "(" + place(d - 1) + " = " + I(d - 1) + ")";
      case 14: return "(" + place(d - 1) + pick<string>({" += ", " -= ", " *= ", " ^= ", " |= ", " &= "}) + I(d - 1) + ")";
      case 15: return "(" + place(d - 1) + pick<string>({" <<= ", " >>= "}) + "(" + I(d - 1) + " & 7))";
      case 16: return "(" + place(d - 1, true) + "++)";
      case 17: return "(" + place(d - 1, true) + "--)";
      case 18: return "(++" + place(d - 1, true) + ")";
      case 19: case 20: return "b(" + id() + ", " + I(d - 1) + ")";
      case 21: return "(" + type(kind()) + ")(" + I(d - 1) + ")";
      case 22: case 23: return call(d - 1);
      case 24: return C(d - 1);
      case 25: return "over<" + type("iulm"[R(4)]) + ">(" + I(d - 1) + ", (int)(" + I(d - 1) + " & 63))";
      case 26: return "whole(" + D(d - 1) + ")";
      case 27: return one(2) ? "down((" + type("il"[R(2)]) + ")" + I(d - 1) + ", (int)" + I(d - 1) + ")" : "(int)sizeof(" + I(d - 1) + ")";
      case 28: return O(d - 1) + ".get()";
      case 29: return L(d - 1) + pick<string>({".var()", ".x", ".sign()", ".index()"});
      case 30: return T2(d - 1) + pick<string>({".sum()", ".a", ".c"});
      case 31: return O(d - 1) + "(" + I(d - 1) + ", " + I(d - 1) + ")";
      case 32: return shapes.empty() ? "bump(" + id() + ", " + place(0) + ")" : one(3) ? pick(shapes) + "->grow((int)" + I(d - 1) + ").w" : pick(shapes) + pick<string>({"->area(", "->twice("}) + "(int)" + I(d - 1) + ")";
      default: return "Box<int>((int)" + I(d - 1) + ").as<" + type(kind()) + ">(" + id() + ")";
    }
  }
  /// A type whose name is short for something else elsewhere.
  static string kinds(bool number = false) { return pick<string>(number ? std::vector<string>{"int", "long", "signed char", "short", "bool"} : std::vector<string>{"int", "long", "short", "zoo::cat", "farm::cat", "zoo::dog", "hidden", "zoo::first", "zoo::pet<hidden>"}); }
  static string animal(bool made = false) { static const std::vector<string> v = {"zoo::pet<zoo::cat>", "zoo::first", "zoo::pet<zoo::dog>", "zoo::owned<zoo::cat, 2>", "zoo::owned<zoo::dog, 3>", "zoo::pet<farm::cat>", "zoo::owned<farm::cat, 2>", "zoo::pet<hidden>", "zoo::owned<hidden, 5>", "zoo::animal", "zoo::tail"}; return v[R(v.size() - made)]; }
  /// Asks which class an object has, here and in main.cpp.
  void asks(const string &p) {
    for (int i = 1 + R(4); i > 0; i--) { string x = animal(); line("if (auto *z = dynamic_cast<" + x + " *>(" + p + ")) show(" + id() + ", " + (x == "zoo::tail" ? "z->wag(3)" : x == "zoo::animal" || one(2) ? "z->sound(7)" : "z->extra(2)") + ");"); }
    line("show(" + id() + ", zoo::which(" + p + ") * 2 + (typeid(*" + p + ") == typeid(" + animal() + ")) * 1000);");
    if (one(2)) line("show(" + id() + ", (" + p + "->*zoo::speak((int)" + I(1) + "))(5));");
    if (one(2)) line("if (auto *z = dynamic_cast<zoo::first *>(" + p + ")) { zoo::keeper f = zoo::keep((int)" + I(1) + "); show(" + id() + ", f(*z, 3) + dynamic_cast<zoo::pet<zoo::cat> &>(*" + p + ").k); }");
  }
  /// A place that holds an `int`.
  string ints(int d) {
    std::vector<string> v;
    for (auto &x : vars) if (x.k == 'i') v.push_back(x.s);
    string s = v.empty() ? "gi" : pick(v);
    return d > 0 && one(3) ? "r(" + id() + ", " + s + ")" : s;
  }
  string tag, grab = "[]";            // what a lambda outside of a function can use
  std::vector<string> outs;           // labels behind enclosing blocks
  int real = 0;                       // loops around, without `switch`
  /// A place that holds a number.
  string place(int d, bool number = false) {
    if (d > 0) switch (R(9)) {
      case 0: return "r(" + id() + ", " + place(d - 1, number) + ")";
      case 1: { char k = vars[R(vars.size())].k; std::vector<string> v; for (auto &x : vars) if (x.k == k) v.push_back(x.s); return k == 'B' && number ? place(0, true) : "(" + C(d - 1) + " ? " + pick(v) + " : " + pick(v) + ")"; }
      case 2: return "(" + I(d - 1) + ", " + place(d - 1, number) + ")";
      case 3: return "(*adr(" + id() + ", " + place(d - 1, number) + "))";
      case 4: return arrays.empty() ? place(0, number) : pick(arrays) + "[" + I(d - 1) + " & 3]";
      case 5: return O(d - 1) + ".self()[" + "(int)" + I(d - 1) + "]";
      default: break;
    }
    while (true) { auto &v = pick(vars); if (!number || v.k != 'B') return v.s; }
  }
  /// Two different variables: GCC knows that `x < x` is false.
  string two(const string &op) { string a = place(0), b = place(0); while (a == b) b = place(0); return "(" + a + op + b + ")"; }
  string C(int d) {
    if (d <= 0) return one(3) ? "(" + place(0) + " != 0)" : one(2) ? "b(" + id() + ", " + pick<string>({"true", "false"}) + ")" : two(pick<string>({" < ", " > ", " == "}));
    switch (R(14)) {
      case 11: return "(" + T2(d - 1) + " != " + T2(d - 1) + ")";
      case 12: return "(" + O(d - 1) + " != " + O(d - 1) + ")";
      case 13: return "(Num((long)" + I(d - 1) + ") != Num((long)" + I(d - 1) + "))";
      case 0: case 1: return "(" + C(d - 1) + " && " + C(d - 1) + ")";
      case 2: return "(" + C(d - 1) + " || " + C(d - 1) + ")";
      case 3: return "!(" + C(d - 1) + ")";
      case 4: case 5: return "(" + A(d - 1) + pick<string>({" < ", " <= ", " > ", " >= ", " == ", " != "}) + A(d - 1) + ")";
      case 6: return "(" + DA(d - 1) + pick<string>({" < ", " <= ", " > ", " >= ", " == ", " != "}) + DA(d - 1) + ")";
      case 7: return "(" + O(d - 1) + pick<string>({" < ", " == "}) + O(d - 1) + ")";
      case 8: return "(" + L(d - 1) + " == " + L(d - 1) + ")";
      case 9: return "(bool(" + O(d - 1) + "))";
      default: return "(" + T2(d - 1) + " == " + T2(d - 1) + ")";
    }
  }
  string D(int d) {
    static const std::vector<string> v = {"0.0", "-0.0", "1.5", "-2.25", "1e300", "1e-310", "0.1", "INFINITY", "(double)NAN", "3.0", "0.5f", "1e10f"};
    if (d <= 0) return one(3) ? pick(v) : one(2) && !doubles.empty() ? pick(doubles) : "t(" + id() + ", " + pick(v) + ")";
    switch (R(10)) {
      case 0: return "own(" + DA(d - 1) + " + " + DA(d - 1) + ")";
      case 1: return "own(" + DA(d - 1) + " - " + DA(d - 1) + ")";
      case 2: return "own(" + DA(d - 1) + " * " + DA(d - 1) + ")";
      case 3: return "own(" + DA(d - 1) + " / " + DA(d - 1) + ")";
      case 4: return "-(" + DA(d - 1) + ")";
      case 5: return "(" + pick<string>({"double", "float"}) + ")(" + I(d - 1) + ")";
      case 6: return "b(" + id() + ", " + "(double)" + D(d - 1) + ")";
      case 7: return doubles.empty() ? D(0) : "(" + pick(doubles) + pick<string>({" = ", " += ", " *= ", " -= "}) + D(d - 1) + ")";
      case 8: return pick<string>({"fabs", "floor", "sqrt", "trunc"}) + "((double)" + D(d - 1) + ")";
      default: return "(" + C(d - 1) + " ? " + D(d - 1) + " : " + D(d - 1) + ")";
    }
  }
  /// An object with a history.
  string O(int d) {
    if (d <= 0 || objects.empty()) return !objects.empty() && one(2) ? pick(objects) : "N(" + id() + ", (int)" + I(0) + ")";
    switch (R(9)) {
      case 0: return "(" + O(d - 1) + " + " + O(d - 1) + ")";
      case 1: return "(" + pick(objects) + " = " + O(d - 1) + ")";
      case 2: return "(" + pick(objects) + " += " + O(d - 1) + ")";
      case 3: return "(++" + pick(objects) + ")";
      case 4: return "(" + pick(objects) + "++)";
      case 5: return O(d - 1) + ".twice()";
      case 6: return "(" + C(d - 1) + " ? " + pick(objects) + " : " + pick(objects) + ")";
      case 7: return "(" + C(d - 1) + " ? N(" + id() + ", (int)" + I(d - 1) + ") : " + pick(objects) + ")";
      default: return "N(" + id() + ", (int)" + I(d - 1) + ")";
    }
  }
  string L(int d) {
    if (d <= 0) return !lits.empty() && one(2) ? pick(lits) : "Lit((int)" + I(0) + ")";
    switch (R(10)) {
      case 8: return lits.empty() ? L(0) : "same(" + id() + ", " + pick(lits) + ")" + pick<string>({"", ".flip()"});
      case 9: return lits.empty() ? L(0) : pick(lits) + ".flip().flip()";
      case 7: return lits.empty() ? L(0) : pick(lits) + ".join(" + (one(2) ? pick(lits) : L(d - 1)) + ")";
      case 0: return "(~" + L(d - 1) + ")";
      case 1: return "(" + L(d - 1) + " ^ " + C(d - 1) + ")";
      case 2: return "Lit((int)" + I(d - 1) + ", " + C(d - 1) + ")";
      case 3: return lits.empty() ? L(0) : pick(lits) + ".flip()";
      case 4: return lits.empty() ? L(0) : "(" + pick(lits) + " = " + L(d - 1) + ")";
      case 5: return "(" + C(d - 1) + " ? " + L(d - 1) + " : " + L(d - 1) + ")";
      default: return "Lit((int)" + I(d - 1) + ")";
    }
  }
  string T2(int d) {
    if (d <= 0) return !twos.empty() && one(2) ? pick(twos) : "Two((int)" + I(0) + ", " + I(0) + ")";
    switch (R(12)) {
      case 9: return twos.empty() ? T2(0) : pick(twos) + ".add((int)" + I(d - 1) + ").add((int)" + I(d - 1) + ")";
      case 10: return twos.empty() ? T2(0) : "two(" + id() + ", " + pick(twos) + ")";
      case 11: return twos.empty() ? T2(0) : "same(" + id() + ", " + pick(twos) + ")" + pick<string>({"", ".add(2)", ".swap()"});
      case 6: case 7: return twos.empty() ? T2(0) : pick(twos) + (one(2) ? ".mix(" : ".operator+=(") + T2(d - 1) + ")";
      case 8: return twos.empty() ? T2(0) : "(" + pick(twos) + " += " + (one(2) ? pick(twos) : T2(d - 1)) + ")";
      case 0: return T2(d - 1) + ".swap()";
      case 1: return twos.empty() ? T2(0) : pick(twos) + ".add((int)" + I(d - 1) + ")";
      case 2: return twos.empty() ? T2(0) : "(" + pick(twos) + " = " + T2(d - 1) + ")";
      case 3: return "(" + C(d - 1) + " ? " + T2(d - 1) + " : " + T2(d - 1) + ")";
      default: return "Two((int)" + I(d - 1) + ", " + I(d - 1) + ")";
    }
  }
  string longs() { std::vector<string> v; for (auto &x : vars) if (x.k == 'l') v.push_back(x.s); return v.empty() ? "gl" : pick(v); }
  string call(int d) {
    std::vector<string> f = functions;
    f.insert(f.end(), methods.begin(), methods.end());
    if (f.empty()) return "b(" + id() + ", " + I(d) + ")";
    return pick(f) + "((int)" + I(d) + ", " + I(d) + ", " + longs() + ")";
  }

  struct Scope { Gen &g; size_t v, d, o, l, t, s, a; Scope(Gen &g) : g(g), v(g.vars.size()), d(g.doubles.size()), o(g.objects.size()), l(g.lits.size()), t(g.twos.size()), s(g.shapes.size()), a(g.arrays.size()) {} ~Scope() { g.vars.resize(v); g.doubles.resize(d); g.objects.resize(o); g.lits.resize(l); g.twos.resize(t); g.shapes.resize(s); g.arrays.resize(a); } };
  int names = 0;
  string name(const char *p) { return p + S(++names); }
  int E() { return one(3) ? 2 + R(2) : 1; }

  void declare() { still = true; variable(); still = false; }
  void variable() {
    switch (R(48)) {
      case 45: { string n = name("an"); line("zoo::animal *" + n + " = zoo::make((int)" + I(1) + " & 7, (int)" + I(1) + ");"); asks(n); line("delete " + n + ";"); break; }
      case 46: { string n = name("ow"), c = animal(true); line(c + " " + n + "((int)" + I(1) + "); zoo::animal *" + n + "p = &" + n + ";"); asks(n + "p"); break; }
      case 47: { string n = name("hi"); line("hidden " + n + "((int)" + I(1) + "); show(" + id() + ", " + n + ".get() + hidden::n(2) + (int)sizeof(hidden));"); break; }
      case 39: { string n = name("sl"); line("Square " + n + "(" + id() + ", (int)" + I(1) + ", 3); Shape " + n + "b = " + n + "; " + n + "b = " + n + ".grow((int)" + I(1) + "); show(" + id() + ", " + n + "b.area(2) + " + n + "b.twice(1));"); break; }
      case 40: { string n = name("gr"); line("int " + n + "[2][3] = {{1, (int)" + I(1) + "}, {(int)" + I(1) + ", 5, 6}}; " + n + "[(" + I(1) + ") & 1][1] += " + n + "[1][(" + I(1) + ") & 1]--; show(" + id() + ", grid(" + id() + ", " + n + ", (int)" + I(1) + ") + " + n + "[0][1] * 7 + " + n + "[1][2]);"); break; }
      case 41: { string n = name("df"); line("Deft " + n + "[2] = {{" + id() + ", (int)" + I(1) + "}, {" + id() + "}}; Deft " + n + "c = " + n + "[" + S(R(2)) + "]; " + n + "[1] = " + n + "c; show(" + id() + ", " + n + "[0].b + " + n + "[1].c + " + n + "c.n.v);"); vars.push_back({n + "c.b", 'i'}); objects.push_back(n + "[1].n"); break; }
      case 42: { string n = name("lc"); line("struct " + n + "t { int a; N n; int get() const { return a + n.v; } }; " + n + "t " + n + "{(int)" + I(1) + ", " + O(1) + "}; auto " + n + "f = [" + n + "](int z) { return " + n + ".get() + z; }; show(" + id() + ", " + n + "f((int)" + I(1) + "));"); break; }
      case 35: { string n = name("lo"); line("Loud " + n + "{(int)" + id() + "}; Quiet " + n + "q{(int)" + id() + "}; " + n + ".id += (int)" + I(1) + " & 1;"); break; }
      case 36: { string n = name("ca"); line("Counter " + n + "[2] = {count_(" + id() + ", (int)" + I(1) + "), {" + id() + ", (int)" + I(1) + "}}; show(" + id() + ", " + n + "[0].k + " + n + "[1].up().k + " + n + "->now());"); break; }
      case 37: { string n = name("sn"); line("static Counter " + n + "(" + id() + ", (int)" + I(1) + "); show(" + id() + ", " + n + ".k++);"); vars.push_back({n + ".k", 'i'}); break; }
      case 38: { string n = name("ex"); line("int " + n + " = [&]() -> int { try { Loud z{(int)" + id() + "}; return (int)" + I(1) + "; } catch (int e) { return e; } catch (const Broken &e) { return e.kind(); } catch (...) { if (" + C(1) + ") throw; return -5; } }();"); vars.push_back({n, 'i'}); break; }
      case 29: { string n = name("pk"); line("Pack " + n + "((int)" + I(1) + "), " + n + "b = " + n + "; " + n + ".t.add((int)" + I(1) + "); " + n + ".s[(" + I(1) + ") & 1] = (short)" + I(1) + "; show(" + id() + ", " + n + ".sum() + " + n + "b.sum() + (" + n + "b = " + n + ").s[1]);"); twos.push_back(n + ".t"); lits.push_back(n + ".l"); vars.push_back({n + ".s[2]", 'h'}); break; }
      case 30: { string n = name("ce"); line("Cell " + n + " = cell(" + id() + ", " + T2(1) + "); " + n + ".t = " + T2(1) + "; show(" + id() + ", " + n + ".t.sum() + " + n + ".l.x);"); twos.push_back(n + ".t"); lits.push_back(n + ".l"); break; }
      case 31: { string n = name("tp"); line(string("Two *") + n + " = &" + (twos.empty() ? "gq0" : pick(twos)) + "; " + n + "->add((int)" + I(1) + "); show(" + id() + ", " + n + "->sum()); *" + n + " = " + T2(1) + ";"); twos.push_back("(*" + n + ")"); break; }
      case 32: { string n = name("ta"); line("Two " + n + "[3] = {" + T2(1) + ", " + T2(1) + "}; " + n + "[(int)" + I(1) + " & 1] = " + n + "[2]; show(" + id() + ", " + n + "[0].sum() + " + n + "[1].sum());"); twos.push_back(n + "[1]"); break; }
      case 33: { string n = name("no"); line("N " + n + "[3] = {N(" + id() + ", (int)" + I(1) + "), " + O(1) + "}; " + n + "[2] = " + O(1) + "; show(" + id() + ", " + n + "[1].v);"); objects.push_back(n + "[2]"); break; }
      case 34: { string n = name("mv"); line("N " + n + "(std::move(" + (objects.empty() ? string("go0") : pick(objects)) + ")); N " + n + "b = pass(" + O(1) + "); std::swap(" + n + ", " + n + "b);"); objects.push_back(n); break; }
      case 17: { string n = name("ag"); line("Agg " + n + "{(int)" + I(1) + ", " + O(1) + (one(2) ? ", " + string("(long)") + I(1) + ", " + T2(1) : "") + "}; Agg " + n + "c = " + n + "; " + n + "c.a++; show(" + id() + ", " + n + "c.a + " + n + ".n.v + " + n + ".b + " + n + "c.t.a);"); vars.push_back({n + ".b", 'l'}); vars.push_back({n + ".a", 'i'}); twos.push_back(n + ".t"); objects.push_back(n + ".n"); break; }
      case 18: { string n = name("many"); ids += 5; line("Many " + n + "(" + id() + ", (int)" + I(1) + "); " + n + ".arr[(int)" + I(1) + " & 1] = " + O(1) + ";"); lits.push_back(n + ".l"); objects.push_back(n + ".arr[2]"); break; }
      case 19: { string n = name("pt"); line("int " + n + "a[5] = {1, (int)" + I(1) + ", 3}; int *" + n + " = " + n + "a; *" + n + "++ = (int)" + I(1) + "; *++" + n + " ^= (int)" + I(1) + "; show(" + id() + ", *" + n + "-- + (" + n + " - " + n + "a)); " + n + " += (int)" + I(1) + " & 1; *--" + n + " += " + n + "[1]++; show(" + id() + ", " + n + "a[0] + " + n + "a[1] * 3 + " + n + "a[2] * 5 + (" + n + " < " + n + "a + 2));"); arrays.push_back(n + "a"); break; }
      case 20: { string n = name("co"); line("Color " + n + " = (Color)((int)" + I(1) + " & 7); Level " + n + "l = (Level)((int)" + I(1) + " & 255); switch (" + n + ") { case Red: show(" + id() + ", 1); break; case Green: show(" + id() + ", 2); default: " + n + " = Blue; } show(" + id() + ", " + n + " + (" + n + "l > Level::Low ? (int)" + n + "l : -(int)" + n + "l));"); break; }
      case 21: { string n = name("fp"); line("int (*" + n + ")(int) = " + C(1) + " ? free1 : &free2; show(" + id() + ", " + n + "((int)" + I(1) + ") + (*" + n + ")(3)); Mem2 " + n + "m((int)" + I(1) + "); int (Mem::*" + n + "v)(int) = " + C(1) + " ? &Mem::virt : &Mem::set; int Mem::*" + n + "f = " + C(1) + " ? &Mem::x : &Mem::y; Mem *" + n + "q = &" + n + "m; show(" + id() + ", (" + n + "m.*" + n + "v)((int)" + I(1) + ") + (" + n + "q->*" + n + "v)(2) + " + n + "m.*" + n + "f + " + n + "q->*" + n + "f);"); vars.push_back({n + "m.x", 'i'}); break; }
      case 22: { string n = name("sb"); line("auto [" + n + "a, " + n + "c] = " + T2(1) + "; show(" + id() + ", " + n + "a + (int)" + n + "c);"); if (!twos.empty()) { line("auto &[" + n + "x, " + n + "y] = " + pick(twos) + "; " + n + "x += 3;"); vars.push_back({n + "x", 'i'}); } break; }
      case 43: {      // of a pair the names are references, of an array they are variables
        string n = name("sp");
        if (one(3)) { line("int " + n + "[2] = {(int)" + I(1) + ", (int)" + I(1) + "}; auto &[" + n + "x, " + n + "y] = " + n + ";"); vars.push_back({n + "y", 'i'}); }
        else { line("std::pair<int, unsigned> " + n + "((int)" + I(1) + ", (unsigned)" + I(1) + "); auto " + pick<string>({"&", "", "&&"}) + "[" + n + "x, " + n + "y] = " + n + ";"); vars.push_back({n + "y", 'u'}); }
        vars.push_back({n + "x", 'i'}); break;
      }
      case 23: { string n = name("h"); line("N *" + n + " = new N(" + id() + ", (int)" + I(1) + "); " + n + "->v ^= (int)" + I(1) + "; show(" + id() + ", " + n + "->twice().v); delete " + n + "; N *" + n + "a = new N[(" + I(1) + " & 1) + 1]; " + n + "a[0] = " + O(1) + "; show(" + id() + ", " + n + "a[0].v); delete[] " + n + "a;"); break; }
      case 24: { string n = name("dy"), x = "(" + id() + ", (int)" + I(1) + ", (int)" + I(1) + ")"; line("Shape *" + n + " = " + C(1) + " ? new Square" + x + " : " + C(1) + " ? (Shape *)new Both" + x + " : new Shape(" + id() + ", 2); if (auto *z = dynamic_cast<Square *>(" + n + ")) show(" + id() + ", z->h); if (auto *z = dynamic_cast<Named *>(" + n + ")) show(" + id() + ", z->name()); show(" + id() + ", " + n + "->twice((int)" + I(1) + ")); delete " + n + ";"); break; }
      case 25: { string n = name("sf"); auto v = vars[R(vars.size())]; line("std::function<int(int)> " + n + " = [&](int z) { show(" + id() + ", z); return z + (int)bump(" + id() + ", " + v.s + "); }; if (" + C(1) + ") " + n + " = free2; show(" + id() + ", " + n + "((int)" + I(1) + ") + hold(" + id() + ", " + n + "));"); break; }
      case 26: { string n = name("st"); line("std::string " + n + " = std::to_string((int)" + I(1) + ") + \"-\" + (" + C(1) + " ? \"yes\" : \"no\"); " + n + " += (char)('a' + (" + I(1) + " & 7)); show(" + id() + ", (long)" + n + ".size() * 1000 + " + n + ".back()); for (char c : " + n + ") show(" + id() + ", c);"); break; }
      case 27: { string n = name("cr"); line("const N &" + n + " = " + O(1) + "; show(" + id() + ", " + n + ".v);"); line("const int &" + n + "i = (int)" + I(1) + "; show(" + id() + ", " + n + "i + " + ints(1) + ");"); break; }
      case 28: { string n = name("va"); line("int " + n + " = 0; { std::vector<N> " + n + "v; " + n + "v.reserve(4); " + n + "v.push_back(" + O(1) + "); " + n + "v.emplace_back(" + id() + ", (int)" + I(1) + "); for (auto &z : " + n + "v) " + n + " += z.v; " + n + "v.pop_back(); }"); vars.push_back({n, 'i'}); break; }
      case 0: case 1: case 2: { char k = kind(); string n = name("v"); line(type(k) + " " + n + " = " + I(E()) + ";"); vars.push_back({n, k}); break; }
      case 3: { string n = name("d"); line("double " + n + " = " + D(E()) + ";"); doubles.push_back(n); break; }
      case 4: case 5: { string n = name("o"); line(one(2) ? "N " + n + " = " + O(E()) + ";" : "N " + n + "(" + id() + ", (int)" + I(E()) + ");"); objects.push_back(n); break; }
      case 6: { string n = name("p"); line("Lit " + n + " = " + L(E()) + ";"); lits.push_back(n); break; }
      case 7: { string n = name("q"); line("Two " + n + " = " + T2(E()) + ";"); twos.push_back(n); break; }
      case 8: { string n = name("a"); char k = "iul"[R(3)]; line(type(k) + " " + n + "[4] = {(" + type(k) + ")" + I(2) + ", (" + type(k) + ")" + I(1) + ", (" + type(k) + ")" + I(1) + "};"); arrays.push_back(n); vars.push_back({n + "[" + S(R(4)) + "]", k}); break; }
      case 9: { auto v = vars[R(vars.size())]; string n = name("ref"); line(type(v.k) + " &" + n + " = " + (one(2) ? v.s : "r(" + id() + ", " + v.s + ")") + ";"); vars.push_back({n, v.k}); break; }
      case 44: {      // references and pointers to variables that nothing names afterwards
        string n = name("al");
        if (one(2)) { line("long " + n + "v = " + I(1) + "; long &" + n + " = " + n + "v; long *" + n + "p = &" + n + "v;"); vars.push_back({"(*" + n + "p)", 'l'}); vars.push_back({n, 'l'}); }
        else { line("Two " + n + "v = " + T2(1) + "; int &" + n + " = " + n + "v.a; const Two &" + n + "w = " + n + "v; unsigned *" + n + "p = &" + n + "v.c;"); vars.push_back({"(*" + n + "p)", 'u'}); vars.push_back({n, 'i'}); line("show(" + id() + ", " + n + "w.sum());"); }
        break;
      }
      case 10: { string n = name("s"); line("static " + type('i') + " " + n + " = " + "(int)" + I(2) + ";"); vars.push_back({n, 'i'}); break; }
      case 11: { string n = name("so"); line("static N " + n + "(" + id() + ", (int)" + I(1) + ");"); objects.push_back(n); break; }
      case 12: { string n = name("k"), c = pick<string>({"Shape", "Square", "Both"}); string x = "(" + id() + ", (int)" + I(1) + (c == "Shape" ? "" : ", (int)" + I(1)) + ")"; line(c + " " + n + x + ";"); string p = name("kp"); line("Shape *" + p + " = &" + n + ";"); shapes.push_back(p); if (c == "Both") line("Named *" + p + "n = &" + n + "; show(" + id() + ", " + p + "n->name());"); break; }
      case 13: { string n = name("bf"); line("Bits " + n + " = {}; " + n + ".lo = " + I(1) + "; " + n + ".mid = (int)" + I(1) + "; " + n + ".hi = " + I(1) + "; " + n + ".on = " + C(1) + "; " + n + ".c = (signed char)" + I(1) + ";"); line("show(" + id() + ", (" + n + ".lo += 5) + " + n + ".mid-- + (long)" + n + ".hi + " + n + ".on + (" + n + ".c = " + n + ".mid));"); break; }
      case 14: { string n = name("mx"); line("Mix " + n + "; " + n + ".d = 0; " + n + ".i = (int)" + I(1) + "; " + n + ".b[" + S(R(4)) + "] ^= (unsigned char)" + I(1) + "; show(" + id() + ", " + n + ".u);"); vars.push_back({n + ".u", 'u'}); break; }
      case 15: { string n = name("f"); auto v = vars[R(vars.size())], w = vars[R(vars.size())]; bool plain = w.s.find_first_of(".[>") == string::npos; line("auto " + n + " = [&" + (plain ? ", c_ = " + w.s : string(", c_ = 5")) + "](int z) mutable { c_ += 2; show(" + id() + ", z + c_); boom(" + id() + "); return z + (int)bump(" + id() + ", " + v.s + ") + (int)c_; };"); line("show(" + id() + ", " + n + "((int)" + I(1) + ") + " + n + "((int)" + I(1) + "));"); break; }
      default: { string n = name("m"); line("char " + n + "b[sizeof(N)]; N *" + n + " = new (" + n + "b) N(" + id() + ", (int)" + I(1) + "); show(" + id() + ", " + n + "->v); " + n + "->~N();"); break; }
    }
  }
  /// What a place of `w`, a `Walk`, gets: `k` says which class it is. `bare` allows a list without the name of the class.
  string worth(const string &w, int k, int d, bool bare) {
    static const char *const type[] = {"Flat", "Tail", "Wide", "Nest", "Solo", "std::pair<int, int>", "int"}, *const array[] = {"f", "t", "w", "n", "s", "p", "i"};
    const string T = type[k];
    auto go = [&] { return one(4) ? "(int)" + I(0) : w + ".go(" + id() + ", (int)" + I(0) + ")"; };
    switch (R(d > 0 ? 9 : 5)) {
      case 0: case 1: return w + ".make<" + T + ">(" + id() + ", (int)" + I(0) + ")";
      case 5: return "(" + go() + ", " + worth(w, k, d - 1, false) + ")";
      case 6: return "(" + (one(3) ? pick<string>({"true", "2 <= 5", "sizeof(int) > 1"}) : C(1)) + " ? " + worth(w, k, d - 1, false) + " : " + worth(w, k, d - 1, false) + ")";
      case 7: return "(" + w + "." + array[k] + "[2] = " + worth(w, k, d - 1, false) + ")";
      case 8: return w + "." + array[k] + "[" + go() + " & 3]";
      default: break;
    }
    const string name = bare && one(2) ? "" : T;
    switch (k) {
      case 0: return name + "{" + go() + (one(4) ? "" : ", " + go()) + "}";
      case 1: return one(2) ? "Tail(" + go() + ", " + go() + ")" : name + "{" + go() + ", " + go() + "}";
      case 2: return name + (one(2) ? "{{" + go() + ", " + go() + "}}" : "{" + go() + ", " + go() + "}");
      case 3: return name + "{" + go() + ", " + (one(2) ? worth(w, 0, 0, true) : "{" + go() + ", " + go() + "}") + (one(3) ? "" : ", " + go()) + "}";
      case 4: return name + "{" + go() + "}";
      case 5: return one(3) ? "std::make_pair(" + go() + ", " + go() + ")" : one(2) ? T + "(" + go() + ", " + go() + ")" : name + "{" + go() + ", " + go() + "}";
      default: return one(2) ? go() : "own(" + go() + " + " + go() + ")";
    }
  }
  /// An assignment to a place that its right side moves.
  string moved(const string &w) {
    int k = R(7);
    const string x(1, "ftwnspi"[k]);
    string to;
    switch (R(8)) {
      case 0: to = w + "." + x + "[" + w + ".at & 3]"; break;
      case 1: to = w + "." + x + "[" + w + ".at++ & 3]"; break;
      case 2: to = w + "." + x + "[" + w + ".go(" + id() + ", (int)" + I(0) + ") & 3]"; break;
      case 3: to = w + ".p" + x + "[" + S(R(2)) + "]"; break;
      case 4: to = one(2) ? "*(" + w + ".p" + x + " + 1)" : "*&*" + w + ".p" + x; break;
      default: to = "*" + w + ".p" + x; break;
    }
    // The place is one of two; the condition can be one that the compiler knows.
    const bool two = one(6);
    if (two) to = "(" + pick<string>({"true", "2 <= 5", "sizeof(int) == 4", w + ".at < 2", C(1)}) + " ? *" + w + ".p" + x + " : " + w + "." + x + "[" + S(R(4)) + "])";
    if (k == 3 && one(3)) { k = 0; to = w + (one(2) ? ".pn->in" : ".n[" + w + ".at & 3].in"); }
    return to + (k == 6 ? pick<string>({" = ", " = ", " += ", " ^= "}) : " = ") + worth(w, k, 2, !two || to[0] != '(') + ";";
  }
  /// The elements of a list come from left to right, but GCC reads a variable in it only when all of them are evaluated.
  void lists() {
    const string n = name("li"), i = n + "i", a = n + "a";
    auto e = [&] { return pick<string>({i, i + "++", "++" + i, "(" + i + " += 2)", "--" + i, i + " + 1", "-" + i, a + ".a", a + ".b", "(" + a + ".b = " + i + ")", "b(" + id() + ", " + i + ")", "bump(" + id() + ", " + i + ")", "(int)" + I(0)}); };
    auto three = [&] { return "{" + e() + ", " + e() + ", " + e() + "}"; };
    line("{ int " + i + " = " + S(R(5)) + "; Flat " + a + " = {" + pick<string>({i, i + "++"}) + ", " + i + "}; try {");
    for (int j = 2 + R(4); j > 0; j--) switch (R(6)) {
      case 0: line("  { int z[3] = " + three() + "; show(" + id() + ", z[0] * 49l + z[1] * 7l + z[2]); }"); break;
      case 1: line("  { Nest z = {" + e() + ", {" + e() + ", " + e() + "}, " + e() + "}; z = {" + e() + ", {" + e() + ", " + e() + "}, " + e() + "}; show(" + id() + ", z.k * 343l + z.in.a * 49l + z.in.b * 7l + z.z); }"); break;
      case 2: line("  { Tail z = {" + e() + ", " + e() + "}; z = " + pick<string>({"", "Tail"}) + "{" + e() + ", " + e() + "}; show(" + id() + ", z.a * 7l + z.c); }"); break;
      default: line("  " + a + " = " + pick<string>({"", "Flat"}) + "{" + e() + ", " + e() + "}; show(" + id() + ", " + a + ".a * 7l + " + a + ".b);"); break;
    }
    line("} catch (...) { show(" + id() + ", " + i + "); } show(" + id() + ", " + i + " * 49l + " + a + ".a * 7l + " + a + ".b); }");
  }
  /// A value that nobody uses.
  void unused() {
    switch (R(12)) {
      case 0: line(I(E()) + ";"); break;
      case 1: line("(void)" + I(E()) + ";"); break;
      case 2: line(C(E()) + ";"); break;
      case 3: line(D(E()) + ";"); break;
      case 4: line("(void)(" + O(E()) + ");"); break;
      case 5: line("(void)(" + L(E()) + " == " + L(1) + ");"); break;
      case 6: line(T2(E()) + ".sum();"); break;
      case 7: line("(" + I(2) + ", " + I(1) + ");"); break;
      case 8: line("(void)(" + C(1) + " ? " + I(1) + " : " + I(1) + ");"); break;
      case 9: line("(void)std::string(" + string("(size_t)(") + I(1) + " & 7), 'x').size();"); break;
      case 10: line("(void)*adr(" + id() + ", " + place(1) + ");"); break;
      default: line(C(1) + " && " + C(2) + ";"); break;
    }
  }
  void block(int n) { ind++; { Scope s(*this); for (int i = 0; i < n; i++) statement(); } ind--; }
  void leave() {
    switch (R(8)) {
      case 0: case 1: if (loops) { line("break;"); return; } break;
      case 2: if (real) { line("continue;"); return; } break;
      case 4: case 5: if (!outs.empty()) { line("goto " + pick(outs) + ";"); return; } break;
      case 3: still = true; line("throw " + pick<string>({"(int)" + I(1), "Worse((int)" + I(1) + ")", "Other{(int)" + I(1) + ", 3}", "std::string(\"left\")"}) + ";"); still = false; return;
      default: break;
    }
    line("return " + I(2) + ";");
  }
  void statement() {
    if (nest > 3) { unused(); return; }
    nest++;
    switch (R(37)) {
      case 34: case 35: { string n = name("wk"); line("{ Walk " + n + "; try {"); for (int i = 2 + R(4); i > 0; i--) line("  " + moved(n)); line("} catch (...) { show(" + id() + ", " + n + ".at); } " + n + ".all(" + id() + "); }"); break; }
      case 36: lists(); break;
      case 31: case 32: {     // something of main.cpp is thrown, or something of this file with the same name
        line("try {"); line(one(3) ? "  throw " + pick<string>({"hidden((int)" + I(0) + ")", "zoo::pet<hidden>((int)" + I(0) + ")", animal(true) + "((int)" + I(0) + ")"}) + ";" : "  zoo::lose((int)" + I(1) + " & 7, (int)" + I(1) + ");");
        std::vector<string> h;
        for (int i = 0; i < 9; i++) { string x = animal(); h.push_back("} catch (" + string(one(3) ? "const " : "") + x + (one(4) ? " " : " &") + "e) { show(" + id() + ", " + (x == "zoo::tail" ? "e.len" : one(2) ? "e.k" : "e.sound(4)") + ");"); }
        h.push_back("} catch (hidden &e) { show(" + id() + ", e.get());"); h.push_back("} catch (const hidden &e) { show(" + id() + ", e.get() + 1);");
        for (int i = 1 + R(5); i > 0; i--) { size_t k = R(h.size()); line(h[k]); h.erase(h.begin() + k); }
        line("} catch (...) { show(" + id() + ", 0); }");
        break;
      }
      case 33: line("try { show(" + id() + ", zoo::twin1((int)" + I(1) + ", zoo::twin2)); show(" + id() + ", zoo::twin1((int)" + I(1) + " & 7, [](int k) { return zoo::twin1(k + 1, zoo::twin2) + 3; })); } catch (...) { show(" + id() + ", 1); }"); break;
      case 30: { string n = name("br"); line("if (" + C(1) + ") {"); line("{"); block(1); line("}"); line(n + ":"); line("{"); block(1); line("}"); line("return " + I(1) + ";"); line("} else {"); line("{"); block(1); line("}"); line("if (" + C(1) + ") goto " + n + ";"); line("}"); break; }
      case 22: { string n = name("out"); line("{"); outs.push_back(n); block(2 + R(3)); outs.pop_back(); line("}"); line(n + ":;"); break; }
      case 23: { string n = name("again"); line("{ int " + n + "c = 0; " + n + ": " + n + "c++; {"); block(1 + R(3)); line("}"); line("if (" + n + "c < 3 && " + C(1) + ") goto " + n + "; }"); break; }
      case 24: { string n = name("mid"); line("if (" + C(1) + ") goto " + n + ";"); line("{"); block(1 + R(2)); line("}"); line(n + ":;"); break; }
      case 25: { string n = name("in"); line("{ int " + n + "c = 0; if (" + C(1) + ") goto " + n + "; while (true) { if (" + n + "c++ > 2 || " + C(1) + ") break;"); loops++; real++; bool w = inSwitch; inSwitch = false; line("{"); block(1 + R(2)); line("}"); line(n + ":;"); block(1 + R(2)); inSwitch = w; loops--; real--; line("} }"); break; }
      case 26: { string n = name("ci"); line("if (int " + n + " = (int)" + I(2) + ") {"); { Scope s(*this); vars.push_back({n, 'i'}); block(1 + R(2)); line("} else { show(" + id() + ", " + n + ");"); } line("}"); break; }
      case 27: { string n = name("cw"); line("int " + n + "k = 3; while (int " + n + " = (--" + n + "k > 0 ? (int)" + I(1) + " : 0)) {"); loops++; real++; bool w = inSwitch; inSwitch = false; { Scope s(*this); vars.push_back({n, 'i'}); block(1 + R(2)); } inSwitch = w; loops--; real--; line("}"); break; }
      case 28: { string n = name("cn"); still = true; line("if (N " + n + "(" + id() + ", (int)" + I(1) + "); " + n + ".v & 1) {"); still = false; { Scope s(*this); objects.push_back(n); block(1 + R(2)); if (one(2)) { line("} else {"); block(1); } } line("}"); break; }
      case 29: { string n = name("cs"); line("switch (int " + n + " = (int)" + I(1) + "; " + n + " & 3) {"); loops++; bool w = inSwitch; inSwitch = true; { Scope s(*this); vars.push_back({n, 'i'}); line("case 0: case 1:"); line("{"); block(1); line("}"); line("[[fallthrough]];"); line("default: {"); block(1); line("} break;"); line("case 2: show(" + id() + ", " + n + ");"); } inSwitch = w; loops--; line("}"); break; }
      case 0: case 1: case 2: case 3: case 4: case 5: declare(); break;
      case 6: case 7: unused(); break;
      case 8: case 9: line(place(2) + pick<string>({" = ", " += ", " -= ", " ^= "}) + I(E()) + ";"); break;
      case 10: line("show(" + id() + ", (long long)" + I(E()) + ");"); break;
      case 11: case 12: {
        line("if (" + C(E()) + ") {"); block(1 + R(3));
        if (one(2)) { line("} else if (" + C(2) + ") {"); block(1 + R(2)); }
        if (one(2)) { line("} else {"); block(1 + R(2)); }
        line("}");
        break;
      }
      case 13: { string n = name("i"); line("for (int " + n + " = 0; " + n + " < " + S(1 + R(4)) + " && " + C(1) + "; " + n + "++, " + I(1) + ") {"); loops++; real++; bool w = inSwitch; inSwitch = false; block(1 + R(3)); inSwitch = w; loops--; real--; line("}"); break; }
      case 14: { string n = name("w"); line("int " + n + " = " + S(R(5)) + "; while (" + n + "-- > 0 && " + C(1) + ") {"); loops++; real++; bool w = inSwitch; inSwitch = false; block(1 + R(3)); inSwitch = w; loops--; real--; line("}"); break; }
      case 15: { string n = name("w"); line("int " + n + " = " + S(R(4)) + "; do {"); loops++; real++; bool w = inSwitch; inSwitch = false; block(1 + R(3)); inSwitch = w; loops--; real--; line("} while (--" + n + " > 0 && " + C(1) + ");"); break; }
      case 16: {
        line("switch ((int)" + I(2) + " & 7) {");
        int k = 1 + R(5); bool dflt = false;
        loops++; bool w = inSwitch; inSwitch = true;
        for (int i = 0; i < k; i++) {
          if (!dflt && one(4)) { line("default: {"); dflt = true; } else line("case " + S(i) + ": {");
          // A jump inside of the branch, forward or back, and a `break` as the last statement in its block.
          const string n = one(3) ? name("sw") : "";
          const bool back = one(2), inner = !n.empty() || one(4);
          if (!n.empty()) line(back ? "static int " + n + "c; " + n + "c = 0; " + n + ": " + n + "c++;" : "if (" + C(1) + ") goto " + n + ";");
          const bool more = i + 1 < k && one(5);     // the next `case` stands inside of this block
          if (!n.empty() || more) line("{");
          block(1 + R(2));
          if (!n.empty() || more) line("}");
          if (!n.empty()) line(back ? "if (" + n + "c < 3 && " + C(1) + ") goto " + n + ";" : n + ": show(" + id() + ", " + I(0) + ");");
          if (more) { line("show(" + id() + ", " + I(0) + ");"); line("case " + S(k + i) + ": show(" + id() + ", " + I(1) + ");"); }
          line(one(3) ? "}" : inner ? "break; }" : "} break;");
        }
        inSwitch = w; loops--;
        line("}");
        break;
      }
      case 17: case 18: {
        line("try {"); block(1 + R(4));
        std::vector<string> h = {"} catch (int e) { show(" + id() + ", e);", "} catch (const Broken &e) { show(" + id() + ", e.n + e.kind());", "} catch (Broken &e) { e.n++; show(" + id() + ", e.n);", "} catch (Worse e) { show(" + id() + ", e.more);", "} catch (const std::string &e) { show(" + id() + ", (long)e.size());", "} catch (Other e) { show(" + id() + ", e.a * e.b);"};
        bool any = false;
        for (int i = R(3); i >= 0; i--) { size_t k = R(h.size()); line(h[k]); h.erase(h.begin() + k); any = true; ind++; if (one(5)) line("throw;"); else { Scope s(*this); statement(); } ind--; }
        if (!any || one(3)) { line("} catch (...) { show(" + id() + ", 0);"); block(1); }
        line("}");
        break;
      }
      case 19: { string n = name("x"); line("for (auto " + pick<string>({"", "&"}) + n + " : " + (arrays.empty() || one(2) ? "std::vector<int>{(int)" + I(1) + ", (int)" + I(1) + "}" : pick(arrays)) + ") {"); loops++; real++; bool w = inSwitch; inSwitch = false; ind++; line("show(" + id() + ", " + n + ");"); ind--; block(1 + R(2)); inSwitch = w; loops--; real--; line("}"); break; }
      case 20: { line("{"); block(2 + R(3)); line("}"); break; }
      default: { line("if (" + C(1) + ") {"); ind++; leave(); ind--; line("}"); break; }
    }
    nest--;
  }
  void body(int n) {
    Scope s(*this);
    line("tick();");
    for (int i = 0; i < n; i++) { nest = 0; statement(); }
    line("return " + I(2) + ";");
  }
  void globals(const string &p) {
    tag = p;
    o << "static long gl = 5;\nstatic int gi = 3;\n";
    o << "static int dflt" << p << "(int a, int c = bump(9050, gi), const N &n = N(9051, 3), int e = b(9052, gl) & 7) { show(9053, c); return a * 3 + c + n.v + e; }\n";
    vars.push_back({"gl", 'l'}); vars.push_back({"gi", 'i'});
    for (int i = 0; i < 5; i++) {
      char k = kind();
      string n = name("g");
      o << pick<string>({"static ", "", "static "}) << type(k) << " " << n << " = " << I(i ? 2 : 0) << ";\n";
      vars.push_back({n, k});
    }
    string n = name("go"); o << "static N " << n << "(" << id() << ", (int)" << I(1) << ");\n"; objects.push_back(n);
    n = name("gd"); o << "static double " << n << " = " << D(2) << ";\n"; doubles.push_back(n);
    n = name("ga"); o << "static int " << n << "[4] = {(int)" << I(1) << ", 2, (int)" << I(1) << "};\n"; arrays.push_back(n);
    n = name("gp"); o << "static Lit " << n << " = " << L(1) << ";\n"; lits.push_back(n);
    o << "static Two gq0(4, 5u);\nstatic N go0(3);\n";
    n = name("gq"); o << "static Two " << n << " = " << T2(1) << ";\n"; twos.push_back(n);
    (void)p;
  }
  /// A class of its own, with members, a base, and methods that call each other.
  void classes(const string &p) {
    size_t fs = functions.size();
    string c = "K" + p, base = one(2) ? "Square" : "Both";
    o << "struct " << c << " : " << base << " {\n";
    size_t v = vars.size();
    std::vector<V> mine;
    for (int i = 0; i < 3 + R(3); i++) { char k = kind(); mine.push_back({"m" + S(i) + "_", k}); o << "  " << type(k) << " m" << i << "_" << (one(5) && k != 'B' ? " : 7" : "") << ";\n"; }
    o << "  int arr_[4]; N obj_; static int shared_;\n";
    still = true;
    o << "  " << c << "(int a, unsigned u) : " << base << "(" << id() << ", a, (int)" << I(1) << ")";
    for (auto &m : mine) o << ", " << m.s << "(" << I(1) << ")";
    o << ", arr_{(int)" << I(1) << ", a, 3, (int)u}, obj_(" << id() << ", (int)" << I(1) << ") { show(" << id() << ", area(1)); shared_++; }\n";
    still = false;
    o << "  ~" << c << "() { show(" << id() << ", shared_--); }\n";
    // The members with a random type are only read, in `area`: some are bit fields, which have no address.
    vars.push_back({"arr_[1]", 'i'}); vars.push_back({"obj_.v", 'i'}); vars.push_back({"shared_", 'i'}); vars.push_back({"w", 'i'}); vars.push_back({"this->h", 'i'});
    objects.push_back("obj_"); arrays.push_back("arr_");
    int n = 1 + R(3);
    for (int i = 0; i < n; i++) {
      bool st = one(4);
      string f = "m" + S(i);
      if (st) {
        // A static method sees no members.
        auto kv = vars; auto ko = objects; auto ka = arrays; auto km = methods;
        vars.resize(v); vars.push_back({"shared_", 'i'}); objects.pop_back(); arrays.pop_back(); methods.clear();
        o << "  static int " << f << "(int a, unsigned u, long &l) {\n"; ind = 2;
        { Scope s(*this); vars.push_back({"a", 'i'}); vars.push_back({"u", 'u'}); vars.push_back({"l", 'l'}); body(1 + R(3)); }
        vars = kv; objects = ko; arrays = ka; methods = km;
      } else {
        o << "  " << (one(3) ? "virtual " : "") << "int " << f << "(int a, unsigned u, long &l) {\n"; ind = 2;
        { Scope s(*this); vars.push_back({"a", 'i'}); vars.push_back({"u", 'u'}); vars.push_back({"l", 'l'}); body(2 + R(3)); }
      }
      o << "  }\n";
      methods.push_back(f);
    }
    o << "  int area(int k) const override { show(" << id() << ", k); return " << base << "::area(k) + (int)(m0_ + m1_ * 3 + m2_) + arr_[k & 3]; }\n";
    o << "};\nint " << c << "::shared_ = " << R(9) << ";\n";
    vars.resize(v); objects.pop_back(); arrays.pop_back(); methods.clear();
    string f = "use" + p + S(fs);
    o << "static int " << f << "(int a, unsigned u, long &l) {\n  " << c << " k(a, u); " << c << " *q = &k; int r = 0;\n";
    for (int i = 0; i < n; i++) o << "  r += " << (one(2) ? "k." : "q->") << "m" << i << "(a + " << i << ", u, l);\n";
    o << "  " << c << " other(k); other.arr_[0]++; k = other; show(" << id() << ", k.area(0) + r);\n  return r;\n}\n";
    functions.push_back(f);
  }
  void function(const string &p) {
    string f = "f" + p + "_" + S(++fn);
    int k = R(5);
    ind = 1;
    if (k == 0) o << "template <class X> int " << f << "t(X a, unsigned u, long &l) {\n";
    else o << (k < 3 ? "static " : "inline ") << "int " << f << "(int a, unsigned u, long &l) {\n";
    { Scope s(*this); vars.push_back({"a", k == 0 ? 'l' : 'i'}); if (k == 0) vars.back() = vars.front(); vars.push_back({"u", 'u'}); vars.push_back({"l", 'l'}); body(3 + R(5)); }
    o << "}\n";
    if (k == 0) o << "static int " << f << "(int a, unsigned u, long &l) { return " << f << "t<" << type("iulmc"[R(5)]) << ">(a, u, l) + " << f << "t<" << type("iul"[R(3)]) << ">(a + 1, u, l); }\n";
    functions.push_back(f);
  }
  void program(const string &p) {
    o << prelude;
    // A class that only this file knows; the others have one with the same name.
    string f, g, h;
    for (int i = 0, n = 1 + R(4); i < n; i++) { char k = "iulmch"[R(6)]; string m = "x" + S(i); f += type(k) + " " + m + "; "; g += (i ? ", " : "") + m + "((" + type(k) + ")(k * " + S(R(9) + 1) + "))"; h += (i ? " ^ " : "") + ("(int)" + m); }
    o << "namespace { struct hidden { " << f << "hidden(int k) : " << g << " {} static int n(int k) { return k * " << R(20) + 2 << "; } int get() const { return " << h << "; } }; }\n";
    o << "\nnamespace p" << p << " {\n";
    globals(p);
    grab = "[&]";
    int n = 2 + R(3);
    for (int i = 0; i < n; i++) { function(p); if (i == 1) classes(p); }
    o << "void run() {\n";
    for (int f : {0, 1, 2, 3, 5, 8, 12, 17, 23, 30, 40, 55, 80, 120, 200}) {
      o << "  fuse = " << f << "; count = 0; budget = 1500; show(9100, " << f << ");\n  try { long l = " << R(100) << "; show(9101, " << functions.back() << "(" << R(50) << ", " << R(50) << "u, l)); show(9102, l); }\n"
        << "  catch (int e) { show(9103, e); } catch (const Broken &e) { show(9104, e.n * 10 + e.kind()); } catch (const std::string &e) { show(9105, (long)e.size()); } catch (Other e) { show(9106, e.a); } catch (long e) { show(9107, e); }\n";
    }
    for (auto &v : vars) o << "  show(9110, (long long)" << v.s << ");\n";
    for (auto &v : objects) o << "  show(9111, " << v << ".v);\n";
    for (auto &v : doubles) o << "  showd(9112, " << v << ");\n";
    o << "  show(9113, " << lits[0] << ".x); show(9114, " << twos[0] << ".sum()); show(9115, Box<int>::made);\n}\n}\n";
  }
};

int main(int argc, char **argv) {
  if (argc < 3) { std::cerr << "random DIRECTORY COUNT [SEED [RUNTIME]]\n"; return 2; }
  string d = argv[1];
  std::filesystem::create_directories(d);
  std::ofstream(d + "/zoo.h") << zoo;
  int n = std::stoi(argv[2]);
  uint64_t seed = argc > 3 ? std::stoull(argv[3]) : 1;
  for (int i = 0; i < n; i++) {
    state = (seed * 1000003 + i + 1) * 0x9E3779B97F4A7C15ull | 1;
    for (int k = 0; k < 20; k++) rnd();
    std::ofstream o(d + "/p" + S(i) + ".cpp");
    Gen(o).program(S(i));
  }
  if (argc > 4) {
    string r = std::filesystem::absolute(argv[4]).string(), l;
    std::filesystem::create_directories(d + "/blood");
    std::ofstream t(d + "/translate.txt"), b(d + "/blood/package.blood");
    t << "namespace rnd\nprogram rnd\nheaders " << r << "/include\nextra " << r << "/lib/std.cpp\ninclude .\nflag -std=gnu++20\nflag -D__NO_CTYPE\nfile main.cpp\n";
    for (int i = 0; i < n; i++) t << "file p" << i << ".cpp\n";
    for (string f : {"mem", "os", "rt", "libc", "stdio", "start"}) t << "runtime " << r << "/" << f << ".blood\n";
    t << "out blood\n";
    // LS4 is described in the same way.
    for (std::ifstream in(r + "/../ls4/package.blood"); std::getline(in, l);) {
      for (size_t at; (at = l.find("\"ls4")) != string::npos;) l.replace(at, 4, "\"rnd");
      b << l << "\n";
    }
  }
  std::ofstream o(d + "/main.cpp");
  o << R"(#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
bool quiet = false, started = false;
int fuse = 0, count = 0, budget = 1000000;
long total = 0;
int early[200000];
int earlies = 0;
// What happens before `main` is kept, and `main init` prints it.
void show(int id, long long v) { if (quiet) return; if (!started) { if (earlies < 199998) { early[earlies++] = id; early[earlies++] = (int)(v ^ (v >> 32)); } return; } printf("%d %lld\n", id, v); }
void showd(int id, double v) { long long k; if (v != v) v = 0.0 / 0.0 > 1 ? 0 : 7777; memcpy(&k, &v, 8); show(id, k); }
void tick() { if (--budget < 0) { printf("enough\n"); quiet = true; exit(3); } }
)";
  o << keepers;
  for (int i = 0; i < n; i++) o << "namespace p" << i << " { void run(); }\n";
  o << "int main(int argc, char **argv) {\n  started = true;\n  if (argc < 2) return 2;\n  if (!strcmp(argv[1], \"init\")) { for (int i = 0; i < earlies; i += 2) printf(\"%d %d\\n\", early[i], early[i + 1]); return 0; }\n  switch (atoi(argv[1])) {\n";
  for (int i = 0; i < n; i++) o << "    case " << i << ": p" << i << "::run(); break;\n";
  o << "  }\n  // What is destroyed at the end of the program is printed as well.\n  return 0;\n}\n";
}
