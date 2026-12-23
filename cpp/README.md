# The provers that are written in C++

The proof manager of TLA+ starts other programs to do its proofs. Two of them are written in C++, and this directory has their ports to Blood:

- `ls4/`: [LS4](https://github.com/quickbeam123/ls4) 1.0, for temporal logic, with the patch that tlapm applies. The proof manager runs `ptl_to_trp -i FILE | ls4`.
- `z3/`: [Z3](https://github.com/Z3Prover/z3) 5.4.1, the parts that the proof manager uses. It runs `z3 -smt2 -v:0 AUTO_CONFIG=false smt.MBQI=true FILE`.

## What is where

- `translator/` reads the syntax tree that Clang makes of a C++ file, with all types resolved and all templates filled in, and writes Blood.
- `runtime/` is written by hand: `*.blood` is memory, exceptions and the C library; `include/` has the parts of the C++ standard library that the programs use, written for this project to behave like the ones of GCC.
- `ls4/` and `z3/` have one Blood file for each source file, with the same names, order and comments, and `gen/` for what belongs to no file: tables of virtual functions, strings, dispatch, and the functions that are not ported. `cxx/` comes from `runtime/include`, `runtime/` is a copy of the hand-written part.

## How the C++ is represented

- Memory is one array of bytes. A pointer is an index into it, objects have the same layout as in C++ on x86-64, and every access is checked against the end of the array.
- A function gets the memory as `mem` (`mem.u32(a)` reads, `mem.set_u32(a, v)` writes), and the end of the free stack as `sp`. Only locals whose address is needed lie on that stack (`fp`), all others are Blood variables. Functions that need neither do not get them.
- Small classes that are nothing but one number, such as `Lit`, are that number outside of memory.
- `x.f(y)` is `X.f(x, y, ...)`. Overloads have their parameter types in the name. Each instance of a template is a function of its own.
- Destructors are `defer`. A C++ exception is the failure `Ex`; a function that cannot throw does not have it.
- A virtual call is a `match` on the number in the object's table (`gen/dispatch.blood`).
- Expressions are evaluated in the order that Clang uses.
- `mut mem[..]` hands on a new slice of the whole memory. The function's own slice then stays its own, and the compiler reads its address and length only once. This makes the programs a fifth quicker.

## Build

You need Linux on x86-64, Clang and Blood 0.0.19.

```
cd cpp/ls4      # or cpp/z3
blood build --lto thin -o ls4
```

To write the Blood code again you need the headers of Clang 23 and the sources of the program:

```
clang++ -std=c++17 -O1 -fno-rtti cpp/translator/*.cpp -lclang-cpp -lLLVM-23 -o /tmp/translator
/tmp/translator all cpp/ls4/translate.txt <LS4 sources> /tmp/units
```

## How it is checked

LS4: the proof manager's tests, examples and library, the TLA+ examples and the community modules give 505 temporal formulas, 434 of them different. On all 434 the port prints the same as the original and has the same exit code, also on 599 random ones and four that take seconds. It needs 1.6 times the time of the original. What is missing: reading AIGER files (`-format=aiger`), which the proof manager does not use.

Z3: the proof manager writes 9,497 different files for the same modules. The original had 10 seconds for each, the port 30.

- 9,221 files: the same answer, and the same number in each of Z3's statistics (conflicts, decisions, instantiations, the count for `rlimit` and the others). So the search goes the same way.
- 266 files: neither finishes. 9 files: only the port finishes, because it has more time.
- 1 file is empty; there the port stops with "not ported".

In 600 of the files a random `rlimit` stops the search early: the port stops at the same place, with the same statistics. The port needs 1.4 times the time of the original on short runs and 1.7 times on long ones.

What is ported was found by a run of the original on all these files: each source file that it uses is ported whole, 311 files, with the headers they need. A function outside of them stops the program with its name; there is no answer then. So far that happens for logics other than UFNIA, which the proof manager writes only when asked with `--smt-logic`, for the other input formats, and for time limits given to Z3 itself.

`runtime/tests/` has programs that print what the C++ language and its library do. They print the same when they are compiled with GCC's library and when they are translated to Blood.
