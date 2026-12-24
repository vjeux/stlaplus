// Breaks proof obligations, one change in each: a dropped or negated assumption, another number, a flipped comparison,
// swapped arguments, `or` for `and`; for temporal formulas `sometime` for `always`, a dropped `next` and so on. Most of the
// results are no longer unsatisfiable but still look like the originals. A port must never say "unsat" for one of them
// where the original does not: compare.cpp runs both on the results.
//
//   broken z3 DIRECTORY SEED [RLIMIT]     files for Z3, as the proof manager writes them
//   broken ls4 DIRECTORY SEED             formulas for ptl_to_trp, whose output goes to LS4
//
// The names of the files come from the input, one in a line; DIRECTORY gets one changed file for each.
//
//   clang++ -std=c++17 -O1 broken.cpp -o broken

#include <cctype>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <map>
#include <sstream>
#include <string>
#include <vector>
using std::string;

static uint64_t state;
static int R(size_t n) { state ^= state << 13; state ^= state >> 7; state ^= state << 17; return int((state * 0x2545F4914F6CDD1Dull >> 33) % n); }

/// A piece of the text, in brackets or a single word.
struct Node { size_t from, to; std::vector<Node> in; string word; };

static bool space(char c) { return isspace((unsigned char)c); }

/// Reads what stands between two places as a list of words and brackets. `;` starts a comment in files for Z3.
static std::vector<Node> read(const string &s, size_t &i, bool z3) {
  std::vector<Node> r;
  while (i < s.size() && s[i] != ')') {
    if (space(s[i])) { i++; continue; }
    if (z3 && s[i] == ';') { while (i < s.size() && s[i] != '\n') i++; continue; }
    Node n;
    n.from = i;
    if (s[i] == '(') { i++; n.in = read(s, i, z3); i++; }
    else if (z3 && (s[i] == '|' || s[i] == '"')) { char q = s[i++]; while (i < s.size() && s[i] != q) i++; i++; }
    else if (!z3 && string("&|~").find(s[i]) != string::npos) i++;
    else if (!z3 && s[i] == '-') i += 2;
    else while (i < s.size() && !space(s[i]) && s[i] != '(' && s[i] != ')' && (z3 || string("&|~-").find(s[i]) == string::npos)) i++;
    n.to = std::min(i, s.size());
    if (n.in.empty()) n.word = s.substr(n.from, n.to - n.from);
    r.push_back(n);
  }
  return r;
}

static void all(const std::vector<Node> &v, std::vector<const Node *> &out) { for (auto &n : v) { out.push_back(&n); all(n.in, out); } }

int main(int argc, char **argv) {
  if (argc < 4 || (string(argv[1]) != "z3" && string(argv[1]) != "ls4")) { std::cerr << "broken z3|ls4 DIRECTORY SEED [RLIMIT] < NAMES\n"; return 2; }
  bool z3 = string(argv[1]) == "z3";
  string dir = argv[2], name;
  std::filesystem::create_directories(dir);
  std::map<string, int> count;
  for (int k = 0; std::getline(std::cin, name); k++) {
    std::ifstream in(name);
    std::stringstream ss;
    ss << in.rdbuf();
    string s = ss.str(), what;
    state = (std::stoull(argv[3]) * 1000003 + k + 1) * 0x9E3779B97F4A7C15ull | 1;
    for (int j = 0; j < 20; j++) R(2);
    size_t i = 0;
    std::vector<Node> top = read(s, i, z3);
    auto text = [&](const Node &n) { return s.substr(n.from, n.to - n.from); };
    auto put = [&](const Node &n, const string &t, const char *w) { s = s.substr(0, n.from) + t + s.substr(n.to); what = w; };
    int kind = 0;
    for (int tries = 0; what.empty() && tries < 2000; tries++) {
      if (tries % 200 == 0) kind = R(7);      // looks for a place for one kind of change, then for another
      if (z3) {
        // What belongs to the obligation has no name; axioms are named, and so is the goal.
        std::vector<const Node *> facts, axioms, goal;
        for (auto &n : top) if (n.in.size() == 2 && n.in[0].word == "assert") {
          string t = text(n);
          (t.find("|Goal|") != string::npos ? goal : t.find(":named") != string::npos ? axioms : facts).push_back(&n);
        }
        auto &from = R(4) && !facts.empty() ? facts : R(3) && !goal.empty() ? goal : axioms;
        if (from.empty()) continue;
        const Node &a = *from[R(from.size())];
        std::vector<const Node *> v;
        all(a.in[1].in, v);
        if (kind == 0 && &from != &goal) { put(a, "; dropped", "dropped"); break; }
        if (kind == 1 && &from == &facts) { put(a.in[1], "(not " + text(a.in[1]) + ")", "negated"); break; }
        if (v.empty()) continue;
        const Node &n = *v[R(v.size())];
        const string head = n.in.empty() ? "" : n.in[0].word;
        if (kind == 2 && !n.word.empty() && isdigit((unsigned char)n.word[0]) && n.word.find_first_not_of("0123456789") == string::npos) put(n, std::to_string(std::stoll(n.word.substr(0, 15)) + (n.word == "0" || R(2) ? 1 : -1)), "another number");
        else if (kind == 3 && n.in.size() == 3 && (head == "<=" || head == "<" || head == "=" || head.find("Lteq") != string::npos || head.find("Mem") != string::npos)) {
          if (head == "<=") put(n.in[0], "<", "comparison"); else if (head == "<") put(n.in[0], "<=", "comparison"); else if (head == "=") put(n, "(not " + text(n) + ")", "comparison");
          else if (head.find("Lteq") != string::npos) put(n, "(" + head + " " + text(n.in[2]) + " " + text(n.in[1]) + ")", "comparison"); else put(n, "(not " + text(n) + ")", "comparison");
        }
        else if (kind == 4 && (head == "and" || head == "or")) put(n.in[0], head == "and" ? "or" : "and", "and and or");
        else if (kind == 5 && head == "=>" && n.in.size() == 3) put(n, "(=> " + text(n.in[2]) + " " + text(n.in[1]) + ")", "implication");
        else if (kind == 6 && n.in.size() == 3 && head.compare(0, 5, "smt__") == 0) put(n, "(" + head + " " + text(n.in[2]) + " " + text(n.in[1]) + ")", "swapped arguments");
        else if (kind == 4 && head == "and" && n.in.size() > 2) put(n.in[1 + R(n.in.size() - 1)], "true", "dropped part");
      } else {
        std::vector<const Node *> v;
        all(top, v);
        if (v.empty()) break;
        const Node &n = *v[R(v.size())];
        if (n.word == "always") put(n, R(2) ? "sometime" : "", "always");
        else if (n.word == "sometime") put(n, "always", "sometime");
        else if (n.word == "next") put(n, "", "next");
        else if (n.word == "&") put(n, "|", "and and or");
        else if (n.word == "|") put(n, "&", "and and or");
        else if (n.word == "~") put(n, "", "negation");
        else if (!n.word.empty() && n.word != "->" && n.word != "not" && n.word != "until" && n.word != "unless" && n.word != "<") {
          std::vector<string> w;
          for (auto *x : v) if (x->word.size() > 3 && x->word != "always" && x->word != "sometime" && x->word != "next" && x->word != "until" && x->word != "unless") w.push_back(x->word);
          if (R(2) || w.empty()) put(n, "(~ " + n.word + ")", "negated"); else { string t = w[R(w.size())]; if (t != n.word) put(n, t, "another name"); }
        }
      }
    }
    count[what.empty() ? "unchanged" : what]++;
    std::ofstream o(dir + "/" + std::to_string(k) + (z3 ? ".smt2" : ".ls4"));
    if (z3 && argc > 4) o << "(set-option :rlimit " << argv[4] << ")\n";
    o << s;
  }
  for (auto &p : count) std::cout << p.second << " " << p.first << "\n";
}
