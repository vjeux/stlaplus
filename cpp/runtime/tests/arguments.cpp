// Prints in which order arguments, operands and both sides of an assignment are evaluated. C++ leaves much of it open, and
// each compiler has its own way. The originals are compiled with GCC, so the port has to print what this file prints when
// GCC compiles it. With Clang it prints something else.
#include <initializer_list>
#include <functional>
#include <memory>
#include <new>
#include <stdio.h>
#include <string>
#include <utility>
#include <vector>

#define SHOW(name, ...) do { printf("%-32s", name); { __VA_ARGS__; } printf("\n"); } while (0)
static int say(const char *s, int v = 0) { printf("%s ", s); return v; }

// ---- calls, constructors and operators
struct S {
  int v;
  S(int a = 0) : v(a) {}
  S(int a, int b) : v(a + b) {}
  S(const S &o) : v(o.v) {}
  ~S() {}
  int m(int a, int) { return a; }
  S &c(int) { return *this; }
  static int st(int a, int) { return a; }
  int operator()(int a, int) { return a; }
  int operator[](int i) { return i; }
  S &operator=(const S &o) { v = o.v; return *this; }
  S &operator+=(const S &) { return *this; }
  virtual int vm(int a, int) { return a; }
};
struct P { int v; P(int a, int) : v(a) {} };        // nothing but a number
struct Three { int a, b, c; };
struct Base { Base(int, int) {} };
struct Derived : Base { int x, y; Derived(int, int) : Base(say("b1"), say("b2")), x(say("x")), y(say("y")) {} };
static S one;
static S &obj(const char *s) { say(s); return one; }
static S *ptr(const char *s) { say(s); return &one; }
static S make(const char *s) { say(s); return S(1); }
static P small(const char *s) { say(s); return P(1, 2); }
static int two(int, int) { return 1; }
static int three(int, int, int) { return 1; }
static int refs(const int &, const int &) { return 1; }
static int values(S, S) { return 1; }
static int objects(const S &, const S &) { return 1; }
static inline int inlined(int a, int b) { return a + b; }
static int defaults(int a, int = say("default")) { return a; }
static int many(const char *, ...) { return 0; }
template <class T> static int generic(T, T) { return 1; }
static S operator+(const S &a, const S &b) { return S(a.v + b.v); }
static S operator-(S, S) { return S(1); }
static bool operator==(const S &a, const S &b) { return a.v == b.v; }
static bool operator&&(const S &, const S &) { return true; }
static S &operator<<(S &a, int) { return a; }
static P operator+(P a, P b) { return P(a.v, b.v); }
static int (*pointer())(int, int) { say("fp"); return two; }
static int numbers[4];

static void calls() {
  SHOW("f(a, b)", two(say("a"), say("b")));
  SHOW("f(a, b, c)", three(say("a"), say("b"), say("c")));
  SHOW("f(const int &, const int &)", refs(say("a"), say("b")));
  SHOW("f(S, S)", values(make("a"), make("b")));
  SHOW("f(S(int), S(int))", values(say("a"), say("b")));
  SHOW("f(const S &, const S &)", objects(make("a"), make("b")));
  SHOW("inline", inlined(say("a"), say("b")));
  SHOW("template", generic(say("a"), say("b")));
  SHOW("f(f(a, b), f(c, d))", two(two(say("a"), say("b")), two(say("c"), say("d"))));
  SHOW("static method", S::st(say("a"), say("b")));
  SHOW("o.m(a, b)", obj("o").m(say("a"), say("b")));
  SHOW("p->m(a, b)", ptr("p")->m(say("a"), say("b")));
  SHOW("p->virtual(a, b)", ptr("p")->vm(say("a"), say("b")));
  SHOW("temporary.m(a, b)", make("t").m(say("a"), say("b")));
  SHOW("o.c(a).c(b)", obj("o").c(say("a")).c(say("b")));
  SHOW("o(a, b)", obj("o")(say("a"), say("b")));
  SHOW("o[a]", obj("o")[say("a")]);
  SHOW("o = o", obj("a") = obj("b"));
  SHOW("o += o", obj("a") += obj("b"));
  SHOW("o + o, references", obj("a") + obj("b"));
  SHOW("o + o, temporaries", make("a") + make("b"));
  SHOW("o - o, by value", make("a") - make("b"));
  SHOW("o == o", (void)(make("a") == make("b")));
  SHOW("o != o", (void)(make("a") != make("b")));
  SHOW("o && o", (void)(make("a") && make("b")));
  SHOW("o << a << b", obj("o") << say("a") << say("b"));
  SHOW("small + small", small("a") + small("b"));
  SHOW("operator+(a, b)", operator+(make("a"), make("b")));
  SHOW("S x(a, b)", S x(say("a"), say("b")));
  SHOW("S x{a, b}", S x{say("a"), say("b")});
  SHOW("S(a, b)", S(say("a"), say("b")));
  SHOW("S{a, b}", S{say("a"), say("b")});
  SHOW("P x(a, b)", P x(say("a"), say("b")));
  SHOW("P x{a, b}", P x{say("a"), say("b")});
  SHOW("f(S(a, b), S(c, d))", objects(S(say("a"), say("b")), S(say("c"), say("d"))));
  SHOW("Three{a, b, c}", Three x{say("a"), say("b"), say("c")});
  SHOW("int[] {a, b, c}", int x[] = {say("a"), say("b"), say("c")});
  SHOW("new S(a, b)", delete new S(say("a"), say("b")));
  SHOW("new S{a, b}", delete new S{say("a"), say("b")});
  SHOW("new (place) S(a, b)", alignas(S) char m[sizeof(S)]; new (say("place") + m) S(say("a"), say("b")));
  SHOW("default argument", defaults(say("a")));
  SHOW("pointer to a function", pointer()(say("a"), say("b")));
  SHOW("f(...)", many("", say("a"), say("b"), say("c")));
  SHOW("std::pair", std::pair<int, int> x(say("a"), say("b")));
  SHOW("std::make_pair", std::make_pair(say("a"), say("b")));
  SHOW("vector{a, b, c}", std::vector<int> v{say("a"), say("b"), say("c")});
  SHOW("emplace_back(a, b)", std::vector<S> v; v.emplace_back(say("a"), say("b")));
  SHOW("base and members", Derived d(say("p"), say("q")));
  SHOW("c ? f(a, b) : f(c, d)", (void)(say("c", 1) ? two(say("a"), say("b")) : two(say("c"), say("d"))));
  SHOW("lambda", [](int, int) { return 1; }(say("a"), say("b")));
  SHOW("captures", auto f = [x = say("x"), y = say("y")](int a, int) { return a + x + y; }; f(say("a"), say("b")));
  SHOW("std::function", std::function<int(int, int)> g = two; g(say("a"), say("b")));
  SHOW("f((a, b), (c, d))", two((say("a"), say("b")), (say("c"), say("d"))));
  SHOW("string + string", (void)(std::string(1, say("a", 65)) + std::string(1, say("b", 66)) + std::string(1, say("c", 67))));
}

// ---- operators of numbers, and assignments
static void operators() {
  SHOW("a + b", (void)(say("a") + say("b")));
  SHOW("a * b - c", (void)(say("a") * say("b") - say("c")));
  SHOW("a < b", (void)(say("a") < say("b")));
  SHOW("a << b", (void)(say("a") << say("b")));
  SHOW("a - f(b, c) + d", (void)(say("a") - two(say("b"), say("c")) + say("d")));
  SHOW("x[a] = b", numbers[say("a")] = say("b"));
  SHOW("x[a] += b", numbers[say("a")] += say("b"));
  SHOW("x[a] = x[b] = c", numbers[say("a")] = numbers[say("b")] = say("c"));
  SHOW("p[i]", (void)(&numbers[say("p")])[say("i")]);
  SHOW("i + p", static char b[9]; (void)(say("i") + (say("p") + b)));
}

// ---- when a variable is read that another operand changes
static int global, *place;
static int bump() { return ++global; }
static int give(int a, int b, int c) { printf("%d %d %d ", a, b, c); return a; }
static int give_ref(int &a, int b) { printf("%d %d ", a, b); return 0; }
struct Holder { int h; int m(int a, int b, int c) { return give(a, b, c); } int up() { return ++h; } };
static int move_place(const char *s) { say(s); place = numbers + 2; return 9; }
struct Pair2 { int a, b; };
struct Alias { int &a; };
static void variables() {
  SHOW("f(x, x = 5, 0)", int x = 1; give(x, x = 5, 0));
  SHOW("f(x = 5, x, 0)", int x = 1; give(x = 5, x, 0));
  SHOW("f(x, x++, x)", int x = 1; give(x, x++, x));
  SHOW("f(x + 1, x = 5, x + 1)", int x = 1; give(x + 1, x = 5, x + 1));
  SHOW("f(x = 5, x + 1, x + 2)", int x = 1; give(x = 5, x + 1, x + 2));
  SHOW("f(x, x = 5, *&x)", int x = 1; int *p = &x; give(x, x = 5, *p));
  SHOW("f(*&x, x = 5, x)", int x = 1; int *p = &x; give(*p, x = 5, x));
  SHOW("f(g, bump(), g)", global = 1; give(global, bump(), global));
  SHOW("f(bump(), g, 0)", global = 1; give(bump(), global, 0));
  SHOW("f((long)x, x = 5, (char)x)", int x = 1; give((long)x, x = 5, (char)x));
  SHOW("f(int &x, x = 5)", int x = 1; give_ref(x, x = 5));
  SHOW("o.m(o.h, o.up(), o.h)", Holder o{1}; o.m(o.h, o.up(), o.h));
  SHOW("f(*p, *(p = q), *p)", int a[2] = {3, 4}; int *p = a; give(*p, *(p = a + 1), *p));
  SHOW("f(x > 1 ? 7 : 8, x = 5, ...)", int x = 1; give(x > 1 ? 7 : 8, x = 5, x > 1 ? 7 : 8));
  SHOW("x + (x = 5)", int x = 1; printf("%d ", x + (x = 5)));
  SHOW("(x = 5) + x", int x = 1; printf("%d ", (x = 5) + x));
  SHOW("g + bump()", global = 1; printf("%d ", global + bump()));
  SHOW("g - bump()", global = 1; printf("%d ", global - bump()));
  SHOW("(long)g + bump()", global = 1; printf("%ld ", (long)global + bump()));
  SHOW("(unsigned)g + bump()", global = 1; printf("%u ", (unsigned)global + bump()));
  SHOW("g < bump()", global = 1; printf("%d ", global < bump()));
  SHOW("g & bump()", global = 1; printf("%d ", global & bump()));
  SHOW("reference + bump()", global = 1; int &r = global; printf("%d ", r + bump()));
  SHOW("[x, y] = struct, x + f()", Pair2 p{1, 2}; auto &[x, y] = p; auto f = [&] { x += 5; return 1; }; printf("%d ", x + f()));
  SHOW("[x, y] = pair, x + f()", std::pair<int, int> p(1, 2); auto &[x, y] = p; auto f = [&] { x += 5; return 1; }; printf("%d ", x + f()));
  SHOW("[x, y] = pair, copied, x < f()", std::pair<int, int> p(1, 2); auto [x, y] = p; auto f = [&] { x += 5; return 3; }; printf("%d ", x < f()));
  SHOW("[x, y] = array, x + f()", int p[2] = {1, 2}; auto &[x, y] = p; auto f = [&] { x += 5; return 1; }; printf("%d ", x + f()));
  SHOW("[x] = struct with int &, x + f()", int i = 1; Alias p{i}; auto &[x] = p; auto f = [&] { x += 5; return 1; }; printf("%d ", x + f()));
  SHOW("x[i] = i++", int a[4] = {0}; int i = 1; a[i] = i++; printf("%d %d ", a[1], a[2]));
  SHOW("x[i++] += i", int a[4] = {0}; int i = 1; a[i++] += i; printf("%d %d %d ", a[0], a[1], a[2]));
  SHOW("i = i++ + 1", int i = 1; i = i++ + 1; printf("%d ", i));
  SHOW("int[] {x, x = 5, x}", int x = 1; int a[3] = {x, x = 5, x}; printf("%d %d %d ", a[0], a[1], a[2]));
  SHOW("*p = f(), f moves p", place = numbers; numbers[0] = numbers[2] = 0; *place = move_place("f"); printf("%d %d ", numbers[0], numbers[2]));
  SHOW("*p = f() + 1", place = numbers; numbers[0] = numbers[2] = 0; *place = move_place("f") + 1; printf("%d %d ", numbers[0], numbers[2]));
  SHOW("*p += f()", place = numbers; numbers[0] = numbers[2] = 0; *place += move_place("f"); printf("%d %d ", numbers[0], numbers[2]));
}

// ---- objects that are copied byte by byte
struct Bytes { int a; unsigned c; Bytes(int a, unsigned c) : a(a), c(c) {} Bytes() : a(1), c(2) {} };
struct Point { int x, y; };
static Bytes here[4], there[4], *where = here;
static Point point{1, 2};
static Bytes bytes(const char *s, int v = 0) { say(s); return Bytes(v, 1); }
static Bytes move_where(const char *s) { say(s); where = there; return Bytes(7, 1); }
static Bytes &at(const char *s, int i) { say(s); return here[i]; }
static Bytes change(Bytes &t, int v) { t.a = v; return Bytes(v + 1, 1); }
static int change_number(Bytes &t, int v) { t.a = v; return v + 1; }
static int change_point(int v) { point.x = v; return v; }
static void pair(Bytes a, Bytes b) { printf("%d %d ", a.a, b.a); }
static void left(Bytes a, int b) { printf("%d %d ", a.a, b); }
static void right(int b, Bytes a) { printf("%d %d ", b, a.a); }
static void with_point(Point p, int b) { printf("%d %d ", p.x, b); }
static void copies() {
  SHOW("x[a] = f()", here[say("a")] = bytes("f"));
  SHOW("at() = f()", at("a", 0) = bytes("f"));
  SHOW("at() = at()", at("a", 0) = at("b", 1));
  SHOW("at() = f(c)", at("a", 0) = bytes("f", say("c")));
  SHOW("at() = Bytes(b, c)", at("a", 0) = Bytes(say("b"), say("c")));
  SHOW("at() = c ? f() : g()", at("a", 0) = say("c") ? bytes("f") : bytes("g"));
  SHOW("*p = f(), f moves p", where = here; here[0].a = there[0].a = 0; *where = move_where("f"); printf("%d %d ", here[0].a, there[0].a));
  SHOW("p->a = f().a", where = here; here[0].a = there[0].a = 0; where->a = move_where("f").a; printf("%d %d ", here[0].a, there[0].a));
  SHOW("f(t, change(t))", Bytes t(1, 1); pair(t, change(t, 5)));
  SHOW("f(change(t), t)", Bytes t(1, 1); pair(change(t, 5), t));
  SHOW("f(t, change_number(t))", Bytes t(1, 1); left(t, change_number(t, 5)));
  SHOW("f(change_number(t), t)", Bytes t(1, 1); right(change_number(t, 5), t));
  SHOW("f(change(x[0]), x[0])", here[0].a = 1; pair(change(here[0], 5), here[0]));
  SHOW("f(change(t), Bytes(t))", Bytes t(1, 1); pair(change(t, 5), Bytes(t)));
  SHOW("f(t = x, t)", Bytes t(1, 1), x(5, 5); pair(t = x, t));
  SHOW("f(Point{a, b}, c)", with_point(Point{say("a"), say("b")}, say("c")));
  SHOW("p = {a, b}", Point p; p = {say("a"), say("b")});
  SHOW("f(point, change_point())", point.x = 1; with_point(point, change_point(5)));
}

// ---- when temporary objects come and go
struct N {
  int v;
  N(int a) : v(a) { printf("+%d ", v); }
  N(const N &o) : v(o.v) { printf("c%d ", v); }
  N(N &&o) : v(o.v) { printf("m%d ", v); }
  ~N() { printf("-%d ", v); }
  N operator-(const N &) const { return N(9); }
  bool operator<(const N &) const { return true; }
};
static N number(const char *s, int v) { say(s); return N(v); }
static int by_value(N, N) { return say("call"); }
static int by_reference(const N &, const N &) { return say("call"); }
struct W { N a, b; W(int x, int y) : a(say("wa", x)), b(say("wb", y)) {} W(N x, N y, int) : a(x), b(y) {} };
static void temporaries() {
  SHOW("a - b", number("a", 1) - number("b", 2));
  SHOW("a < b", (void)(number("a", 1) < number("b", 2)));
  SHOW("a.operator-(b)", number("a", 1).operator-(number("b", 2)));
  SHOW("f(N, N)", by_value(number("a", 1), number("b", 2)));
  SHOW("f(N, N), converted", by_value(say("a", 1), say("b", 2)));
  SHOW("f(N, N), copied", N x(1); N y(2); by_value(x, y));
  SHOW("f(const N &, const N &)", by_reference(say("a", 1), say("b", 2)));
  SHOW("f(N(f()), N(f()))", by_reference(N(by_reference(1, 2)), N(by_reference(3, 4))));
  SHOW("W(a, b)", W w(say("a", 1), say("b", 2)));
  SHOW("W(N, N, c)", W w(number("a", 1), number("b", 2), say("c")));
  SHOW("new W(N, N, c)", W *w = new W(number("a", 1), number("b", 2), say("c")); delete w);
  SHOW("std::make_unique<W>(N, N, c)", auto w = std::make_unique<W>(number("a", 1), number("b", 2), say("c")));
}

// A call throws in the middle of an expression, and the handler looks at a variable that the same expression changes: what comes before
// the call has happened then, and what comes after it has not.
static int broken(int v) { say("f"); if (v & 1) throw v; return v; }
static int add(int a, int b) { return a * 100 + b; }
static int add(int a, int b, int c) { return a * 10000 + b * 100 + c; }
#define TRY(name, ...) for (int v = 2; v < 4; v++) SHOW(name, int a = 5; int k = 3; try { __VA_ARGS__; } catch (int) { printf("caught "); } printf("a=%d k=%d ", a, k))
static int inside(int a, int v) { try { return add(a++, broken(v)); } catch (...) { return a; } }
static void exceptions() {
  TRY("f(a++, g())", printf("%d ", add(a++, broken(v))));
  TRY("f(g(), a++)", printf("%d ", add(broken(v), a++)));
  TRY("f(a++, g(), k += 2)", printf("%d ", add(a++, broken(v), k += 2)));
  TRY("f(a = 7, g())", printf("%d ", add((a = 7), broken(v))));
  TRY("a = f(++a, g())", a = add(++a, broken(v)));
  TRY("{a++, g(), k++}", int x[3] = {a++, broken(v), k++}; printf("%d ", x[0] + x[1] + x[2]));
  TRY("a++ + g()", printf("%d ", a++ + broken(v)));
  TRY("g() + a++", printf("%d ", broken(v) + a++));
  TRY("x[a++] = g()", int x[8] = {}; x[a++] = broken(v); printf("%d ", x[5]));
  TRY("a += g()", a += broken(v));
  TRY("(a++, g(), k++)", (void)(a++, broken(v), k++));
  TRY("a++ < 9 && g() && k++", printf("%d ", a++ < 9 && broken(v) && k++));
  TRY("a++ ? g() : k", printf("%d ", a++ ? broken(v) : k));
  TRY("in a lambda", auto g = [&](int z) { return add(a++, broken(z)); }; printf("%d ", g(v)));
  TRY("return f(a++, g())", printf("%d ", inside(a, v)));
}

// `*p = f()` where `f` moves `p`. For numbers and classes that are assigned as bytes GCC reads `p` before the call. `std::pair` has an
// assignment of its own, so there the left side is an argument like any other, and it is read after the call.
struct Plain { int a, b; };
struct Holds { int k; std::pair<int, int> p; };
static std::pair<int, int> pairs[4], *atPair;
static Plain plains[4], *atPlain;
static Holds holds[4], *atHolds;
static int ints[4], *atInt, moved;
static int step(int v) { atPair++; atPlain++; atHolds++; atInt++; moved++; return v; }
static std::pair<int, int> a_pair() { step(0); return {7, moved}; }
static Plain a_plain() { step(0); return {6, moved}; }
static Holds a_holder() { step(0); return {5, {8, moved}}; }
static void assigned(const char *what, void (*f)()) {
  for (int i = 0; i < 4; i++) { pairs[i] = {0, 0}; plains[i] = {0, 0}; holds[i] = {0, {0, 0}}; ints[i] = 0; }
  atPair = pairs; atPlain = plains; atHolds = holds; atInt = ints; moved = 0;
  f();
  printf("%-30s ", what);
  for (int i = 0; i < 4; i++) printf(" %d,%d %d,%d %d,%d,%d %d |", pairs[i].first, pairs[i].second, plains[i].a, plains[i].b, holds[i].k, holds[i].p.first, holds[i].p.second, ints[i]);
  printf(" %d\n", moved);
}
#define ASSIGN(...) assigned(#__VA_ARGS__, [] { __VA_ARGS__; })
static void places() {
  ASSIGN(*atPair = a_pair());
  ASSIGN(*atPlain = a_plain());
  ASSIGN(*atHolds = a_holder());
  ASSIGN(*atInt = step(3));
  ASSIGN(*atPair = std::make_pair(step(1), step(2)));
  ASSIGN(*atPair = {step(1), step(2)});
  ASSIGN(*atPlain = {step(1), step(2)});
  ASSIGN(pairs[moved] = a_pair());
  ASSIGN(pairs[moved++] = a_pair());
  ASSIGN(plains[moved] = a_plain());
  ASSIGN(atHolds->p = a_pair());
  ASSIGN(atHolds->p.first = step(9));
  ASSIGN(*atPair = pairs[1] = a_pair());
  // A list is evaluated after the place, and its elements are stored when all of them are known.
  ASSIGN(*atPlain = Plain{step(1), step(2)});
  ASSIGN(*atHolds = {step(1), {step(2), step(3)}});
  ASSIGN(*atHolds = Holds{step(1), a_pair()});
  ASSIGN(plains[moved] = {step(1), 2});
  ASSIGN(plains[moved++] = Plain{step(1), 2});
  ASSIGN(*atPlain = moved ? a_plain() : Plain{step(1), 2});
  ASSIGN(*atPlain = (step(0), a_plain()));
  ASSIGN(*atInt = (step(0), step(3)));
  ASSIGN(ints[moved] = (step(0), step(3)));
  ASSIGN(*atPlain = static_cast<Plain>(a_plain()));
  ASSIGN(int i = 1; plains[0] = {++i, ++i}; plains[1] = {i, ++i}; plains[2] = Plain{i++, i});
  ASSIGN(int i = 1; Plain x = {++i, ++i}; plains[0] = x; plains[1] = {plains[0].b, plains[0].a});
}

int main() {
  calls();
  operators();
  variables();
  copies();
  temporaries();
  exceptions();
  places();
}
