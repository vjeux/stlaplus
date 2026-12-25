// Prints what the C++ language does: the output has to be the same when this file is translated to Blood.
#include <math.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <exception>
#include <initializer_list>
#include <string>
#include <utility>
#include <vector>

static int depth;
static void say(const char *s, long n) { printf("%s %ld\n", s, n); }

// ---- integers
template <class T> static T min_of() { return T(T(-1) < T(0) ? T(1) << (sizeof(T) * 8 - 1) : 0); }
static void integers() {
  signed char sc = -100; unsigned char uc = 200; short s = -30000; unsigned short us = 60000; int i = -2000000000; unsigned u = 4000000000u; long l = -9000000000000000000; unsigned long ul = 18000000000000000000ul;
  printf("%d %d %d %u\n", sc + uc, sc * uc, s * 2, us * us);
  printf("%u %u %ld %lu\n", u + 1000000000u, i + u, l / 7, ul % 1000);
  printf("%d %d %d %d\n", -7 / 2, -7 % 2, -7 >> 1, 7 / -2);
  printf("%u %d %ld\n", unsigned(-7) >> 28, (signed char)(200), (long)(int)u);
  printf("%d %d %d\n", sc < uc, i < 0, (unsigned)i > u);
  printf("%d %u %lu\n", ~5, ~5u, ~5ul);
  sc += 100; uc += 100; s -= 10000; us <<= 1; printf("%d %d %d %d\n", sc, uc, s, us);
  uc++; ++sc; us--; printf("%d %d %d %d %d\n", uc++, sc--, --us, uc, sc);
  bool b = 5; b = !b; printf("%d %d\n", b, (int)true + true);
  char c = 'a'; c += 2; printf("%c %d\n", c, c > 'b');
  long shift = 1; for (int k = 0; k < 70; k += 23) printf("%ld ", shift << (k & 63)); printf("\n");
  printf("%d %d %lu\n", min_of<int>() + 1, min_of<short>(), (unsigned long)min_of<long>());
  int x = 5; x = x++ + ++x; printf("%d\n", x);
  int a[4] = {1, 2, 3, 4}; int k = 0; a[k++] = a[k] + 10; printf("%d %d %d %d %d\n", a[0], a[1], a[2], a[3], k);
  k = 1; a[k] = k = 3; printf("%d %d\n", a[1], a[3]);
  unsigned long big = 0xffffffffffffffffull; printf("%lu %lu\n", big * big, big / 3);
}

// ---- floating point
static void floats() {
  double d = 0.1 + 0.2; float f = 0.1f + 0.2f; printf("%.17g %.9g %.17g\n", d, f, (double)f * 3);
  printf("%d %d %ld %u\n", (int)-3.7, (int)3.7, (long)1e18, (unsigned)3e9);
  printf("%.17g %.17g %.17g\n", 1.0 / 3, (double)(1ul << 63), (double)-7l);
  float g = 16777216.0f; g += 1; printf("%.9g %d\n", g, 0.1f == 0.1);
  double nan = 0.0 / 0.0 * 0; printf("%d %d %d\n", nan == nan, nan != nan, nan < 1);
  printf("%d\n", 1e300 * 1e10 > 1e308);
  d = 5; d /= 2; d -= 0.25; int n = 7; n *= 1.5; printf("%g %d\n", d, n);
}

// ---- structures, unions, bit fields
struct Bits { unsigned a : 3; unsigned b : 7; unsigned c : 22; int d : 5; bool e : 1; unsigned long f : 40; };
union Mix { int i; unsigned char b[4]; float f; struct { unsigned short lo, hi; } h; };
struct Point { int x, y; Point operator+(Point o) const { return {x + o.x, y + o.y}; } bool operator==(const Point &) const = default; };
struct Wrap { int v; Wrap(int v = 0) : v(v) {} Wrap &operator++() { ++v; return *this; } Wrap operator++(int) { Wrap t = *this; ++v; return t; } operator int() const { return v; } };
struct Deep { Point p[3]; Wrap w; char name[5]; Mix m; };
enum Color : unsigned char { red, green = 5, blue };
enum class Big : long { a = 1l << 40, b };
static Point twice(Point p) { p.x *= 2; p.y *= 2; return p; }
static void structures() {
  Bits b{}; b.a = 9; b.b = 100; b.c = 0x3fffff; b.d = -5; b.e = true; b.f = 0x1234567890ul; b.b++; b.a += 3; b.d -= 20;
  printf("%u %u %u %d %d %lx %zu\n", b.a, b.b, b.c, b.d, b.e, (unsigned long)b.f, sizeof b);
  Mix m; m.f = 1.5f; printf("%x %d %x %x\n", m.i, m.b[3], m.h.lo, m.h.hi); m.b[0] = 7; printf("%x\n", m.i);
  Deep d = {{{1, 2}, {3, 4}}, 7, "abc", {5}}, e = d; e.p[2] = e.p[0] + e.p[1]; e.w++; ++e.w; e.name[1] = 'X'; d = e; d.p[0].x = 50;
  printf("%d %d %d %s %d %d %d\n", e.p[2].x, e.p[2].y, (int)e.w, d.name, d.p[0].x, e.p[0].x, e.m.i);
  Point p = twice({3, 4}), *q = &p; q->x++; printf("%d %d %d\n", p.x, p.y, p == Point{7, 8});
  Color c = green; c = Color(c + 1); printf("%d %d %d\n", c, c == blue, (int)sizeof c); printf("%ld\n", long(Big::b));
  int Point::*pm = &Point::y; printf("%d\n", p.*pm); auto f = &Point::operator+; printf("%d\n", (p.*f)({1, 1}).x);
  int g[3][4]; for (int i = 0; i < 12; i++) g[i / 4][i % 4] = i * i; int (*row)[4] = g + 1; printf("%d %d %zu %ld\n", (*row)[2], row[1][3], sizeof g, &g[2][1] - &g[0][0]);
}

// ---- classes: order of construction, destruction, virtual functions
struct Noisy { const char *n; Noisy(const char *n) : n(n) { printf("%*s+%s\n", depth++, "", n); } Noisy(const Noisy &o) : n(o.n) { printf("%*s=%s\n", depth++, "", n); } Noisy(Noisy &&o) : n(o.n) { o.n = "moved"; printf("%*s>%s\n", depth++, "", n); } ~Noisy() { printf("%*s-%s\n", --depth, "", n); } Noisy &operator=(const Noisy &o) { printf("%s:=%s\n", n, o.n); n = o.n; return *this; } };
static Noisy make(const char *n) { return Noisy(n); }
static Noisy named(const char *n, bool b) { Noisy r(n); if (b) return r; return Noisy("other"); }
static Noisy only(const char *n) { Noisy r(n); r.n = "only"; return r; }
static int use(const Noisy &a, const Noisy &b) { return strlen(a.n) + strlen(b.n); }
struct Base { Noisy m; int v = 3; Base() : m("base.m") { hello(); } virtual ~Base() { printf("~Base\n"); hello(); } virtual void hello() const { printf("Base %d\n", v); } virtual int sum(int a, int b = 5) { return a + b + v; } };
struct Side { long s = 77; virtual void side() { printf("Side %ld\n", s); } virtual ~Side() { printf("~Side\n"); } };
struct Derived : Base, Side { Noisy k; Derived() : k("derived.k") { v = 9; hello(); } ~Derived() override { printf("~Derived\n"); } void hello() const override { printf("Derived %d\n", v); } int sum(int a, int b) override { return Base::sum(a, b) * 2; } void side() override { printf("Derived side %d %ld\n", v, s); } };
struct Pure { virtual int f(int) const = 0; virtual ~Pure() = default; };
template <int N> struct Times final : Pure { int f(int x) const override { return x * N; } };
static void classes() {
  { Noisy a("a"), b("b"); a = b; Noisy c = a; Noisy d = std::move(b); say("use", use(make("t1"), Noisy("t22"))); }
  { Noisy r = make("made"); const Noisy &k = make("kept"); say("len", strlen(k.n) + strlen(r.n)); Noisy x = named("one", true), y = named("two", false), z = only("three"); }
  bool b = depth == 0 && use(make("yes"), make("no")) > 3; say("b", b);
  int z = b ? use(Noisy("p"), Noisy("q")) : use(Noisy("r"), Noisy("s")); say("z", z);
  { Derived d; Base &r = d; Side *s = &d; r.hello(); s->side(); say("sum", r.sum(1)); say("same", static_cast<Derived *>(s) == &d); say("cast", dynamic_cast<Derived *>(s) == &d); say("null", dynamic_cast<Derived *>(static_cast<Side *>(nullptr)) == nullptr); Side t; say("not", dynamic_cast<Derived *>(&t) == nullptr); }
  Side *s = new Derived; delete s;
  Base *arr = new Base[2]; arr[1].v = 8; delete[] arr;
  Pure *ps[] = {new Times<2>, new Times<3>, new Times<5>}; int t = 1; for (Pure *p : ps) t = p->f(t); say("times", t); for (Pure *p : ps) delete p;
  for (int i = 0; i < 3; i++) { Noisy n("loop"); if (i == 1) continue; if (i == 2) break; say("i", i); }
}

// ---- exceptions
struct Error { int code; Error(int c) : code(c) {} virtual ~Error() {} virtual const char *what() const { return "error"; } };
struct Bad : Error { Noisy n; Bad(int c) : Error(c), n("bad.n") {} const char *what() const override { return "bad"; } };
struct Half { Noisy a; Noisy b; Half(int k) : a("half.a"), b(k ? "half.b" : throw 5) { if (k == 2) throw Bad(k); } };
static int thrower(int k) { Noisy n("in thrower"); if (k == 1) throw 42; if (k == 2) throw Bad(7); if (k == 3) throw std::string("text"); if (k == 4) throw Error(9); return k; }
static int catcher(int k) {
  try { Noisy t("in try"); int r = thrower(k); return r * 100; }
  catch (int i) { return i; }
  catch (const Bad &b) { printf("%s %d\n", b.what(), b.code); return -1; }
  catch (Error &e) { printf("%s %d\n", e.what(), e.code); return -2; }
  catch (...) { printf("something\n"); return -3; }
}
struct Watch { const char *n; int before = std::uncaught_exceptions(); ~Watch() { printf("%s %d %d\n", n, before, std::uncaught_exceptions()); try { throw 'c'; } catch (char) { printf("inside %d\n", std::uncaught_exceptions()); } } };
template <class T> struct Outside { template <class U> static int size(U); int twice(int x); };
template <class T> template <class U> int Outside<T>::size(U) { return sizeof(T) * 10 + sizeof(U); }
template <class T> int Outside<T>::twice(int x) { return x * 2 + sizeof(T); }
template int Outside<long>::size<short>(short);
template int Outside<int>::twice(int);
template struct Outside<char>;
static void exceptions() {
  try { Watch w{"first"}; { Watch v{"second"}; } throw 3; } catch (int) { printf("caught %d\n", std::uncaught_exceptions()); try { Watch x{"third"}; throw; } catch (int i) { printf("again %d %d\n", i, std::uncaught_exceptions()); } }
  for (int k = 0; k < 5; k++) say("catcher", catcher(k));
  for (int k = 0; k < 4; k++) try { Half h(k); say("half", k); } catch (int i) { say("int", i); } catch (Error &e) { say(e.what(), e.code); }
  try { try { thrower(2); } catch (Error &e) { e.code++; throw; } } catch (Bad &b) { say("again", b.code); }
  try { try { throw 1; } catch (int) { throw 2.5; } } catch (double d) { printf("%g\n", d); }
  say("depth", depth);
}

// ---- control flow
static int jumps(int n) {
  int r = 0;
again:
  for (int i = 0;; i++) {
    switch (n) {
      case 0: r += 1; [[fallthrough]];
      case 1: r += 10; break;
      case 2: { Noisy x("case"); r += 100; if (i < 2) continue; goto out; }
      case 3: n = 1; r += 1000; goto again;
      case -1: return r - 5;
      default: r += 7; n -= 5; if (n > 10) continue; n = n < 0 ? -1 : 2;
    }
    if (i > 1) break;
  }
out:
  do { r++; if (r % 3 == 0) continue; if (r % 7 == 0) break; } while (r % 5);
  while (int k = r % 4) { r += k; if (r > 5000) return -r; }
  return r;
}
static unsigned rec(unsigned n) { return n < 2 ? n : rec(n - 1) + rec(n - 2); }
static int statics() { static int n = 3; static Noisy s("static"); static const int t[] = {4, 5, 6}; return n++ + t[n % 3]; }
template <class F> static int apply(F f, int n) { int r = 0; for (int i = 0; i < n; i++) r = f(r, i); return r; }
static int add(int a, int b) { return a + b; }
static long at_v(long **at, long *v) { long a = 5, b = 6; long *w = v; *at = v + (a = b, statics() > 0); **at = a + jumps(1); at[0] = &w[statics() > 1000]; long *n = *at; n[statics() > 0] = b; return *n + **at + w[1]; }
static void control() {
  long cell[3] = {1, 2, 3}, *cp = cell; say("names", at_v(&cp, cell)); say("cell", cell[0] * 100 + cell[1] * 10 + cell[2]);
  for (int n = -1; n < 25; n += 3) say("jumps", jumps(n));
  long low = 4, high = 9; std::vector<long> picks; picks.push_back(low > high ? low : high); picks.push_back(low < high ? low : high); say("picks", picks[0] * 10 + picks[1]);
  say("rec", rec(20)); say("statics", statics()); say("statics", statics());
  int base = 3; auto lam = [&, k = base * 2](int a, int b) mutable { base++; k += b; return a + k; }; say("lambda", apply(lam, 5)); say("base", base);
  say("pointer", apply(add, 10)); int (*fp)(int, int) = [](int a, int b) { return a * 2 + b; }; say("fp", apply(fp, 6));
  std::vector<std::pair<int, std::string>> v = {{1, "one"}, {2, "two"}, {3, "three"}}; for (auto &[a, s] : v) { a *= 2; s += "!"; } for (const auto &p : v) printf("%d%s ", p.first, p.second.c_str()); printf("\n");
  const char *s = "x\ty\"z\\\n"; say("len", strlen(s)); printf("%s", s); int sum = 0; for (int x : {5, 6, 7}) sum = sum * 10 + x; say("list", sum);
  int i = 0; int a = (i++, i++, i); say("comma", a * 10 + i); i = 5; i += i++ + 2; say("i", i); say("cond", i > 3 ? i < 5 ? 1 : 2 : 3); say("and", (i && a) + (i || 0) * 2 + (!i) * 4);
}

// ---- functions with any number of arguments
static double add(int n, va_list ap) { double r = 0; for (int i = 0; i < n; i++) r += i % 2 ? va_arg(ap, double) : va_arg(ap, int); return r; }
static double sum(int n, ...) { va_list ap; va_start(ap, n); double a = add(n, ap); va_end(ap); return a; }
static void note(const char *f, ...) {
  va_list ap, again; va_start(ap, f); va_copy(again, ap);
  char b[64]; int n = vsnprintf(b, sizeof b, f, again); va_end(again);
  printf("%d <%s> <", n, b); vprintf(f, ap); va_end(ap); printf(">\n");
  va_start(ap, f); char c[64]; vsprintf(c, f, ap); va_end(ap); va_start(ap, f); vfprintf(stdout, f, ap); va_end(ap); printf(" %d\n", strcmp(b, c));
}
// A jump into the body of a loop.
static int into(int n, bool jump) {
  int r = 0, k = 0;
  Noisy a("into");
  if (jump) goto work;
  while (true) {
    r += 100;
    if (++k > 3) return r;
    if (k == 2) continue;
  work:
    Noisy b("work");
    r += n;
    if (r % 7 == 0 && r < 60) goto work;
    if (r > 400) break;
    n++;
  }
  return -r;
}
// A jump into another branch.
static int branch(int n) {
  Noisy a("branch");
  if (n == 1) { if (depth > 100) return 1; else goto other; }
  else if (n == 2) return 2;
  else { other: Noisy b("other"); std::string s = "n" + std::to_string(n); throw s; }
}
static int caught(int n) { try { return branch(n); } catch (const std::string &s) { return 1000 + s.size() * 10 + s[1]; } }
// `case` inside of a block, and a block with labels whose last statement is `break`.
static int inner(int k) {
  switch (k) {
  case 0: { return 10;
  case 1: return 11;
  case 2: printf("two ");
  case 3: printf("three "); break;
  default: printf("other "); break; }
  }
  return -1;
}
static int after(int k) { int r = 0; switch (k) { case 0: { r += 1; case 1: r += 10; case 2: r += 100; } r += 1000; break; case 3: r = 7; } return r; }
static int again(int k) {
  int r = 0;
  switch (k) {
  case 0: { r = 2; more: r += 5; if (r < 20) goto more; break; }
  case 1: { r = 3; if (k) goto end; r = 4; end: r *= 2; break; }
  case 2: { r = 1; next: r++; if (r < 5) goto next; } break;
  default: r = 9;
  }
  return r;
}
static int rounds(int k) {
  int r = 0;
  for (int i = 0; i < 3; i++) {
    switch (k + i) {
    case 0: { x: r += 7; if (r < 20) goto x; continue; }
    case 1: { r++; if (r & 1) goto y; r += 100; y: if (r > 50) return r; break; }
    default: r += 2;
    }
    r += 1000;
  }
  return r;
}
static int leaps(int k) { int r = 0; switch (k) { case 0: r = 1; if (k == 0) goto end; r = 50; end: r *= 2; break; case 1: r = 2; again: r += 5; if (r < 20) goto again; break; case 2: { Noisy x("jump"); r = 3; if (k) goto out; } r = 9; out: r++; default: r += 4; } return r; }
// Goes through a graph without recursion: labels in a branch of `switch`, and jumps to them out of another `switch`.
static int walk(const std::vector<std::vector<int>> &g, int start, std::vector<int> &out) {
  enum color { white, grey, black };
  std::vector<color> c(g.size(), white); std::vector<int> stack; int steps = 0;
  stack.push_back(start);
  while (!stack.empty()) {
    int n = stack.back(); Noisy l("node"); steps++;
    switch (c[n]) {
    case black: stack.pop_back(); break;
    case grey:
    case white:
      c[n] = grey;
      if (g[n].empty()) goto done;
      for (int m : g[n]) {
        switch (c[m]) {
        case black: break;
        case grey: printf("circle %d ", m); return -steps;
        case white: stack.push_back(m); goto pushed;
        }
      }
    done:
      c[n] = black; out.push_back(n); stack.pop_back();
    pushed:
      break;
    }
  }
  return steps;
}
// Functions with names that the translator uses for parameters, called through pointers.
static int f(int x) { return x + 1; } static int a0(int x) { return x * 2; } static int a1(int x, int y) { return x - y; } static int mem(int x) { return x ^ 5; } static int fp(int x, int y) { return x * y; } static int sp(int x) { return x - 9; }
static void pointers(int n) {
  int (*one[])(int) = {f, a0, mem, sp}; int (*two[])(int, int) = {a1, fp};
  for (auto p : one) printf("%d ", p(n)); for (auto p : two) printf("%d ", p(n, 3)); printf("\n");
}
static void switches() {
  for (int k = 0; k < 5; k++) printf("%d %d %d %d %d\n", inner(k), after(k), again(k), rounds(k), leaps(k));
  std::vector<std::vector<int>> g = {{1, 2}, {3}, {3, 4}, {}, {}}; std::vector<int> o;
  printf("= %d", walk(g, 0, o)); for (int x : o) printf(" %d", x); printf("\n");
  g[4].push_back(0); o.clear(); printf("= %d", walk(g, 0, o)); for (int x : o) printf(" %d", x); printf("\n");
}
static void numbers() {
  for (double x : {0.3, -0.7, 1e-310, 0.0, 1e300, 12345.678}) {
    int e = 7; double m = frexp(x, &e); printf("%.17g %d %.17g %.17g %.17g %.17g\n", m, e, sin(x), cos(x), tan(x), atan(x));
    printf("%.17g %.17g %.17g %.17g\n", atan2(x, 2), nextafter(x, 1), tanh(x), asinh(x));
  }
  double x = strtod("0.4", nullptr);     // a number that the compiler does not know, so that it does not calculate itself
  printf("%.17g %.17g %.17g %.17g %.17g %.17g\n", asin(x), acos(x), sinh(x), cosh(x), acosh(x + 1), atanh(x));
  __builtin_prefetch(&depth, 0, 3);
}
static void variadic() { printf("%.2f\n", sum(5, 1, 2.5, 3, 4.25, 5)); note("line %u, expected '%s' %c %ld", 7u, "and", 'x', -5l); note("%5.1f|%-6s|%06d|%x|%%", 3.14159, "ab", 42, 255); }

int counter = 5; static Noisy global("global"); int later = counter * 2 + rec(5);
int main() { integers(); floats(); structures(); classes(); exceptions(); control(); switches(); pointers(7); pointers(-2); say("into", into(3, false)); say("into", into(3, true)); say("into", into(7, true)); say("into", into(500, true)); for (int n = 1; n < 4; n++) say("branch", caught(n)); variadic(); numbers(); say("later", later); return 3; }
