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
- A function gets the memory as `mem`, and the end of the free stack as `sp`. `mem.u32(p, place)` reads a field of the object at `p`, `mem.set_u32(p, place, v)` writes it. Only locals whose address is needed lie on that stack (`fp`), all others are Blood variables. Functions that need neither do not get them.
- Small classes that are nothing but one number, such as `Lit`, are that number outside of memory.
- `x.f(y)` is `X.f(x, y, ...)`. Overloads have their parameter types in the name. Each instance of a template is a function of its own.
- Destructors are `defer`. A C++ exception is the failure `Ex`; a function that cannot throw does not have it. `z3/translate.txt` names eight functions whose exceptions cannot come up in this program, for example when a vector gets longer than 4 GB. They stop it with a message instead, and more than half of all functions then cannot fail.
- A virtual call is a `match` on the number in the object's table (`gen/dispatch.blood`).
- Expressions are evaluated in the order that Clang uses.
- `mut mem[..]` hands on a new slice of the whole memory. The function's own slice then stays its own, and the compiler reads its address and length only once.

## Build

You need Linux on x86-64, Clang, LLD and Blood 0.0.19.

```
cd cpp/ls4      # or cpp/z3, with z3 for ls4
blood build --lto thin --pgo use=ls4.profdata -o ls4
```

The file `ls4.profdata` says how often each function runs, so that the compiler knows what to make quick and what to make small. The program is a fifth quicker with it. It needs the version of Clang that wrote it (23) and has to be made again after changes:

```
blood build --lto thin --pgo generate -o ls4
LLVM_PROFILE_FILE=%8m.profraw ./ls4 < FILE       # for some typical files
llvm-profdata merge -sparse -o ls4.profdata *.profraw
```

The profile is written when `main` returns. LS4 calls `exit` instead, so for this the calls of `c.exit` in `core/Main.cc.blood` have to be replaced by `return`.

To write the Blood code again you need the headers of Clang 23 and the sources of the program:

```
clang++ -std=c++17 -O1 -fno-rtti cpp/translator/*.cpp -lclang-cpp -lLLVM-23 -o /tmp/translator
/tmp/translator all cpp/ls4/translate.txt <LS4 sources> /tmp/units
```

## How it is checked

`tests/compare.cpp` runs an original and its port on the same files and compares everything they print, on both outputs, and their exit codes. For Z3 it adds `-st`, so that the statistics of the search are compared too; only times and memory are left out. The files for Z3 are those that the proof manager keeps with `--debug tempfiles`, from its own tests, examples and library, the TLA+ examples and the community modules.

LS4: the same modules give 505 temporal formulas, 434 of them different, and all are the same. So are 599 random ones, four that take seconds, 71 broken inputs, 363 calls recorded from the proof manager, and 1,182 runs on random AIGER files, the other format that LS4 reads. The port needs 1.3 times the time of the original on long runs and less than the original on short ones. Compressed AIGER files are missing.

Z3: the proof manager writes 9,497 different files for these modules. The original had 10 seconds for each, the port 30.

- 9,222 files: the same answer, and the same number in each of Z3's statistics (conflicts, decisions, instantiations, the count for `rlimit` and the others). So the search goes the same way.
- 265 files: neither finishes. 10 files: only the port finishes, because it has more time. These 275 ran once more with an `rlimit` of 12 million, which is a few seconds of work. One needs more than five minutes for that in both programs. 273 are the same. In the last one a single number differs, the lazy instantiations: there Z3 depends on the addresses of its objects. The original, too, has one of two numbers when its memory starts a few bytes later, and the port has one of the same two.

In 600 of the files a random `rlimit` stops the search early: the port stops at the same place, with the same statistics. Another 531 files with one of nine other logics instead of UFNIA (the option `--smt-logic` of the proof manager) are the same as well.

Recorded calls: 9,951 different calls of Z3 by the ported proof manager. For 9,540 the port prints the same as the original did, 378 take longer than the limit in both, and 33 did so only in the recording.

On short runs the port needs as much time as the original, on long ones 1.15 times.

What is ported was found by a run of the original on all these files: each source file that it uses is ported whole, and others that close gaps in them, 415 files with the headers they need. A function outside of them stops the program with its name; there is no answer then. That is so for the other input formats, for the solver options `sat.smt=true`, `smt.threads` and `smt.arith.solver=2`, and for the time limit `-T:` (`-t:` and `timeout=` work).

With the original proof manager: 159 modules with 8,353 proof obligations, once with the original provers and once with these two. 8,350 obligations have the same status. The other three take the original 4.4 to 6.4 seconds and the port a little more, and a prover gets about 5: when they are repeated, now one is in time and now the other.

`runtime/tests/` has programs that print what the C++ language and its library do. They print the same when they are compiled with GCC's library and when they are translated to Blood.
