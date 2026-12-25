// Writes random Horn clauses, over whole numbers, texts, sequences, arrays, bit vectors and truth values.
//
//   horn DIRECTORY COUNT [SEED]
//
// It prints the names of the files, one in a line, for compare.cpp:
//
//   horn /tmp/horn 600 1 | compare z3 ORIGINAL PORT -o "rlimit=3000000"
//
// Z3 solves such clauses with Spacer. That is the only part of Z3 that uses its old arithmetic solver without being told to, and
// with texts or sequences in the clauses that solver is asked for the bounds of their lengths (smt/smt_arith_value.cpp).
// Nothing that the proof manager writes comes there. Until 25 December 2026 the port got no answer to these questions, because
// two source files had different numbers for the same class.
//
//   clang++ -std=c++17 -O1 horn.cpp -o horn

#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>
#include <vector>
using std::string;

static uint64_t state;
static int R(int n) { state ^= state << 13; state ^= state >> 7; state ^= state << 17; return int((state * 0x2545F4914F6CDD1Dull >> 33) % uint64_t(n)); }
static bool one(int n) { return R(n) == 0; }
template <class T> static const T &pick(const std::vector<T> &v) { return v[R(int(v.size()))]; }
static string S(int n) { return std::to_string(n); }

struct Clauses {
  std::vector<string> sorts, now;      // of the variables, and their names
  string list, all;                    // `(x0 Int) (x1 String)`, `x0 x1`

  explicit Clauses() {
    static const std::vector<string> any = {"Int", "Int", "String", "String", "(Seq Int)", "(Array Int Int)", "Real", "(_ BitVec 8)", "Bool"};
    for (int i = 2 + R(2); i > 0; i--) sorts.push_back(pick(any));
    if (!one(6)) sorts[0] = "Int";
    if (!one(3)) sorts.back() = pick<string>({"String", "(Seq Int)"});
    for (size_t i = 0; i < sorts.size(); i++) { now.push_back("x" + S(int(i))); list += (i ? " (" : "(") + now[i] + " " + sorts[i] + ")"; all += (i ? " " : "") + now[i]; }
  }
  /// A whole number, mostly one that depends on a variable.
  string number() {
    std::vector<string> v = {S(R(10))};
    for (size_t i = 0; i < sorts.size(); i++) {
      const string &s = sorts[i], &x = now[i];
      if (s == "Int") v.insert(v.end(), 2, x);
      else if (s == "String") v.insert(v.end(), 2, "(str.len " + x + ")");
      else if (s == "(Seq Int)") v.insert(v.end(), 2, "(seq.len " + x + ")");
      else if (s == "(Array Int Int)") v.push_back("(select " + x + " " + S(R(3)) + ")");
      else if (s == "Bool") v.push_back("(ite " + x + " 1 0)");
    }
    return pick(v);
  }
  string condition() {
    string a = number(), b = number();
    switch (R(8)) {
      case 0: return "(< " + a + " " + S(1 + R(9)) + ")";
      case 1: return "(>= " + a + " " + b + ")";
      case 2: return "(not (= " + a + " " + b + "))";
      case 3: return "(= (mod " + a + " " + S(2 + R(2)) + ") " + S(R(2)) + ")";
      case 4: return "(<= (+ " + a + " " + b + ") " + S(3 + R(12)) + ")";
      case 5: return "(= " + a + " (+ " + b + " " + S(R(4)) + "))";
      case 6: return "(or (> " + a + " " + S(R(6)) + ") (< " + b + " " + S(R(6)) + "))";
      default: return "(and (>= " + a + " " + S(R(4)) + ") (<= " + a + " " + S(4 + R(9)) + "))";
    }
  }
  string first(const string &s) {
    if (s == "Int") return S(R(4));
    if (s == "String") return pick<string>({"\"\"", "\"a\"", "\"ab\""});
    if (s == "(Seq Int)") return pick<string>({"(as seq.empty (Seq Int))", "(seq.unit 1)", "(seq.++ (seq.unit 2) (seq.unit 0))"});
    if (s == "(Array Int Int)") return "((as const (Array Int Int)) 0)";
    if (s == "Real") return "0.5";
    if (s == "Bool") return pick<string>({"true", "false"});
    return "#x01";
  }
  string next(size_t i) {
    const string &s = sorts[i], &x = now[i];
    if (one(4)) return x;
    if (s == "Int") return "(+ " + x + " " + (one(3) ? number() : S(1 + R(2))) + ")";
    if (s == "String") return pick<string>({"(str.++ " + x + " \"a\")", "(str.++ \"b\" " + x + ")", "(str.substr " + x + " 0 " + number() + ")", "(str.++ " + x + " (str.at " + x + " 0))"});
    if (s == "(Seq Int)") return pick<string>({"(seq.++ " + x + " (seq.unit " + number() + "))", "(seq.extract " + x + " 1 " + number() + ")"});
    if (s == "(Array Int Int)") return "(store " + x + " " + number() + " " + number() + ")";
    if (s == "Real") return "(+ " + x + " 0.5)";
    if (s == "Bool") return "(not " + x + ")";
    return "(bvadd " + x + " #x03)";
  }
  void write(std::ostream &o) {
    // Two ways to say the same: formulas with `forall`, or rules.
    const bool rules = one(3);
    const int relations = 1 + R(2);
    auto relation = [&](int k, const string &arguments) { return string("(") + "PQ"[k] + " " + arguments + ")"; };
    if (one(2)) o << "(set-option :fp.xform.inline_eager false)\n";
    if (rules && one(2)) o << "(set-option :fp.engine spacer)\n";
    string kinds;
    for (auto &s : sorts) kinds += (kinds.empty() ? "" : " ") + s;
    for (int k = 0; k < relations; k++) o << (rules ? "(declare-rel " : "(declare-fun ") << "PQ"[k] << " (" << kinds << ")" << (rules ? "" : " Bool") << ")\n";
    if (rules) { o << "(declare-rel bad ())\n"; for (size_t i = 0; i < sorts.size(); i++) o << "(declare-var " << now[i] << " " << sorts[i] << ")\n"; }
    auto clause = [&](const string &body, const string &head) {
      if (rules) o << "(rule (=> " << body << " " << head << "))\n"; else o << "(assert (forall (" << list << ") (=> " << body << " " << head << ")))\n";
    };
    string begin = "(and";
    for (size_t i = 0; i < sorts.size(); i++) begin += " (= " + now[i] + " " + first(sorts[i]) + ")";
    clause(begin + ")", relation(0, all));
    for (int k = 1 + R(3); k > 0; k--) {
      const int from = R(relations), to = R(relations);
      const string when = condition();
      string then;
      for (size_t i = 0; i < sorts.size(); i++) then += (i ? " " : "") + next(i);
      clause("(and " + relation(from, all) + " " + when + ")", relation(to, then));
    }
    if (relations > 1) clause("(and " + relation(0, all) + " " + condition() + ")", relation(1, all));
    const string end = one(3) ? "(> " + number() + " " + S(4 + R(17)) + ")" : one(2) ? "(< " + number() + " 0)" : condition();
    clause("(and " + relation(relations - 1, all) + " " + end + ")", rules ? "bad" : "false");
    o << (rules ? "(query bad)\n" : "(check-sat-using horn)\n");
  }
};

int main(int argc, char **argv) {
  if (argc < 3) { std::cerr << "horn DIRECTORY COUNT [SEED]\n"; return 2; }
  const string d = argv[1];
  std::filesystem::create_directories(d);
  const uint64_t seed = argc > 3 ? std::stoull(argv[3]) : 1;
  for (int i = 0; i < std::stoi(argv[2]); i++) {
    state = (seed * 1000003 + uint64_t(i) + 1) * 0x9E3779B97F4A7C15ull | 1;
    for (int k = 0; k < 20; k++) R(2);
    const string f = d + "/" + S(i) + ".smt2";
    std::ofstream o(f);
    Clauses().write(o);
    std::cout << f << "\n";
  }
}
