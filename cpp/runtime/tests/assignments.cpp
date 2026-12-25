// Prints when an assignment takes the place on its left and the variables on its right: the output has to be the same when this file is translated to Blood.
// It is the one of GCC with optimization, `g++ -O1` to `-O3`. Without optimization the last part prints something else, and Clang has another order in many places.
// Not here: `p[i] = f()` for a class of up to 16 bytes and `std::move(a[i]) = f()`, when `f` changes `p` or `i`. There GCC's order depends on the optimization and on
// what stands around it.
#include <initializer_list>
#include <memory>
#include <new>
#include <optional>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <string>
#include <tuple>
#include <type_traits>
#include <utility>
#include <vector>

// Assignments to a place that the right side moves: aggregates, classes with constructors, large ones, lists in lists.
namespace to_moving_places {
struct A { int a, b; };                                       // an aggregate
struct C { int a, b; C() : a(0), b(0) {} C(int x, int y) : a(x), b(y) {} C(int x) : a(x), b(x) {} };   // constructors, assigned as bytes
struct Big { int v[6]; };                                      // stays in memory
struct BigC { int v[6]; BigC() { for (int &x : v) x = 0; } BigC(int x, int y) { for (int i = 0; i < 6; i++) v[i] = x + i * y; } };
struct In { int k; A in; };
struct One { int v; };
struct Conv { int x; operator A() const; operator C() const { return C(x, x); } };
struct Own { int v[6]; Own &operator=(const Own &o) { for (int i = 0; i < 6; i++) v[i] = o.v[i]; return *this; } };
union U { int i; float f; };
static A as[4], *pa; static C cs[4], *pc; static Big bs[4], *pb; static BigC bcs[4], *pbc; static In is[4], *pi; static One os[4], *po; static Own ws[4], *pw; static U us[4], *pu; static int n;
static void clear() { for (int i = 0; i < 4; i++) { as[i] = A(); cs[i] = C(); bs[i] = Big(); bcs[i] = BigC(); is[i] = In(); os[i] = One(); ws[i] = Own(); us[i].i = 0; } pa = as; pc = cs; pb = bs; pbc = bcs; pi = is; po = os; pw = ws; pu = us; n = 0; }
static int s(int v) { pa++; pc++; pb++; pbc++; pi++; po++; pw++; pu++; n++; return v; }
Conv::operator A() const { s(0); return A{x, x}; }
static A fa() { s(0); return A{3, 4}; } static C fc() { s(0); return C(3, 4); } static Big fb() { s(0); Big b = {}; b.v[0] = 5; return b; } static BigC fbc() { s(0); return BigC(5, 1); }
static One fo() { s(0); return One{6}; } static Own fw() { s(0); Own w; for (int &x : w.v) x = 7; return w; }
static A keep = {8, 9}; static const A &ra() { s(0); return keep; } static A &&xa() { s(0); return std::move(keep); }
static Conv conv() { s(0); return Conv{2}; }
template <class T> static T same(T t) { return t; }
static void show(const char *w) { printf("%-44s", w); for (int i = 0; i < 4; i++) printf(" %d%d %d%d %d%d %d%d %d%d%d %d %d%d %d |", as[i].a, as[i].b, cs[i].a, cs[i].b, bs[i].v[0], bs[i].v[1], bcs[i].v[0], bcs[i].v[1], is[i].k, is[i].in.a, is[i].in.b, os[i].v, ws[i].v[0], ws[i].v[1], us[i].i); printf(" %d\n", n); }
#define T(...) { clear(); __VA_ARGS__; show(#__VA_ARGS__); }
static void all() {
  T(*pa = fa()) T(*pa = {s(1), s(2)}) T(*pa = A{s(1), s(2)}) T(*pa = A{s(1)}) T(*pa = {}) T(*pa = A{s(1), 2}) T(*pa = {1, 2}) T(*pa = same(fa())) T(*pa = same(A{s(1), 2}))
  T(*pa = (s(0), fa())) T(*pa = (s(0), A{1, 2})) T(*pa = (s(0), keep)) T(*pa = n ? fa() : A{s(1), 2}) T(*pa = s(1) ? keep : as[2]) T(*pa = s(1) ? A{1, 2} : A{3, 4}) T(*pa = s(1) ? fa() : keep)
  T(*pa = ra()) T(*pa = xa()) T(*pa = std::move(fa())) T(*pa = static_cast<A>(fa())) T(*pa = static_cast<A &&>(fa())) T(*pa = A(fa())) T(*pa = conv()) T(*pa = Conv{s(3)}) T(*pa = (A)conv()) T(*pa = as[s(2)]) T(*pa = *(s(0), pa))
  T(*pa = [&] { s(0); return A{5, 5}; }()) T(*pa = as[1] = fa()) T(*pa = as[1] = {s(1), s(2)}) T(*pa = fa(), s(1)) T(pa->a = fa().b) T(pa[n] = {s(1), 1}) T(pa[n++] = {s(1), 1}) T(*pa++ = fa()) T(*++pa = {s(1), 1})
  T(as[n] = {s(1), s(2)}) T(as[n] = A{s(1), s(2)}) T(as[n++] = A{s(1), s(2)}) T(as[s(1)] = A{s(1), s(2)}) T(as[s(1)] = fa()) T(as[s(1)] = keep)
  T(*pc = fc()) T(*pc = C(s(1), s(2))) T(*pc = {s(1), s(2)}) T(*pc = C{s(1), s(2)}) T(*pc = C(s(1))) T(*pc = s(1)) T(*pc = C()) T(*pc = (s(0), C(1, 2))) T(*pc = n ? C(1, 2) : C(s(3), 4)) T(*pc = conv()) T(*pc = Conv{s(3)}) T(*pc = same(C(s(1), 2))) T(*pc = std::move(C(s(1), 2)))
  T(cs[n] = C(s(1), s(2))) T(cs[n++] = C(s(1), s(2))) T(cs[n] = {s(1), s(2)}) T(cs[s(1)] = C(s(1), 2))
  T(*pb = fb()) T(*pb = {s(1), s(2)}) T(*pb = Big{s(1), s(2)}) T(*pb = {{s(1), s(2)}}) T(*pb = n ? fb() : Big{s(1)}) T(*pb = (s(0), fb())) T(*pb = (s(0), Big{1})) T(*pb = bs[s(1)]) T(bs[n] = Big{s(1), s(2)}) T(bs[n++] = Big{s(1), 1}) T(bs[n] = fb()) T(*pb = {}) T(*pb = Big())
  T(*pbc = fbc()) T(*pbc = BigC(s(1), s(2))) T(*pbc = {s(1), s(2)}) T(*pbc = BigC()) T(*pbc = (s(0), BigC(1, 2))) T(*pbc = n ? BigC(1, 2) : BigC(s(3), 4)) T(bcs[n] = BigC(s(1), 1)) T(bcs[n++] = BigC(s(1), 1)) T(*pbc = std::move(BigC(s(1), 1))) T(*pbc = same(BigC(s(1), 1)))
  T(pi->in = fa()) T(pi->in = {s(1), s(2)}) T(*pi = {s(1), {s(2), s(3)}}) T(*pi = In{s(1), fa()}) T(*pi = {s(1), A{s(2), 3}}) T(pi->in = A{pi->k, s(1)}) T(is[n].in = {s(1), 2}) T(pi->in.a = s(4))
  T(*po = fo()) T(*po = {s(1)}) T(*po = One{s(1)}) T(*po = One{fo().v}) T(os[n] = {s(1)}) T(*pw = fw()) T(*pw = Own{{s(1), s(2)}}) T(*pw = {{s(1), s(2)}}) T(ws[n] = fw()) T(*pu = {s(1)}) T(*pu = U{s(1)})
  { A l[4] = {}; A *p = l; p[0] = {1, 2}; *p = {p->b, p->a}; printf("%d %d\n", l[0].a, l[0].b); *p = A{p->b, p->a}; printf("%d %d\n", l[0].a, l[0].b); *p = {(p++, 5), 6}; *p = A{(p++, 7), 8}; *p = (p++, A{9, 9}); for (auto &x : l) printf("%d%d ", x.a, x.b); printf("\n"); }
  { C l[4]; C *p = l; *p = C(1, 2); *p = C(p->b, p->a); *p = {p->b, p->a}; *p = C((p++, 5), 6); *p = {(p++, 7), 8}; for (auto &x : l) printf("%d%d ", x.a, x.b); printf("\n"); }
  { Big l[4] = {}; Big *p = l; *p = {1, 2, 3}; *p = {p->v[2], p->v[1], p->v[0]}; *p = Big{p->v[2], p->v[1], p->v[0]}; *p = Big{(p++, 5), 6}; *p = {(p++, 7), 8}; for (auto &x : l) printf("%d%d%d ", x.v[0], x.v[1], x.v[2]); printf("\n"); }
  { int i = 0; A l[4] = {}; l[i] = {++i, ++i}; l[i] = A{++i, i}; for (auto &x : l) printf("%d%d ", x.a, x.b); printf("%d\n", i); i = 0; C m[4]; m[i] = C(++i, 1); m[i] = {++i, 2}; for (auto &x : m) printf("%d%d ", x.a, x.b); printf("%d\n", i); i = 0; Big b[4] = {}; b[i] = {++i, 1}; b[i] = Big{++i, 2}; for (auto &x : b) printf("%d%d ", x.v[0], x.v[1]); printf("%d\n", i); }
}
#undef T
}  // namespace to_moving_places

// In which order the elements of a list are evaluated, and when GCC reads a variable in it.
namespace from_lists {
struct A { int a, b; }; struct A3 { int a, b, c; }; struct Big { int v[6]; }; struct In { int k; A in; int z; }; struct D { long l; int i; char c; }; struct C { int a, b; C(int x, int y) : a(x), b(y) {} };
struct Ref { int &r; int v; }; struct Bits { int a : 5, b : 5; int c; }; struct Base { int q; }; struct Der : Base { int w; }; struct Def { int a = 1; int b = 2; };
static int g; static int s(int v) { g++; return v + g; }
static void show(const char *w, int a, int b, int c = 0, int i = 0) { printf("%-46s %d %d %d i=%d g=%d\n", w, a, b, c, i, g); g = 0; }
static void byval(const char *w, A x, int i) { show(w, x.a, x.b, 0, i); } static void bybig(const char *w, Big x, int i) { show(w, x.v[0], x.v[1], x.v[2], i); }
static void list(const char *w, std::initializer_list<int> l, int i) { int r[3] = {0, 0, 0}, k = 0; for (int x : l) if (k < 3) r[k++] = x; show(w, r[0], r[1], r[2], i); }
static A ret(int i) { return {++i, ++i}; } static A ret2(int i) { return A{i, ++i}; } static A3 ret3(int i) { return {i, i++, i}; } static Big ret4(int i) { return {{i, ++i, i++}}; }
#define V(T, ...) { int i = 1; T x = __VA_ARGS__; show(#T " x = " #__VA_ARGS__, x.a, x.b, 0, i); }
#define W(T, ...) { int i = 1; T x = __VA_ARGS__; show(#T " x = " #__VA_ARGS__, x.a, x.b, x.c, i); }
#define B(...) { int i = 1; Big x = __VA_ARGS__; show("Big x = " #__VA_ARGS__, x.v[0], x.v[1], x.v[2], i); }
#define L(...) { int i = 1; int x[3] = __VA_ARGS__; show("int x[3] = " #__VA_ARGS__, x[0], x[1], x[2], i); }
#define N(...) { int i = 1; A x = {0, 0}; x = __VA_ARGS__; show("x = " #__VA_ARGS__, x.a, x.b, 0, i); }
static void all() {
  V(A, {++i, ++i}) V(A, {i, ++i}) V(A, {++i, i}) V(A, {i++, i}) V(A, {i, i++}) V(A, {i++, i++}) V(A, {i += 2, i += 3}) V(A, {i, i = 7}) V(A, {i = 5, i = 7}) V(A, {i + 1, ++i}) V(A, {-i, ++i}) V(A, {(i++, i), ++i}) V(A, {i, s(i++)}) V(A, {s(i++), i}) V(A, {++i, s(++i)}) V(A, {i ? i : 0, ++i})
  V(A, A{++i, ++i}) V(A, A{i, ++i}) V(A, A{i++, i}) V(C, {++i, ++i}) V(C, {i, ++i}) V(C, C{i, ++i}) V(C, C{++i, i}) V(Def, {i, ++i}) V(Def, {.b = ++i})
  W(A3, {i, ++i, i}) W(A3, {i, i++, i}) W(A3, {++i, i++, ++i}) W(A3, {i, i, ++i}) W(A3, {i = 3, i, i = 4}) W(Bits, {i, ++i, i++}) W(Bits, {++i, i, ++i})
  B({{i, ++i, i}}) B({{++i, ++i, ++i}}) B({{i, i++, i}}) B({i, ++i}) B({{i++, i, ++i}}) B(Big{{i, ++i, i}})
  L({i, ++i, i}) L({++i, ++i, ++i}) L({i, i++, i}) L({i++, i, ++i}) L({i, s(i++), i}) L({i = 4, i, i = 6})
  N({++i, ++i}) N({i, ++i}) N({i++, i}) N(A{++i, ++i}) N(A{i, ++i}) N({x.b = 4, x.a = 5}) N({x.b, x.a}) N({x.b = 4, x.b}) N({x.a + 1, x.a = 9})
  { int i = 1; byval("f(A{++i, ++i})", A{++i, ++i}, 0); } { int i = 1; byval("f({i, ++i})", {i, ++i}, 0); } { int i = 1; byval("f({i, ++i}, i)", {i, ++i}, i); } { int i = 1; byval("f({i++, i}, i++)", {i++, i}, i++); } { int i = 1; bybig("f(Big{i, ++i, i}, i)", Big{i, ++i, i}, i); }
  { int i = 1; list("{++i, ++i, i}", {++i, ++i, i}, 0); } { int i = 1; list("{i, ++i, i++}", {i, ++i, i++}, 0); } { int i = 1; list("{i, i++}", {i, i++}, i); } { int i = 1; std::vector<int> v = {i, ++i, i}; show("vector = {i, ++i, i}", v[0], v[1], v[2], i); } { int i = 1; std::vector<int> v{++i, ++i}; show("vector{++i, ++i}", v[0], v[1], 0, i); }
  { A x = ret(1); show("return {++i, ++i}", x.a, x.b); x = ret2(1); show("return A{i, ++i}", x.a, x.b); A3 y = ret3(1); show("return {i, i++, i}", y.a, y.b, y.c); Big b = ret4(1); show("return {{i, ++i, i++}}", b.v[0], b.v[1], b.v[2]); }
  { int i = 1; A *p = new A{++i, ++i}; show("new A{++i, ++i}", p->a, p->b, 0, i); delete p; i = 1; p = new A{i, ++i}; show("new A{i, ++i}", p->a, p->b, 0, i); delete p; int *q = new int[3]{i, ++i, i}; show("new int[3]{i, ++i, i}", q[0], q[1], q[2], i); delete[] q; }
  { int i = 1; In x = {i, {++i, i++}, i}; show("In x = {i, {++i, i++}, i}", x.k * 10 + x.in.a, x.in.b, x.z, i); i = 1; x = {++i, {++i, i}, ++i}; show("x = {++i, {++i, i}, ++i}", x.k * 10 + x.in.a, x.in.b, x.z, i); i = 1; x = In{i, A{i, ++i}, i}; show("x = In{i, A{i, ++i}, i}", x.k * 10 + x.in.a, x.in.b, x.z, i); }
  { int i = 1; D x = {i, ++i, char(i)}; show("D x = {i, ++i, char(i)}", int(x.l), x.i, x.c, i); i = 1; x = {++i, i, char(++i)}; show("x = {++i, i, char(++i)}", int(x.l), x.i, x.c, i); }
  { int i = 1; Ref x = {i, ++i}; show("Ref x = {i, ++i}", x.r, x.v, 0, i); i = 1; Ref y = {++i, i++}; show("Ref y = {++i, i++}", y.r, y.v, 0, i); } { int i = 1; Der x = {{++i}, ++i}; show("Der x = {{++i}, ++i}", x.q, x.w, 0, i); Der y = {{i}, ++i}; show("Der y = {{i}, ++i}", y.q, y.w, 0, i); }
  { int i = 1; A x[2] = {{i, ++i}, {i++, i}}; show("A x[2] = {{i, ++i}, {i++, i}}", x[0].a * 10 + x[0].b, x[1].a, x[1].b, i); i = 1; int y[2][2] = {{++i, i}, {++i, ++i}}; show("int y[2][2]", y[0][0] * 10 + y[0][1], y[1][0], y[1][1], i); }
  { int i = 1; auto h = [&] { return ++i; }; A x = {i, h()}; show("A x = {i, h()}", x.a, x.b, 0, i); i = 1; A y = {h(), i}; show("A y = {h(), i}", y.a, y.b, 0, i); i = 1; A z = {++i, h()}; show("A z = {++i, h()}", z.a, z.b, 0, i); int w[3] = {i, h(), i}; show("int w[3] = {i, h(), i}", w[0], w[1], w[2], i); }
  { int i = 1; std::pair<int, int> p = {++i, ++i}; show("pair p = {++i, ++i}", p.first, p.second, 0, i); p = {i, ++i}; show("p = {i, ++i}", p.first, p.second, 0, i); std::pair<int, int> q(++i, ++i); show("pair q(++i, ++i)", q.first, q.second, 0, i); q = std::make_pair(i, ++i); show("q = make_pair(i, ++i)", q.first, q.second, 0, i); }
  { static int k = 1; A x = {++k, ++k}; show("static: A x = {++k, ++k}", x.a, x.b, 0, k); int y[3] = {k, ++k, k}; show("static: {k, ++k, k}", y[0], y[1], y[2], k); x = {k, k++}; show("static: x = {k, k++}", x.a, x.b, 0, k); }
  { double d = 1; struct F { double a, b; } x = {d, d += 1}; show("double {d, d += 1}", int(x.a), int(x.b)); x = {++d, ++d}; show("double x = {++d, ++d}", int(x.a), int(x.b)); } { bool t = false; struct T { bool a, b; } x = {t, t = true}; show("bool {t, t = true}", x.a, x.b); } { const char *s = "abc"; struct P { const char *a, *b; } x = {s, ++s}; show("{s, ++s}", *x.a, *x.b); x = {++s, s}; show("x = {++s, s}", *x.a, *x.b); }
}
#undef V
#undef W
#undef B
#undef L
#undef N
}  // namespace from_lists

// Classes with unused bytes at their end: GCC takes the place after the right side when others may use these bytes.
namespace with_free_bytes {
struct Pod { int a; char c; };                                                    // padding at the end, plain data
struct Pad { int a; char c; Pad() : a(0), c(0) {} Pad(int x, int y) : a(x), c(char(y)) {} };   // the same with a constructor: others may use the padding
struct Agg { int a = 0; char c = 0; };                                            // a list, but not plain data for the layout
struct Mem { Pad p; int z; };                                                     // ends without padding
struct Mem2 { int z; Pad p; };                                                    // ends with it
struct Bigp { long v[4]; char c; Bigp() : v{0, 0, 0, 0}, c(0) {} };
struct Inh : Pod { int w; }; struct Emp {}; struct Emp2 { Emp e; int k; };
static Pod po[4], *pp; static Pad pa[4], *qa; static Agg ag[4], *qg; static Mem me[4], *qm; static Mem2 m2[4], *q2; static Bigp bi[4], *qb; static Inh in[4], *qi; static Emp2 em[4], *qe; static int is[4], *pi; static int n;
static void clear() { for (int i = 0; i < 4; i++) { po[i] = Pod(); pa[i] = Pad(); ag[i] = Agg(); me[i].p = Pad(); me[i].z = 0; m2[i].p = Pad(); m2[i].z = 0; bi[i] = Bigp(); in[i] = Inh(); em[i].k = 0; is[i] = 0; } pp = po; qa = pa; qg = ag; qm = me; q2 = m2; qb = bi; qi = in; qe = em; pi = is; n = 0; }
static int s(int v) { pp++; qa++; qg++; qm++; q2++; qb++; qi++; qe++; pi++; n++; return v; }
static Pod f1() { s(0); Pod x; x.a = 1; x.c = 1; return x; } static Pad f2() { s(0); return Pad(2, 2); } static Agg f3() { s(0); Agg x; x.a = 3; return x; } static Mem f4() { s(0); Mem x; x.z = 4; return x; } static Mem2 f5() { s(0); Mem2 x; x.z = 5; return x; }
static Bigp f6() { s(0); Bigp x; x.v[0] = 6; return x; } static Inh f7() { s(0); Inh x; x.a = 7; x.c = 0; x.w = 7; return x; } static Emp2 f8() { s(0); Emp2 x; x.k = 8; return x; } static int fi() { return s(9); }
static void show(const char *w) { printf("%-36s", w); for (int i = 0; i < 4; i++) printf(" %d %d %d %d %d %d %d %d %d |", po[i].a, pa[i].a, ag[i].a, me[i].z, m2[i].z, int(bi[i].v[0]), in[i].w, em[i].k, is[i]); printf(" %d\n", n); }
#define T(...) { clear(); __VA_ARGS__; show(#__VA_ARGS__); }
static void all() {
  printf("%zu %zu %zu %zu %zu %zu %zu %zu\n", sizeof(Pod), sizeof(Pad), sizeof(Agg), sizeof(Mem), sizeof(Mem2), sizeof(Bigp), sizeof(Inh), sizeof(Emp2));
  T(*pp = f1()) T(*qa = f2()) T(*qg = f3()) T(*qm = f4()) T(*q2 = f5()) T(*qb = f6()) T(*qi = f7()) T(*qe = f8()) T(*pi = fi())
  T(*pp = Pod{s(1), 1}) T(*qg = Agg{s(3), 1}) T(*qg = {s(3)}) T(*qa = Pad(s(2), 1)) T(*qi = {{s(7), 1}, 7}) T(*qe = {{}, s(8)})
  T(*pi = (s(0), fi())) T(*pp = (s(0), f1())) T(*qa = (s(0), f2())) T(*pi = (s(0), s(1), 3)) T(*pi = (s(0), n)) T(is[n] = (s(0), fi())) T(is[n++] = (s(0), fi())) T(*pi++ = (s(0), fi())) T(*pi += (s(0), fi())) T(*pp = (s(0), Pod{s(1), 1})) T(*pp = (s(0), s(0), Pod{s(1), 1}))
  T(qa[n] = f2()) T(qa[n++] = f2()) T(pa[n] = f2()) T(pa[n++] = f2()) T(po[n] = f1()) T(po[n++] = f1()) T(qa->a = f2().a) T(*qa = pa[s(1)]) T(*qa = *(s(0), qa)) T(*qa = std::move(f2())) T(*pp = std::move(f1())) T(q2->p = f2()) T(qm->p = f2()) T(m2[n].p = f2()) T(*qa = pa[2] = f2()) T(*pp = po[2] = f1())
}
#undef T
}  // namespace with_free_bytes

// `std::pair` has an assignment of its own.
namespace of_pairs {
typedef std::pair<int, int> P;
struct S { int k; P p; };
struct T { int a, b; };
static P two[4]; static P *at; static S ss[4]; static S *sat; static T tt[4]; static T *tat; static int n = 0;
static void clear() { for (int i = 0; i < 4; i++) { two[i] = P(0, 0); ss[i].k = 0; ss[i].p = P(0, 0); tt[i].a = tt[i].b = 0; } at = two; sat = ss; tat = tt; n = 0; }
static void show(const char *w) { printf("%-28s", w); for (int i = 0; i < 4; i++) printf(" %d,%d %d,%d,%d %d,%d |", two[i].first, two[i].second, ss[i].k, ss[i].p.first, ss[i].p.second, tt[i].a, tt[i].b); printf(" n=%d at=%d\n", n, int(at - two)); clear(); }
static P f() { at++; sat++; tat++; n++; return P(7, n); }
static S g() { at++; sat++; tat++; n++; S s; s.k = 5; s.p = P(8, n); return s; }
static T h() { at++; sat++; tat++; n++; T t; t.a = 6; t.b = n; return t; }
static int num(int v) { at++; sat++; n++; return v; }
static P *here() { printf("[here]"); return at; }
static P make(int a) { printf("[make]"); at++; return P(a, a); }
static const P &ref() { static P r(3, 4); at++; r.first++; return r; }
static void all() {
  clear();
  *at = f(); show("*at = f()");
  *sat = g(); show("*sat = g()");
  *tat = h(); show("*tat = h()");
  *at = P(num(1), num(2)); show("*at = P(num, num)");
  *at = std::make_pair(num(1), num(2)); show("*at = make_pair(num, num)");
  *at = {num(1), num(2)}; show("*at = {num, num}");
  two[n] = f(); show("two[n] = f()");
  two[n++] = f(); show("two[n++] = f()");
  ss[n].p = f(); show("ss[n].p = f()");
  sat->p = f(); show("sat->p = f()");
  *here() = make(3); show("*here() = make(3)");
  *here() = P(num(4), 1); show("*here() = P(num, 1)");
  *at = ref(); show("*at = ref()");
  at->first = num(9); show("at->first = num");
  *at = two[1] = f(); show("*at = two[1] = f()");
  (n ? two[0] : *at) = f(); show("(n ? a : b) = f()");
  { std::vector<P> v(1); auto grow = [&]() { v.push_back(P(1, 1)); v.push_back(P(2, 2)); return P(9, 9); }; v[0] = grow(); printf("%d %d %zu\n", v[0].first, v[0].second, v.size()); }
  { std::vector<P> v(1); auto grow = [&](int x) { v.push_back(P(1, 1)); v.push_back(P(2, 2)); return x; }; v[0] = P(grow(3), 4); v.back() = std::make_pair(5, grow(6)); for (auto &x : v) printf("%d,%d ", x.first, x.second); printf("\n"); }
  { P a(1, 2), b(3, 4); a = b = P(5, 6); std::swap(a, b); std::tie(a.first, b.second) = P(8, 9); a = std::move(b); printf("%d %d %d %d\n", a.first, a.second, b.first, b.second); }
  { std::pair<P, int> x(P(1, 2), 3), y; y = x; x.first = f(); y.first.second = 9; x = y; printf("%d %d %d\n", x.first.first, x.first.second, x.second); }
  { std::optional<P> o; o = P(1, 2); std::optional<P> q = o; o = f(); q = o; printf("%d %d\n", q->first, q->second); }
}
}  // namespace of_pairs

// The right side is a part of the same array, a `?:`, a comma, or another assignment.
namespace of_parts {
struct Wide { int v[6]; }; struct Two { int a, b; }; struct Solo { int v; }; struct Flat3 { int a, b, c; };
static int n;
template <class T> struct Row {
  T x[4], *at = x;
  Row() { memset(static_cast<void *>(x), 0, sizeof x); set(2, 5); }
  void set(int k, int v) { memcpy(static_cast<void *>(&x[k]), &v, 4); }
  int go(int k) { at++; n++; return k; }
  T make(int k) { go(0); T r = T(); memcpy(static_cast<void *>(&r), &k, 4); return r; }
  void out(const char *s) { printf("%-60s", s); for (auto &y : x) { int v; memcpy(&v, &y, 4); printf(" %d", v); } printf(" | %d\n", int(at - x)); }
};
#define A(...) { Row<T> r; T *const x = r.x; (void)x; __VA_ARGS__; r.out(#__VA_ARGS__); }
template <class T> static void each(const char *s, int c) {
  printf("---- %s\n", s);
  A(*r.at = x[r.go(2)]) A(*r.at = c ? x[r.go(2)] : r.make(3)) A(*r.at = c > 5 ? x[r.go(2)] : r.make(3)) A(*r.at = (r.go(1), x[r.go(2)])) A(*r.at = (x[3] = x[r.go(2)])) A(*r.at = (r.go(1), x[3] = x[r.go(2)]))
  A(*r.at = (x[3] = c ? x[r.go(2)] : r.make(2))) A(*r.at = c ? (x[3] = x[r.go(2)]) : r.make(3)) A(*r.at = c ? T(x[r.go(2)]) : r.make(3)) A(*r.at = (x[2] = r.make(4))) A(*r.at = (r.go(1), r.make(4))) A(r.at[1] = r.make(6))
  A(*r.at = r.make(6)) A(r.x[n & 1] = r.make(7)) A(*&*r.at = x[r.go(2)]) A(*r.at = std::move(x[r.go(2)])) A(*r.at = static_cast<T &&>(x[r.go(2)])) A(*r.at = T(r.make(8))) A(T &z = *r.at = x[r.go(2)]; r.set(int(&z - x), 9)) A(*r.at = *(r.go(2) + x))
}
static void all(int c) { each<Wide>("Wide", c); each<Two>("Two", c); each<Solo>("Solo", c); each<Flat3>("Flat3", c); each<std::pair<int, int>>("pair", c); each<int>("int", c); each<long>("long", c); }
#undef A
}  // namespace of_parts

// The compiler knows the condition of a `?:`: GCC forgets the other side before it looks at the order.
namespace with_known_conditions {
struct A { int a, b; }; struct Big { int v[6]; }; struct Pad { int a; char c; Pad() : a(0), c(0) {} Pad(int x, int y) : a(x), c(char(y)) {} }; struct C { int a, b; C() : a(0), b(0) {} C(int x, int y) : a(x), b(y) {} };
static int n; static const int four = 4; static constexpr bool yes = true; static int zero; enum { E = 1 };
template <class T> struct Row {
  T x[6], *at = x;
  Row() { memset(static_cast<void *>(x), 0, sizeof x); }
  T f(int k) { at++; n++; T r = T(); memcpy(static_cast<void *>(&r), &k, 4); return r; }
  int go() { at++; n++; return 1; }
  void out(const char *s) { printf("%-56s", s); for (auto &y : x) { int v; memcpy(&v, &y, 4); printf(" %d", v); } printf(" | %d\n", int(at - x)); }
};
#define P(...) { Row<T> r; T *const x = r.x; (void)x; __VA_ARGS__; r.out(#__VA_ARGS__); }
template <class T, int N> static void each(const char *s) {
  printf("---- %s\n", s); n = 0;
  P(*r.at = (2 <= 5) ? r.f(3) : r.f(4)) P(*(r.at + 1) = (2 <= 5) ? r.f(3) : r.f(4)) P(*r.at = true ? r.f(3) : r.f(4)) P(*r.at = false ? r.f(3) : r.f(4)) P(*r.at = four == 4 ? r.f(3) : r.f(4)) P(*r.at = yes ? r.f(3) : r.f(4)) P(*r.at = N ? r.f(3) : r.f(4))
  P(*r.at = sizeof(T) > 1 ? r.f(3) : r.f(4)) P(*r.at = std::is_same<T, int>::value ? r.f(3) : r.f(4)) P(*r.at = std::is_same_v<T, int> ? r.f(3) : r.f(4)) P(*r.at = E ? r.f(3) : r.f(4)) P(*r.at = !zero ? r.f(3) : r.f(4)) P(*r.at = (true && yes) ? r.f(3) : r.f(4)) P(*r.at = (yes || zero) ? r.f(3) : r.f(4))
  P(*r.at = (zero, true) ? r.f(3) : r.f(4)) P(*r.at = (r.go(), true) ? r.f(3) : r.f(4)) P(*r.at = true ? (r.go(), r.f(3)) : r.f(4)) P(*r.at = (r.go(), true ? r.f(3) : r.f(4))) P(*r.at = true ? (false ? r.f(2) : r.f(3)) : r.f(4)) P(*r.at = true ? std::move(r.f(3)) : r.f(4)) P(*r.at = std::move(true ? r.f(3) : r.f(4)))
  P(*r.at = true ? x[2] = r.f(3) : r.f(4)) P(*r.at = true ? x[r.go()] : r.f(4)) P(*r.at = true ? r.f(3) : x[1]) P(r.at[1] = true ? T(r.f(3)) : r.f(4)) P(*r.at = T(true ? r.f(3) : r.f(4))) P(*r.at = static_cast<T>(true ? r.f(3) : r.f(4))) P(*r.at = true ? static_cast<T>(r.f(3)) : r.f(4))
  P(*(true ? r.at : x) = r.f(3)) P((true ? *r.at : *x) = r.f(3)) P(x[true ? n & 1 : 0] = r.f(3)) P(*(false ? x : r.at) = r.f(3)) P(T *q = r.at; *(yes ? q : r.at) = r.f(3))
}
static void all() { each<int, 1>("int"); each<long, 1>("long"); each<A, 1>("A"); each<Big, 1>("Big"); each<Pad, 1>("Pad"); each<C, 1>("C"); each<std::pair<int, int>, 1>("pair"); 
  int k = 0; int r = (true ? k : 0) + k++; printf("%d %d\n", r, k); k = 0; r = (yes ? k++ : 0) + k; printf("%d %d\n", r, k); int l[4] = {0, 1, 2, 3}; k = 0; l[k] = true ? ++k : 5; printf("%d %d %d\n", l[0], l[1], k); k = 0; l[true ? k : 1] = k++; printf("%d %d %d\n", l[0], l[1], k); }
#undef P
}  // namespace with_known_conditions

// `c ? x : y` everywhere else: classes with destructors, arguments, initializers, references, exceptions.
namespace of_choices {
static int k, n; static bool go_ = true;
static int g(int v) { k++; n++; printf("g%d ", v); return v; }
struct Loud { int v; Loud(int v) : v(v) { printf("+%d ", v); } Loud(const Loud &o) : v(o.v) { printf("c%d ", v); } Loud(Loud &&o) : v(o.v) { printf("m%d ", v); } Loud &operator=(const Loud &o) { v = o.v; printf("=%d ", v); return *this; } ~Loud() { printf("-%d ", v); } };
static Loud make(int v) { g(v); return Loud(v); } static int use(const Loud &a, int b) { printf("use "); return a.v + b; } static int two(int a, int b) { return a * 100 + b; }
static std::string s(int v) { g(v); return std::string(v, 'x'); }
#define T(...) { __VA_ARGS__; printf("| k=%d %s\n", k, #__VA_ARGS__); k = n = 0; }
static void all() {
  T(Loud a = true ? make(1) : make(2)) T(Loud a = go_ ? make(1) : make(2)) T(Loud a(true ? Loud(1) : make(2))) T(Loud a(0); a = true ? make(1) : make(2)) T(Loud a(0); a = go_ ? make(1) : make(2)) T(Loud a(0), b(5); a = true ? b : make(2)) T(Loud a(0), b(5); a = go_ ? b : make(2)) T(Loud a(0), b(5); (go_ ? a : b) = make(3)) T(Loud a(0), b(5); (true ? a : b) = make(3)) T(Loud a(0), b(5); (go_ ? a : b) = go_ ? make(3) : make(4))
  T(use(true ? make(1) : make(2), g(3))) T(use(go_ ? make(1) : make(2), g(3))) T(two(true ? g(1) : g(2), g(3))) T(two(g(3), true ? g(1) : g(2))) T(two(go_ ? k : 0, g(3))) T(two(true ? k : 0, g(3))) T(two(g(3), true ? k : 0)) T(two(g(3), go_ ? k : 0)) T(int r = (true ? make(1) : make(2)).v + g(3); printf("%d ", r)) T(int r = g(3) + (true ? make(1) : make(2)).v; printf("%d ", r))
  T(std::string a = true ? s(2) : s(3); printf("%zu ", a.size())) T(std::string a; a = true ? s(2) : s(3); printf("%zu ", a.size())) T(std::string a; a = go_ ? s(2) : "abc"; printf("%zu ", a.size())) T(std::string a = (true ? s(2) : s(3)) + (true ? s(1) : s(4)); printf("%zu ", a.size())) T(std::string a = "q"; a += true ? s(2) : s(3); printf("%zu ", a.size()))
  T(std::vector<int> v = {true ? g(1) : 0, g(2), k}; printf("%d ", v[2])) T(int a[3] = {k, true ? g(1) : 0, k}; printf("%d %d ", a[0], a[2])) T(if (true ? g(1) : g(0)) printf("yes ")) T(while (true ? n < 2 && g(1) : g(0)) {}) T(switch (true ? g(1) : g(0)) { case 1: printf("one "); }) T(for (int i = 0; true ? i < g(2) : true; i++) printf("%d ", i)) T(true ? (void)g(1) : (void)g(2)) T(go_ ? (void)g(1) : (void)g(2)) T(true ? g(1) : throw 5) T(int r = false ? throw 5 : g(2); printf("%d ", r)) T(try { int r = true ? throw 5 : g(2); printf("%d ", r); } catch (int e) { printf("caught %d ", e); })
  T(auto l = [](int x) { return true ? g(x) : 0; }; l(4)) T(const Loud &r = true ? make(1) : make(2); printf("%d ", r.v)) T(Loud &&r = go_ ? make(1) : make(2); printf("%d ", r.v)) T(int *p = true ? &k : nullptr; *p = g(1)) T(int *p = &n; *(true ? p : &k) = g(3)) T(int x = 5; int &r = true ? x : k; r = g(2); printf("%d ", x)) T(int x = 5; int r = true ? x++ : 0; printf("%d %d ", x, r)) T(int x = 5; int r = (true ? x++ : 0) + x; printf("%d ", r)) T(int x = 5; int r = x + (true ? x++ : 0); printf("%d ", r)) T(int x = 5; int r = (true ? x : 0) + x++; printf("%d ", r)) T(unsigned char c = true ? 300 : 0; printf("%d ", c)) T(double d = true ? 1 : 2.5; printf("%g ", d)) T(long d = true ? 1u : -1; printf("%ld ", d)) T(long d = false ? 1u : -1; printf("%ld ", d))
}
#undef T
}  // namespace of_choices

// The place comes through a reference, a constructor or `new`.
namespace through_references {
struct A { int a, b; }; struct S { A m; S(); };
static A as[6], *pa; static int n; static S *ps;
static A fa() { pa++; n++; ps++; return A{3, 4}; }
inline S::S() : m(fa()) {}
struct V { A *data; int size; A &operator[](int i) { return data[i]; } A &back() { return data[size - 1]; } }; static V v;
static A fv() { v.data++; v.size++; return A{3, 4}; }
static inline void set(A &r) { r = fa(); } static inline void setv(A &r) { r = fv(); }
static inline void put(A *p) { new (p) A(fa()); }
static inline A &same(A &r) { return r; }
struct I { A *p; I(A *p) : p(p) {} A &operator*() const { return *p; } void fill() { *p = fa(); } };
static void show(const char *w) { int k = -1; for (int i = 0; i < 6; i++) if (as[i].a) k = i; printf("%-46s %d\n", w, k); }
#define T(k, ...) static void t##k() { for (auto &x : as) x = A(); pa = as; ps = nullptr; n = 0; v.data = as; v.size = 1; __VA_ARGS__; show(#__VA_ARGS__); }
T(1, set(pa[1])) T(2, set(*pa)) T(3, set(as[n])) T(4, setv(v[1])) T(5, setv(v.back())) T(6, put(pa + 1)) T(7, put(&pa[n])) T(8, new (pa + 1) A(fa())) T(9, new (&v[1]) A(fv())) T(10, A &r = pa[1]; r = fa()) T(11, A *q = pa + 1; *q = fa()) T(12, I(pa + 1).fill()) T(13, same(pa[1]) = fa()) T(14, v[1] = fv()) T(15, v.back() = fv()) T(16, A *const q = v.data; q[1] = fv())
T(17, new (pa + 1) S) T(18, new (&v.data[n + 1]) S)
static void all() { t1(); t2(); t3(); t4(); t5(); t6(); t7(); t8(); t9(); t10(); t11(); t12(); t13(); t14(); t15(); t16(); t17(); t18(); }
#undef T
}  // namespace through_references

// A call on the right throws: a handler in the same function sees what was changed before it.
namespace with_exceptions {
static void show(int id, long v) { printf("%d %ld\n", id, v); }
static int boom(int id, int v) { show(id, v); if (v & 1) throw id; return v; }
static int f(int a, int b) { return a * 100 + b; }
static int f3(int a, int b, int c) { return a * 10000 + b * 100 + c; }
static int one(int a, int v) { try { show(1, f(a++, boom(2, v))); } catch (int e) { show(3, e); } return a; }
static int two(int a, int v) { try { show(4, f(boom(5, v), a++)); } catch (int e) { show(6, e); } return a; }
static int three(int a, int v) { int k = 3; try { show(7, f3(a++, boom(8, v), k += 2)); } catch (int e) { show(9, e + k); } return a + k; }
static int four(int a, int v) { try { show(10, f((a = 7), boom(11, v))); } catch (int e) { show(12, e); } return a; }
static int five(int a, int v) { try { a = f(++a, boom(13, v)); } catch (int e) { show(14, e); } return a; }
static int six(int a, int v) { int s = 0; for (int i = 0; i < 3; i++) { try { s += f(a--, boom(15, v + i)); } catch (int e) { show(16, e + a); } } return s + a; }
static int seven(int a, int v) { try { int x[2] = {a++, boom(17, v)}; show(18, x[0] + x[1]); } catch (int e) { show(19, e); } return a; }
static int eight(int a, int v) { try { show(20, a++ + boom(21, v)); } catch (int e) { show(22, e); } return a; }
static int nine(int a, int v) { int arr[4] = {1, 2, 3, 4}; try { arr[a++ & 3] = boom(23, v); } catch (int e) { show(24, e); } return a * 10 + arr[1]; }
static int ten(int a, int v) { try { return f(a++, boom(25, v)); } catch (...) { return a; } }
static int eleven(int a, int v) { auto g = [&](int z) { return f(a++, boom(26, z)); }; try { show(27, g(v)); } catch (int e) { show(28, e); } return a; }
static void all() { int (*t[])(int, int) = {one, two, three, four, five, six, seven, eight, nine, ten, eleven}; for (int k = 0; k < 11; k++) for (int v = 2; v < 4; v++) show(100 + k, t[k](k + 1, v)); }
}  // namespace with_exceptions

// `std::move`, `std::forward`, `std::as_const` and `std::addressof`: GCC folds them from -O1 on.
namespace through_move {
struct A { int a, b; }; struct Big { int v[6]; }; struct Own { int v; Own(int v = 0) : v(v) {} Own(const Own &) = default; Own &operator=(const Own &o) { v = o.v; return *this; } };
static A as[4], *pa; static int is[4], *pi; static Big bs[4], *pb; static Own ws[4], *pw; static int n; static A keep = {8, 9}; static int ki = 7;
static void clear() { for (int i = 0; i < 4; i++) { as[i] = A(); is[i] = 0; bs[i] = Big(); ws[i].v = 0; } pa = as; pi = is; pb = bs; pw = ws; n = 0; }
static int s(int v) { pa++; pi++; pb++; pw++; n++; return v; }
static A fa() { s(0); return A{3, 4}; } static int fi() { return s(5); } static Big fb() { s(0); return Big{{6}}; } static Own fw() { s(0); return Own(7); }
static A &ra() { s(0); return keep; } static int &ri() { s(0); return ki; }
static int two(int a, int b) { return a * 10 + b; } static int look(const int &a, int b) { return a * 10 + b; } static int take(int &&a, int b) { return a * 10 + b; }
static void show(const char *w) { printf("%-52s", w); for (int i = 0; i < 4; i++) printf(" %d%d %d %d %d |", as[i].a, as[i].b, is[i], bs[i].v[0], ws[i].v); printf(" %d\n", n); }
#define T(...) { clear(); __VA_ARGS__; show(#__VA_ARGS__); }
#define V(...) { clear(); printf("%-52s %d %d\n", #__VA_ARGS__, int(__VA_ARGS__), n); }
static void all() {
  T(*pa = std::move(fa())) T(*pi = std::move(fi())) T(*pb = std::move(fb())) T(*pw = std::move(fw())) T(*pa = std::move(ra())) T(*pi = std::move(ri())) T(*pa = std::forward<A>(fa())) T(*pi = std::forward<int>(fi()))
  T(*pa = std::as_const(ra())) T(*pi = std::as_const(ri())) T(*std::addressof(*pa) = fa()) T(*std::addressof(*pi) = fi()) T(std::move(*pa) = fa()) T(std::forward<A &>(*pa) = fa()) T(std::forward<int &>(*pi) = fi())
  T(*std::addressof(as[n]) = A{s(1), s(2)}) T(*std::move(pa) = fa()) T(*std::move(pi) = fi()) T(*std::move(pi) = n) T(is[std::move(n)] = fi()) T(as[std::move(n)] = fa()) T(is[std::move(n)] += fi()) T(is[n] += std::move(fi()))
  T(*pa = std::move(A{s(1), 2})) T(*pa = std::move(*std::addressof(ra()))) T(*pa = (s(0), std::move(fa()))) T(*pi = (s(0), std::move(fi())))
  T(std::move(pa)->a = fi()) T(*std::addressof(is[n]) = fi()) T(std::addressof(*pa)->a = fi()) T(std::move(pa)[n] = fa()) T(pa[std::move(n)] = fa()) T(std::as_const(pa)->a = fi()) T(as[std::as_const(n)] = fa()) T(std::forward<A &>(as[n]) = fa()) T(*&*pa = fa()) T((*pa) = fa()) T(*(pa) = std::move((fa()))) T(as[std::move(n)].a = fi()) T(*std::forward<A *&>(pa) = fa())
  V(two(std::move(n), s(1))) V(two(s(1), std::move(n))) V(two(n, s(1))) V(two(s(1), n)) V(std::move(n) + s(1)) V(s(1) + std::move(n)) V(n + s(1)) V(s(1) + n) V(look(std::move(n), s(1))) V(take(std::move(n), s(1))) V(std::move(n) * 10 + s(1)) V((n += 1) + std::move(n)) V(std::move(n) - (n += 2))
  V(is[std::move(n)] + s(1)) V(std::move(n) < s(1)) V(std::move(n) == s(1)) V(s(1) - std::move(n)) V(std::forward<int &>(n) + s(1)) V(std::as_const(n) + s(1)) V(*std::addressof(n) + s(1)) V(s(3) + *std::addressof(n)) V((long)std::move(n) + s(1)) V(s(1) ? std::move(n) : 0) V(std::move(n) + std::move(s(1)))
  { int i = 1; int r = std::move(i) + i++; printf("%d %d\n", r, i); } { int i = 1; int r = i++ + std::move(i); printf("%d %d\n", r, i); } { int i = 1; int r = two(std::move(i), i++); printf("%d %d\n", r, i); } { int i = 1; int r = two(i++, std::move(i)); printf("%d %d\n", r, i); } { int i = 1; int r = std::move(i) + (i = 5); printf("%d %d\n", r, i); }
  { int i = 1; i = std::move(i) + i++; printf("%d\n", i); } { int i = 1; i += std::move(i) + i++; printf("%d\n", i); } { int l[3] = {1, 2, 3}; int i = 0; l[std::move(i)] = i++; printf("%d %d %d\n", l[0], l[1], i); } { int l[3] = {1, 2, 3}; int i = 0; l[i++] = std::move(i); printf("%d %d %d\n", l[0], l[1], i); }
}
#undef T
#undef V
}  // namespace through_move

int main(int n, char **) {
  printf("==== to_moving_places\n"); to_moving_places::all();
  printf("==== from_lists\n"); from_lists::all();
  printf("==== with_free_bytes\n"); with_free_bytes::all();
  printf("==== of_pairs\n"); of_pairs::all();
  printf("==== of_parts\n"); of_parts::all(n);
  printf("==== with_known_conditions\n"); with_known_conditions::all();
  printf("==== of_choices\n"); of_choices::all();
  printf("==== through_references\n"); through_references::all();
  printf("==== with_exceptions\n"); with_exceptions::all();
  printf("==== through_move\n"); through_move::all();
}
