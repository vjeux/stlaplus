// Prints what the C++ standard library does. The output has to be the same with GCC's library and with the headers in runtime/include,
// and the same again when this file is translated to Blood.
#include <algorithm>
#include <array>
#include <bit>
#include <charconv>
#include <climits>
#include <cmath>
#include <cstring>
#include <deque>
#include <functional>
#include <iomanip>
#include <iostream>
#include <iterator>
#include <limits>
#include <list>
#include <map>
#include <memory>
#include <numeric>
#include <optional>
#include <queue>
#include <set>
#include <span>
#include <sstream>
#include <stack>
#include <stdexcept>
#include <string>
#include <string_view>
#include <tuple>
#include <unordered_map>
#include <unordered_set>
#include <variant>
#include <vector>

static unsigned long seed = 1;
static unsigned rnd(unsigned n) { seed = seed * 6364136223846793005ul + 1442695040888963407ul; return unsigned(seed >> 33) % n; }
static unsigned long mix(unsigned long h, unsigned long x) { return (h ^ x) * 1099511628211ul; }

struct Item { int key, id; };
static long compared;
struct Less { bool operator()(const Item &a, const Item &b) const { ++compared; return a.key < b.key; } };
/// Not an order at all.
struct Odd { bool operator()(const Item &a, const Item &b) const { ++compared; return ((a.key * 7 + b.key * 3) & 4) != 0 && a.key < b.key + 2; } };

static unsigned long digest(const std::vector<Item> &v) { unsigned long h = 14695981039346656037ul; for (const Item &x : v) h = mix(mix(h, x.key), x.id); return h; }
static std::vector<Item> items(unsigned n, unsigned keys) { std::vector<Item> v; for (unsigned i = 0; i < n; ++i) v.push_back(Item{int(rnd(keys)), int(i)}); return v; }

static void sorting() {
  for (unsigned n : {0u, 1u, 2u, 3u, 5u, 15u, 16u, 17u, 18u, 33u, 100u, 1000u, 5000u}) {
    for (unsigned keys : {1u, 2u, 10u, 1000u, 1000000u}) {
      std::vector<Item> v = items(n, keys), w = v;
      compared = 0;
      std::sort(w.begin(), w.end(), Less());
      std::cout << n << ' ' << keys << " sort " << digest(w) << ' ' << compared;
      w = v; compared = 0; std::stable_sort(w.begin(), w.end(), Less());
      std::cout << " stable " << digest(w) << ' ' << compared;
      w = v; compared = 0; if (n) std::partial_sort(w.begin(), w.begin() + n / 3, w.end(), Less());
      std::cout << " partial " << digest(w) << ' ' << compared;
      w = v; compared = 0; if (n) std::nth_element(w.begin(), w.begin() + n / 2, w.end(), Less());
      std::cout << " nth " << digest(w) << ' ' << compared;
      w = v; compared = 0; std::make_heap(w.begin(), w.end(), Less());
      if (n) { std::pop_heap(w.begin(), w.end(), Less()); std::push_heap(w.begin(), w.end(), Less()); }
      std::cout << " heap " << digest(w) << ' ' << compared;
      w = v; w.erase(std::unique(w.begin(), w.end(), [](const Item &a, const Item &b) { return a.key == b.key; }), w.end());
      std::cout << " unique " << digest(w) << ' ' << w.size() << '\n';
    }
  }
  // An order that gets worse: quick sort gives up and uses a heap.
  std::vector<Item> v;
  for (int i = 0; i < 3000; ++i) v.push_back(Item{i % 2 ? i : 3000 - i, i});
  std::sort(v.begin(), v.end(), Less());
  std::cout << digest(v) << '\n';
  for (int k = 0; k < 20; ++k) {
    std::vector<Item> a = items(16, 40), b = a;
    compared = 0;
    std::stable_sort(b.begin(), b.end(), Odd());
    std::cout << "odd " << digest(b) << ' ' << compared << '\n';
  }
  std::vector<std::string> s;
  for (int i = 0; i < 300; ++i) s.push_back("item number " + std::to_string(rnd(50)));
  std::vector<std::string> t = s;
  std::sort(s.begin(), s.end());
  std::stable_sort(t.begin(), t.end(), [](const std::string &a, const std::string &b) { return a.size() < b.size(); });
  for (int i = 0; i < 300; i += 37) std::cout << s[i] << '|' << t[i] << '\n';
}

template <class M> static void show(const M &m) { unsigned long h = 0; for (auto &x : m) h = mix(h, x.first * 31ul + x.second); std::cout << m.size() << ' ' << m.bucket_count() << ' ' << h << '\n'; }
struct Collide { size_t operator()(int x) const { return x % 7; } };
static void hashing() {
  std::unordered_map<unsigned, int> m;
  for (int k = 0; k < 40; ++k) {
    for (int i = 0; i < 60; ++i) { unsigned x = rnd(2000); if (rnd(3)) m[x] += i; else m.erase(x); }
    show(m);
  }
  std::unordered_map<unsigned, int> c = m, d;
  show(c);
  d = m; d.erase(d.begin()); d.insert({5000, 1}); show(d);
  c.clear(); c[3] = 4; show(c);
  c = std::move(d); show(c);
  std::unordered_map<unsigned, int> r;
  r.reserve(100); show(r);
  for (int i = 0; i < 90; ++i) r.emplace(i * 97, i);
  show(r);
  r.rehash(500); show(r);
  for (auto i = r.begin(); i != r.end();) if (i->second % 3 == 0) i = r.erase(i); else ++i;
  show(r);
  std::unordered_map<int, int, Collide> q;
  for (int i = 0; i < 200; ++i) { q.insert({int(rnd(100)), i}); q.erase(rnd(100)); }
  show(q);
  std::unordered_set<std::string> s;
  for (int i = 0; i < 100; ++i) s.insert("s" + std::to_string(i * i));
  for (auto &x : s) std::cout << x << ' ';
  std::cout << '\n';
  std::unordered_set<int> l{5, 3, 9, 1, 100, 22};
  for (int x : l) std::cout << x << ' ';
  std::cout << l.count(9) << l.count(10) << '\n';
  std::unordered_map<std::string, std::pair<int, double>> p;
  p.try_emplace("a", 1, 2.5); p.try_emplace("a", 3, 4.5); p["b"].first = 7; p.insert_or_assign("b", std::make_pair(8, 1.0));
  for (auto &[k, v] : p) std::cout << k << v.first << v.second << ' ';
  try { p.at("zz"); } catch (std::out_of_range &) { std::cout << "out of range\n"; }
  for (size_t n : {0, 1, 3, 7, 8, 15, 16, 17, 100}) std::cout << std::hash<std::string>()(std::string(n, 'x')) << ' ' << std::hash<std::string_view>()(std::string_view("0123456789abcdefghijklmnopqrstuvwxyz", n < 36 ? n : 36)) << '\n';
}

static void trees() {
  std::map<int, std::string> m;
  for (int i = 0; i < 500; ++i) { int x = rnd(300); if (rnd(3)) m[x] = std::to_string(i); else m.erase(x); }
  unsigned long h = 0;
  for (auto &x : m) h = mix(mix(h, x.first), std::hash<std::string>()(x.second));
  std::cout << m.size() << ' ' << h << ' ' << m.begin()->first << ' ' << m.rbegin()->second << ' ' << m.lower_bound(150)->first << ' ' << m.upper_bound(150)->first << '\n';
  std::set<std::pair<int, int>> s;
  for (int i = 0; i < 200; ++i) s.insert({int(rnd(20)), int(rnd(20))});
  std::cout << s.size() << ' ' << s.count({3, 4}) << ' ' << s.begin()->second << '\n';
  std::multiset<int> u{3, 1, 3, 2};
  for (int x : u) std::cout << x;
  std::cout << u.count(3) << '\n';
}

static void strings() {
  std::string s = "hello";
  s += ", world";
  s.insert(5, " there");
  s.replace(0, 1, "J");
  std::cout << s << ' ' << s.size() << ' ' << s.find("world") << ' ' << s.rfind('o') << ' ' << s.find('z') << ' ' << s.substr(3, 4) << ' ' << s.find_first_of("xyzw") << ' ' << s.find_last_of("lo") << ' ' << s.compare("Jello") << '\n';
  s.erase(2, 3);
  std::string t(20, 'a'), u = std::move(t);
  std::cout << s << ' ' << u << ' ' << (u < s) << (s == "Je") << u.capacity() << ' ' << std::string("abc").capacity() << '\n';
  std::string g;
  for (int i = 0; i < 100; ++i) { g.push_back('a' + i % 26); if (i % 9 == 0) std::cout << g.capacity() << ' '; }
  std::cout << std::to_string(-17) << std::to_string(18446744073709551615ul) << std::to_string(1.5) << ' ' << std::stoi("42") + 1 << ' ' << std::stoul("99") << '\n';
  std::string_view v = "a string_view";
  std::cout << v.substr(2, 6) << v.starts_with("a s") << v.ends_with("x") << v.find("view") << '\n';
  std::vector<int> c;
  for (int i = 0; i < 100; ++i) { c.push_back(i); if (i % 7 == 0) std::cout << c.capacity() << ' '; }
  c.insert(c.begin() + 3, {7, 8, 9}); c.erase(c.begin() + 10, c.begin() + 20); c.resize(120, 5);
  std::cout << std::accumulate(c.begin(), c.end(), 0) << ' ' << c.capacity() << '\n';
}

static void streams() {
  std::ostringstream o;
  o << 1 << ' ' << -2 << ' ' << 3u << ' ' << 4l << ' ' << 5ul << ' ' << true << ' ' << 'c' << ' ' << 1.5 << ' ' << 0.1f << ' ' << 1e100 << ' ' << 1.0 / 3 << ' ' << 123456789.0 << ' ' << 100000.0 << ' ' << 1000000.0 << ' ' << 0.0001 << ' ' << 0.00001 << ' ' << -0.0 << ' ' << (unsigned char)'x' << ' ' << (short)-3;
  std::cout << o.str() << '\n';
  std::cout << std::fixed << std::setprecision(2) << 3.14159 << ' ' << 1e10 << ' ' << 2.675 << ' ' << 0.005 << ' ' << 1.005 << std::setprecision(0) << ' ' << 0.5 << ' ' << 1.5 << ' ' << 2.5 << '\n';
  std::cout.unsetf(std::ios::fixed);
  std::cout << std::setprecision(17) << 0.1 << ' ' << 1.0 / 3 << ' ' << 1e23 << ' ' << 5e-324 << ' ' << 1.7976931348623157e308 << std::setprecision(6) << '\n';
  std::cout << std::scientific << 12345.678 << ' ' << 0.0 << '\n';
  std::cout.unsetf(std::ios::scientific);
  std::cout << std::hex << 255 << ' ' << -1 << ' ' << std::dec << 255 << ' ' << std::setw(6) << 42 << '|' << std::left << std::setw(6) << 42 << '|' << std::right << std::setfill('*') << std::setw(8) << "abc" << '|' << std::setfill(' ') << std::setw(3) << "abcdef" << '\n';
  double inf = std::numeric_limits<double>::infinity();
  std::cout << inf << ' ' << -inf << ' ' << std::numeric_limits<double>::max() << ' ' << std::numeric_limits<int>::min() << ' ' << std::numeric_limits<unsigned>::max() << ' ' << std::numeric_limits<long>::digits << '\n';
  std::istringstream i("12 abc -7 3.5 rest of line\nnext");
  int a, b; std::string w, r; double d;
  i >> a >> w >> b >> d; std::getline(i, r);
  std::cout << a << w << b << ' ' << d << r << '|'; std::getline(i, r); std::cout << r << i.eof() << i.fail() << '\n';
  std::stringstream ss; ss << "x" << 5; std::string z; ss >> z; std::cout << z << ss.str() << '\n';
  for (int k = 0; k < 300; ++k) { double x = std::ldexp(double(rnd(1u << 30)) + 1, int(rnd(200)) - 100); std::cout << x << (k % 10 == 9 ? '\n' : ' ') << std::setprecision(int(rnd(20))); }
  std::cout << std::setprecision(6);
}

template <class... T> struct over : T... { using T::operator()...; };
template <class... T> over(T...) -> over<T...>;
struct Shared { static int alive; int n; explicit Shared(int k) : n(k) { ++alive; } ~Shared() { --alive; } };
int Shared::alive = 0;
static void others() {
  std::list<int> l{1, 2, 3, 4, 3};
  l.remove(3); l.push_front(0);
  for (int x : l) std::cout << x;
  std::deque<int> d;
  for (int i = 0; i < 1000; ++i) { d.push_back(i); if (i % 3 == 0) d.pop_front(); if (i % 5 == 0) d.push_front(-i); }
  std::cout << ' ' << d.size() << ' ' << d.front() << ' ' << d[100] << ' ' << d.back();
  std::queue<int> q; q.push(1); q.push(2); q.pop(); std::cout << ' ' << q.front();
  std::priority_queue<int> pq; for (int i = 0; i < 50; ++i) pq.push(rnd(100)); unsigned last = 0; while (!pq.empty()) { last = last * 3 + pq.top(); pq.pop(); } std::cout << ' ' << last;
  std::stack<int> st; st.push(4); st.push(5); std::cout << ' ' << st.top() << '\n';
  std::optional<std::string> o; std::cout << o.has_value() << o.value_or("none"); o = "some"; std::cout << *o << (o == std::optional<std::string>("some")); o.reset(); std::cout << (o == std::nullopt) << '\n';
  std::variant<int, std::string, double> v = 5;
  for (int i = 0; i < 3; ++i) { std::visit(over{[](int x) { std::cout << "int " << x; }, [](const std::string &x) { std::cout << "string " << x; }, [](double x) { std::cout << "double " << x; }}, v); std::cout << v.index() << std::holds_alternative<int>(v) << ' '; if (i) v = 2.5; else v = std::string("s"); }
  std::cout << (std::get_if<int>(&v) == nullptr) << '\n';
  std::array<int, 5> a{5, 4, 3, 2, 1}; std::sort(a.begin(), a.end()); std::span<int> sp(a); std::cout << sp[0] << sp.subspan(2).size() << a.back() << '\n';
  { std::shared_ptr<Shared> x = std::make_shared<Shared>(3), y = x; std::unique_ptr<Shared> z = std::make_unique<Shared>(4); std::cout << Shared::alive << x.use_count() << y->n << z->n; } std::cout << Shared::alive << '\n';
  std::function<int(int)> f; std::cout << bool(f); f = [&](int x) { return x + int(l.size()); }; std::cout << f(3); std::string big = "captured"; std::function<std::string(int)> g = [big](int n) { return big + std::to_string(n); }; auto h = g; g = nullptr; std::cout << h(1) << bool(g) << '\n';
  std::cout << std::gcd(12, 18) << std::lcm(4, 6) << ' ' << std::bit_width(1000u) << std::countr_zero(8u) << std::popcount(255u) << std::has_single_bit(64u) << ' ' << std::rotl(1u, 31) << '\n';
  int n = 0; auto [p, ec] = std::from_chars("123x", "123x" + 4, n); std::cout << n << *p << (ec == std::errc()) << '\n';
  auto t = std::make_tuple(1, std::string("two"), 3.0); auto [t1, t2, t3] = t; std::cout << t1 << t2 << t3 << (t < std::make_tuple(1, std::string("two"), 3.5)) << '\n';
  std::vector<bool> bits(100); bits[3] = true; bits.push_back(true); unsigned c = 0; for (bool x : bits) c = c * 2 + x; std::cout << bits.size() << bits[3] << bits[4] << c << '\n';
  std::vector<int> x{3, 1, 2}; std::reverse(x.begin(), x.end()); std::rotate(x.begin(), x.begin() + 1, x.end()); for (int i : x) std::cout << i; std::iota(x.begin(), x.end(), 7); for (int i : x) std::cout << i; std::cout << std::binary_search(x.begin(), x.end(), 8) << *std::max_element(x.begin(), x.end()) << std::max({4, 9, 2}) << '\n';
}

int main() {
  sorting();
  hashing();
  trees();
  strings();
  streams();
  others();
  return 0;
}
