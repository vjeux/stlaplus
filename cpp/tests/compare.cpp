// Runs an original prover and its port on the same files and compares what they print and their exit codes.
//
//   compare z3 ORIGINAL PORT [-t SECONDS] [-m GIGABYTES] [-j JOBS] [-o OPTIONS] FILES...     files that the proof manager writes for Z3
//   compare ls4 ORIGINAL PORT [-t SECONDS] [-m GIGABYTES] [-j JOBS] FILES...    what ptl_to_trp prints for the proof manager's formulas
//
// Without FILES their names are read from the input, one in a line. Z3 gets the options that the proof manager gives it, or
// those after -o in one string, which may be empty, and -st, so that it prints how the search went: conflicts, decisions, instantiations and so on. Times, memory
// and the number of allocations are left out of the comparison; the port has other numbers for the last two.
//
//   clang++ -std=c++17 -O1 -pthread compare.cpp -o compare

#include <algorithm>
#include <atomic>
#include <csignal>
#include <cstring>
#include <fcntl.h>
#include <iostream>
#include <map>
#include <mutex>
#include <sstream>
#include <string>
#include <sys/mman.h>
#include <sys/resource.h>
#include <sys/wait.h>
#include <thread>
#include <unistd.h>
#include <vector>
using std::string;

struct Run { bool finished; int code; string out, err; double seconds; };

static string contents(int fd) {
  string s;
  char b[65536];
  lseek(fd, 0, SEEK_SET);
  for (ssize_t n; (n = read(fd, b, sizeof b)) > 0;) s.append(b, n);
  close(fd);
  return s;
}

static Run run(const string &program, const std::vector<string> &args, const string &input, int limit, int gigabytes) {
  std::vector<char *> argv{const_cast<char *>(program.c_str())};
  for (auto &a : args) argv.push_back(const_cast<char *>(a.c_str()));
  argv.push_back(nullptr);
  int out = memfd_create("out", MFD_CLOEXEC), err = memfd_create("err", MFD_CLOEXEC);
  timespec from, to;
  clock_gettime(CLOCK_MONOTONIC, &from);
  pid_t child = fork();
  if (!child) {
    int in = open(input.empty() ? "/dev/null" : input.c_str(), O_RDONLY);
    dup2(in, 0), dup2(out, 1), dup2(err, 2);
    rlimit memory{rlim_t(gigabytes) << 30, rlim_t(gigabytes) << 30};
    setrlimit(RLIMIT_AS, &memory);
    alarm(limit);  // it stays set in the program that comes next
    execv(argv[0], argv.data());
    _exit(127);
  }
  int status = 0;
  waitpid(child, &status, 0);
  clock_gettime(CLOCK_MONOTONIC, &to);
  bool late = WIFSIGNALED(status) && WTERMSIG(status) == SIGALRM;
  return {!late, WIFEXITED(status) ? WEXITSTATUS(status) : 128 + WTERMSIG(status), contents(out), contents(err),
          double(to.tv_sec - from.tv_sec) + double(to.tv_nsec - from.tv_nsec) / 1e9};
}

/// Z3's output without the times, which change from run to run, and without memory and the number of allocations, in which the port
/// differs from the original (see README.md). The columns depend on the longest number.
static string steady(const string &s) {
  std::istringstream in(s);
  string line, r;
  while (std::getline(in, line)) {
    size_t at = line.find_first_not_of(" (");
    if (at != string::npos && line[at] == ':') {
      std::istringstream words(line.substr(at));
      string key, value;
      words >> key >> value;
      if (key.find("time") != string::npos || key.find("-seconds") != string::npos || key == ":memory" || key == ":max-memory" || key == ":num-allocs") continue;
      value.erase(std::remove(value.begin(), value.end(), ')'), value.end());
      line = key + " " + value;
    }
    r += line + "\n";
  }
  return r;
}

int main(int argc, char **argv) {
  std::vector<string> a(argv + 1, argv + argc), files;
  if (a.size() < 3 || (a[0] != "z3" && a[0] != "ls4")) {
    std::cerr << "compare z3|ls4 ORIGINAL PORT [-t SECONDS] [-m GIGABYTES] [-j JOBS] FILES...\n";
    return 2;
  }
  bool z3 = a[0] == "z3";
  int limit = 30, jobs = 4, gigabytes = 8;
  string options = "-v:0 AUTO_CONFIG=false smt.MBQI=true";
  for (size_t i = 3; i < a.size(); i++) {
    if (a[i] == "-t" && i + 1 < a.size()) limit = std::stoi(a[++i]);
    else if (a[i] == "-m" && i + 1 < a.size()) gigabytes = std::stoi(a[++i]);
    else if (a[i] == "-j" && i + 1 < a.size()) jobs = std::stoi(a[++i]);
    else if (a[i] == "-o" && i + 1 < a.size()) options = a[++i];
    else files.push_back(a[i]);
  }
  if (files.empty()) for (string f; std::getline(std::cin, f);) files.push_back(f);

  // Z3 adds up the sizes of its blocks as the allocator rounds them, and gives up some attempts when the sum gets too large: another
  // allocator can change its statistics.
  if (const char *other = getenv("LD_PRELOAD"); other && *other) std::cout << "LD_PRELOAD is set for both programs: " << other << "\n";

  std::atomic<size_t> next{0};
  std::mutex lock;
  int same = 0, different = 0, neither = 0, original = 0, port = 0;
  // How often each answer came: `unsat`, `sat`, `unknown` from Z3, UNSAT or SAT from LS4.
  std::map<string, int> answers[2];
  auto answer = [&](const Run &r) {
    std::istringstream in(r.out);
    string l, last = r.code ? "error" : "no answer";
    while (std::getline(in, l)) for (const char *w : {"unsat", "sat", "unknown", "timeout", "UNSAT", "SAT"}) if (l == w || l.rfind(string(w) + ":", 0) == 0) last = w;
    return last;
  };
  double seconds[2] = {0, 0};
  auto work = [&] {
    for (size_t i; (i = next++) < files.size();) {
      Run r[2];
      for (int k = 0; k < 2; k++) {
        std::vector<string> args;
        if (z3) {
          args = {"-smt2", "-st"};
          std::istringstream in(options);
          for (string o; in >> o;) args.push_back(o);
          args.push_back(files[i]);
        }
        r[k] = run(a[1 + k], args, z3 ? "" : files[i], limit, gigabytes);
        if (z3) r[k].out = steady(r[k].out);
      }
      std::lock_guard<std::mutex> hold(lock);
      if (!r[0].finished || !r[1].finished) {
        ++(r[0].finished ? original : r[1].finished ? port : neither);
        if (r[0].finished) std::cout << "only the original finished: " << files[i] << "\n";
        continue;
      }
      seconds[0] += r[0].seconds, seconds[1] += r[1].seconds;
      for (int k = 0; k < 2; k++) answers[k][answer(r[k])]++;
      if (r[0].code == r[1].code && r[0].out == r[1].out && r[0].err == r[1].err) { same++; continue; }
      different++;
      std::cout << "different: " << files[i] << " (exit codes " << r[0].code << " and " << r[1].code << ")\n";
    }
  };
  std::vector<std::thread> threads;
  for (int i = 0; i < jobs; i++) threads.emplace_back(work);
  for (auto &t : threads) t.join();
  std::cout << files.size() << " files: " << same << " same, " << different << " different; " << neither << " finished in neither, "
            << original << " only in the original, " << port << " only in the port. " << seconds[0] << " and " << seconds[1] << " seconds\n";
  for (int k = 0; k < 2; k++) {
    std::cout << (k ? "answers of the port:    " : "answers of the original:");
    for (auto &p : answers[k]) std::cout << " " << p.second << " " << p.first;
    std::cout << "\n";
  }
  return different || original ? 1 : 0;
}
