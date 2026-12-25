// What the first phase (one C++ file at a time) hands to the second one (the whole program).
#pragma once
#include <cstdint>
#include <map>
#include <string>
#include <vector>

namespace ir {

// Marks in the text of a function. The second phase resolves them, because only it knows the names, which functions
// can fail, and which ones use memory: OPEN kind payload SEP argument SEP argument ... CLOSE
constexpr char OPEN = '\x10', CLOSE = '\x11', SEP = '\x12';
//   C sym     SEP args   call of a function
//   V sym     SEP args   virtual call, the first argument is `this`
//   P type    SEP args   call through a pointer to a function, the first argument is the pointer
//   R name    SEP args   call of a function of the runtime
//   F sym                number of a function whose address is taken
//   G sym                address of a global variable
//   S string             address of a string literal
//   T rec;index          address of a class's table of virtual functions
//   K rec                name of a class
//   O rec;field          offset of a field
//   Z rec                size of a class
//   N const              named constant
//   I type               number of a type that can be thrown or cast to
//   Y         SEP body SEP handler    try and catch, only with the handler if the body can fail
//   E         SEP text   only if the function can fail
//   J                    marks a line that fails: throw

enum : uint8_t { MEM_READ = 1, MEM_WRITE = 2 };

struct Sym {
  std::string key;                // mangled name, unique in the program
  std::string name, suffix;       // name to show, and what to add if several functions share it
  int parent = -1;                // class of a member
  std::string type;               // key of the type of a function, to find the candidates of a call through a pointer
  bool func = false, isVirtual = false, pure = false, internal = false;
  int slot = -1;                  // index in the table of virtual functions
  bool noexcept_ = false;
  std::string file;               // where it is declared, for messages about what is not ported
  std::vector<std::string> ptypes; std::string rtype;   // types of the parameters and the result, if it uses memory
};

struct Param { std::string name, type; };

struct Fn {
  int sym = -1;
  std::string file; uint32_t offset = 0;   // place of the definition
  uint32_t begin = 0, end = 0;             // what it covers in the source
  uint32_t line = 0;
  uint32_t order = 0;                      // among functions at one place: constructor variants, implicit members
  std::vector<Param> params;
  std::string ret;                // type of the result, empty for none
  std::string body;
  uint32_t frame = 0;             // bytes of memory for locals
  uint8_t mem = 0;
  bool inline_ = false, noexcept_ = false, value = false;  // value: touches no memory, takes objects by value
  std::string comment;            // shown above
};

struct Field { std::string name, type; uint64_t offset = 0; int rec = -1; };

struct Base { int rec; uint64_t offset; bool isPublic; };

struct VEntry { int kind = 0; int sym = -1; int64_t value = 0; int64_t thisAdj = 0; int64_t retAdj = 0; };   // kind 0: number, 1: function, 2: type

struct Rec {
  std::string key, name;          // what Clang calls the class, and the name in Blood
  std::string text;               // as Clang prints it, if that says which class it is
  std::string file; uint32_t offset = 0;
  std::string kind;               // struct, class, union
  uint64_t size = 0, align = 1;
  std::vector<Field> fields;
  std::vector<Base> bases;        // direct ones
  std::vector<VEntry> vtable;
  std::vector<std::pair<std::pair<int, uint64_t>, uint64_t>> points;  // (class, offset of the part) -> index of its address point
  int value = 0;                  // 0: lives in memory, 1: one scalar, 2: a struct in Blood
  std::string scalar;             // type of the one scalar
  int dtor = -1;                  // its destructor, if it does anything
};

struct Reloc { uint64_t offset; char kind; int target; int64_t add; };  // kind: G, S, F, T

struct Var {
  int sym = -1;
  std::string file; uint32_t offset = 0;
  std::string type;
  uint64_t size = 0, align = 1;
  std::string bytes;              // initial content, empty for zeros
  std::vector<Reloc> relocs;
  int init = -1;                  // function that runs at the start
};

struct Const { std::string key, name, type, value, file; uint32_t offset = 0; int parent = -1; };

struct TypeId { std::string key, name, text; int rec = -1; };   // name: for messages


struct FType { std::string key; std::vector<std::string> ptypes; std::string rtype; std::vector<int> casts; };  // casts: functions of another type that are cast to this one

struct Unit {
  std::string tu;
  std::vector<Sym> syms;
  std::vector<Fn> fns;
  std::vector<Rec> recs;
  std::vector<Var> vars;
  std::vector<std::string> strings;
  std::vector<Const> consts;
  std::vector<TypeId> types;
  std::vector<FType> ftypes;
  std::vector<std::string> notes;     // templates that are not used, and the like
};

// A simple binary form.
struct Out {
  std::string s;
  void num(uint64_t v) { do { s.push_back(char((v & 127) | (v > 127 ? 128 : 0))); v >>= 7; } while (v); }
  void snum(int64_t v) { num(uint64_t(v << 1) ^ uint64_t(v >> 63)); }
  void str(const std::string &x) { num(x.size()); s += x; }
};
struct In {
  const std::string &s; size_t at = 0;
  uint64_t num() { uint64_t v = 0; int k = 0; while (true) { uint8_t c = uint8_t(s.at(at++)); v |= uint64_t(c & 127) << k; k += 7; if (!(c & 128)) return v; } }
  int64_t snum() { uint64_t v = num(); return int64_t(v >> 1) ^ -int64_t(v & 1); }
  std::string str() { size_t n = num(); std::string r = s.substr(at, n); at += n; return r; }
};

void write(const Unit &u, Out &o);
void read(Unit &u, In &i);

} // namespace ir
