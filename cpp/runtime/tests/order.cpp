// Prints in which order the library makes, moves and destroys objects: programs that number their objects depend on it.
#include <stdio.h>
#include <algorithm>
#include <array>
#include <deque>
#include <functional>
#include <initializer_list>
#include <list>
#include <map>
#include <memory>
#include <optional>
#include <set>
#include <string>
#include <tuple>
#include <unordered_map>
#include <unordered_set>
#include <utility>
#include <variant>
#include <vector>

static int next = 0;
template <bool N> struct T {
  int v, id;
  T(int v = 0) : v(v), id(next++) { printf("+%d ", v); }
  T(const T &o) : v(o.v), id(next++) { printf("c%d ", v); }
  T(T &&o) noexcept(N) : v(o.v), id(next++) { o.v = -o.v; printf("m%d ", v); }
  T &operator=(const T &o) { v = o.v; printf("=%d ", v); return *this; }
  T &operator=(T &&o) noexcept(N) { v = o.v; o.v = -o.v; printf(">%d ", v); return *this; }
  ~T() { printf("-%d ", v); }
  bool operator<(const T &o) const { return v < o.v; }
  bool operator==(const T &o) const { return v == o.v; }
};
struct Hash { template <bool N> size_t operator()(const T<N> &t) const { return t.v; } };
static void title(const char *s) { printf("\n%s: ", s); }

template <bool N, class V> static void sequence(const char *name) {
  title(name);
  {
    V v; for (int i = 1; i <= 5; i++) v.emplace_back(i);
    title("push_back"); { T<N> t(6); v.push_back(t); v.push_back(std::move(t)); }
    title("insert one"); { T<N> t(7); v.insert(v.begin() + 2, t); v.insert(v.begin() + 1, T<N>(8)); v.insert(v.end(), T<N>(9)); v.emplace(v.begin() + 3, 10); }
    title("erase one"); v.erase(v.begin() + 1);
    title("erase some"); v.erase(v.begin() + 1, v.begin() + 3);
    title("resize"); v.resize(v.size() + 3); v.resize(v.size() - 4); v.resize(v.size() + 2, T<N>(11));
    title("copy"); V w(v); title("assign"); w.pop_back(); v = w; w.clear();
    title("assign to longer"); { V x; x.emplace_back(20); x = v; v = x; x = std::move(v); v = x; }
    title("insert many"); { T<N> a[3] = {21, 22, 23}; v.insert(v.begin() + 1, a, a + 3); v.insert(v.begin() + 2, 2, a[1]); }
    title("assign n"); w.assign(3, T<N>(12)); w.assign(v.begin(), v.begin() + 2);
    title("list"); { V l{T<N>(31), T<N>(32), T<N>(33)}; l = {T<N>(34), T<N>(35)}; }
    title("algorithms"); std::reverse(v.begin(), v.end()); std::rotate(v.begin(), v.begin() + 2, v.end()); 
    v.erase(std::remove_if(v.begin(), v.end(), [](const T<N> &t) { return t.v % 2 == 0; }), v.end());
    title("sort"); for (int i = 0; i < 20; i++) v.emplace_back(i * 7 % 20); std::sort(v.begin(), v.end());
    title("stable_sort"); std::stable_sort(v.begin(), v.end(), [](const T<N> &a, const T<N> &b) { return a.v % 5 < b.v % 5; });
    title("unique"); std::sort(v.begin(), v.end()); v.erase(std::unique(v.begin(), v.end()), v.end());
    title("heap"); std::make_heap(v.begin(), v.end()); std::pop_heap(v.begin(), v.end()); v.pop_back(); v.emplace_back(40); std::push_heap(v.begin(), v.end()); std::sort_heap(v.begin(), v.end());
    title("swap"); w.clear(); w.emplace_back(50); std::swap(v, w); std::swap(w[0], w[1]);
    title("end");
  }
}

int main() {
  sequence<true, std::vector<T<true>>>("vector, moves without exceptions");
  sequence<false, std::vector<T<false>>>("vector, moves may throw");
  sequence<true, std::deque<T<true>>>("deque");
  typedef T<true> X;
  title("list"); { std::list<X> l; for (int i = 1; i < 5; i++) l.emplace_back(i); l.emplace_front(0); l.push_back(X(9)); l.erase(l.begin()); l.remove(X(3)); auto k = l; k = l; l.sort(); l.splice(l.begin(), k); l.reverse(); title("end"); }
  title("array"); { std::array<X, 3> a{X(1), X(2), X(3)}; auto b = a; b = a; title("end"); }
  title("pair"); { std::pair<X, X> p(1, 2), q(X(3), X(4)); p = q; q = std::move(p); auto r = std::make_pair(X(5), X(6)); std::swap(p, r); title("end"); }
  title("tuple"); { std::tuple<X, X, X> t(1, 2, 3), u = t; u = t; u = std::move(t); auto v = std::make_tuple(X(4), X(5)); auto w = std::tuple_cat(v, std::make_tuple(X(6))); title("end"); }
  title("optional"); { std::optional<X> o, p; o = X(1); p = o; p = X(2); o.emplace(3); o.reset(); o = std::move(p); p = std::nullopt; std::swap(o, p); title("end"); }
  title("variant"); { std::variant<int, X, std::string> v; v = X(1); auto w = v; v = std::string("s"); w = v; v.emplace<1>(2); v = 3; title("end"); }
  title("map"); { std::map<int, X> m; for (int i = 0; i < 12; i++) m.emplace(i * 5 % 12, i); m[3] = X(50); m[70]; m.insert({4, X(60)}); m.insert({80, X(61)}); m.insert_or_assign(80, X(62)); m.try_emplace(80, 63); m.erase(7); m.erase(m.begin(), m.find(3)); title("copy"); auto n = m; title("assign"); n.erase(4); n = m; title("clear"); m.clear(); m = std::move(n); title("end"); }
  title("set"); { std::set<X> s{X(3), X(1), X(2)}; s.insert(X(5)); s.insert(X(2)); s.emplace(4); s.emplace(4); std::set<X> t(s.begin(), s.end()); auto it = t.find(X(3)); t.erase(it); t.erase(X(9)); s = t; title("end"); }
  title("multimap"); { std::multimap<int, X> m; for (int i = 0; i < 6; i++) m.emplace(i % 2, i); m.erase(1); title("end"); }
  title("unordered_map"); { std::unordered_map<int, X> m; for (int i = 0; i < 20; i++) m.emplace(i * 5 % 23, i); m[3] = X(50); m[70]; m.insert({4, X(60)}); m.insert({80, X(61)}); m.erase(7); m.erase(m.begin()); title("copy"); auto n = m; title("assign"); n = m; title("clear"); m.clear(); m = std::move(n); title("end"); }
  title("unordered_set"); { std::unordered_set<X, Hash> s{X(3), X(1), X(2)}; s.insert(X(5)); s.insert(X(2)); s.emplace(4); s.emplace(4); std::unordered_set<X, Hash> t(s.begin(), s.end()); t.erase(X(3)); s = t; title("end"); }
  title("unordered_multimap"); { std::unordered_multimap<int, X> m; for (int i = 0; i < 6; i++) m.emplace(i % 2, i); m.erase(1); title("end"); }
  title("shared_ptr"); { auto p = std::make_shared<X>(1); auto q = p; p = std::make_shared<X>(2); q.reset(); std::shared_ptr<X> r(new X(3)); r = p; p = nullptr; title("end"); }
  title("unique_ptr"); { std::unique_ptr<X> p(new X(1)), q; q = std::move(p); q.reset(new X(2)); p = std::make_unique<X>(3); std::unique_ptr<X[]> a(new X[3]); title("end"); }
  title("function"); { X x(1); std::function<int(int)> f = [x](int k) { return k + x.v; }, g = f; g = [x, y = X(2)](int k) { return k * x.v; }; f = std::move(g); printf("%d ", f(3)); f = nullptr; title("end"); }
  title("nested"); { std::vector<std::pair<X, std::vector<X>>> v; for (int i = 0; i < 4; i++) { v.push_back({X(i), {}}); v.back().second.push_back(X(10 + i)); } v.erase(v.begin() + 1); std::sort(v.begin(), v.end(), [](auto &a, auto &b) { return b.first < a.first; }); title("end"); }
  printf("\n%d objects\n", next);
}
