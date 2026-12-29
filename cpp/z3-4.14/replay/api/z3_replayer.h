// What Z3's own `api_commands.cpp` needs to call a function of the interface with arguments from a log. The original of this class (src/api/z3_replayer.h) uses parts of Z3 that its library does not export,
// so this one does without them: the same program runs with the original library and with the port.
//
// The class and the way it reads a log follow z3_replayer.cpp of Z3 4.14.1, Copyright (c) 2011 Microsoft Corporation, MIT license, see LICENSE.txt.
#pragma once
#include "api/z3.h"
#include <cstdint>
#include <cstdio>
#include <deque>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <vector>

class z3_replayer;
typedef void (*z3_replayer_cmd)(z3_replayer &);

/// Something is wrong with the log.
struct bad_log { std::string what; };

class z3_replayer {
  enum kind { INT64, UINT64, DOUBLE, FLOAT, STRING, SYMBOL, OBJECT, UINT_ARRAY, INT_ARRAY, SYMBOL_ARRAY, OBJECT_ARRAY };
  struct value {
    kind k;
    // For a symbol: 0 if there is none, 1 if it has a name (`s`), 2 if it is a number (`u`). For an array: its place in the list below.
    int form;
    union { int64_t i; uint64_t u; double d; float f; const char *s; void *o; };
  };
  FILE *in;
  int c = 0;
  size_t line = 1;
  std::vector<value> args;
  void *result = nullptr;
  /// Whether a call has begun, and nobody has come to its end.
  bool open = false;
  std::string text;
  // These keep their place until the next call begins.
  std::deque<std::string> strings;
  std::deque<std::vector<unsigned>> uints;
  std::deque<std::vector<int>> ints;
  std::deque<std::vector<value>> symbols;
  std::deque<std::vector<Z3_symbol>> made;
  std::deque<std::vector<void *>> objects;
  /// The objects by the addresses that they had when the log was written.
  std::unordered_map<size_t, void *> heap;
  std::vector<z3_replayer_cmd> commands;
  std::vector<std::string> names;
  /// Contexts that are gone. Apalache may interrupt one from another thread while it is being deleted.
  std::unordered_set<void *> dead;
  /// The call takes an object that there was when the log was written, but not now: with a time limit a check may say "unknown", and then it has no model.
  bool missing = false;

  void next() { c = getc(in); }
  void blank();
  void readText(int end);
  uint64_t number();
  int64_t whole();
  size_t pointer();
  const char *real();
  void array(unsigned n, kind k);
  void reset();
  void call(unsigned id);
  const value &arg(unsigned pos, kind k) const;
  Z3_symbol symbol(const value &v) const;

public:
  size_t calls = 0, skipped = 0;
  explicit z3_replayer(FILE *f) : in(f) { next(); }
  /// Plays everything back. False if the log ends in the middle of a call.
  bool parse();
  size_t get_line() const { return line; }
  const char *name(unsigned id) const { return id < names.size() ? names[id].c_str() : ""; }
  void gone(void *context) { dead.insert(context); }

  int get_int(unsigned pos) const { return static_cast<int>(arg(pos, INT64).i); }
  unsigned get_uint(unsigned pos) const { return static_cast<unsigned>(arg(pos, UINT64).u); }
  int64_t get_int64(unsigned pos) const { return arg(pos, INT64).i; }
  uint64_t get_uint64(unsigned pos) const { return arg(pos, UINT64).u; }
  float get_float(unsigned pos) const { return arg(pos, FLOAT).f; }
  double get_double(unsigned pos) const { return arg(pos, DOUBLE).d; }
  bool get_bool(unsigned pos) const { return arg(pos, INT64).i != 0; }
  Z3_string get_str(unsigned pos) const { return arg(pos, STRING).s; }
  Z3_symbol get_symbol(unsigned pos) const { return symbol(arg(pos, SYMBOL)); }
  void *get_obj(unsigned pos) const { return arg(pos, OBJECT).o; }

  unsigned *get_uint_array(unsigned pos) { return uints[arg(pos, UINT_ARRAY).form].data(); }
  int *get_int_array(unsigned pos) { return ints[arg(pos, INT_ARRAY).form].data(); }
  // Z3 hands over an array of numbers here, too.
  bool *get_bool_array(unsigned pos) { return reinterpret_cast<bool *>(uints[arg(pos, UINT_ARRAY).form].data()); }
  Z3_symbol *get_symbol_array(unsigned pos);
  void **get_obj_array(unsigned pos) { return objects[arg(pos, OBJECT_ARRAY).form].data(); }

  int *get_int_addr(unsigned pos) { arg(pos, INT64); return reinterpret_cast<int *>(&args[pos].i); }
  int64_t *get_int64_addr(unsigned pos) { arg(pos, INT64); return &args[pos].i; }
  unsigned *get_uint_addr(unsigned pos) { arg(pos, UINT64); return reinterpret_cast<unsigned *>(&args[pos].u); }
  uint64_t *get_uint64_addr(unsigned pos) { arg(pos, UINT64); return &args[pos].u; }
  Z3_string *get_str_addr(unsigned pos) { arg(pos, STRING); return &args[pos].s; }
  void **get_obj_addr(unsigned pos) { arg(pos, OBJECT); return &args[pos].o; }

  void store_result(void *o) { result = o; dead.erase(o); }
  void register_cmd(unsigned id, z3_replayer_cmd f, const char *name) { if (id >= commands.size()) { commands.resize(id + 1); names.resize(id + 1); } commands[id] = f; names[id] = name; }
  /// Another function for the command with this name.
  void instead(const char *name, z3_replayer_cmd f);
};
