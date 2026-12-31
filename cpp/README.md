# The provers that are written in C++

The proof manager of TLA+ starts other programs to do its proofs. Two of them are written in C++, and this directory has their ports to Blood. Apalache asks an older Z3, which is here as well:

- `ls4/`: [LS4](https://github.com/quickbeam123/ls4) 1.0, for temporal logic, with the patch that tlapm applies. The original of the proof manager runs `ptl_to_trp -i FILE | ls4`. Here it is a part of the proof manager, too,
  and can still be built as this program.
- `z3/`: [Z3](https://github.com/Z3Prover/z3) 5.4.1, everything that a file of the proof manager can reach. The original runs `z3 -smt2 -v:0 AUTO_CONFIG=false smt.MBQI=true FILE`. Here it is a part of the
  proof manager, see [there](../ocaml/README.md#the-provers-are-parts-of-the-program), and can still be built as this program.
- `z3-4.14/`: Z3 4.14.1, the library that Apalache calls. [Its page](z3-4.14/README.md) says how to build and use it, how it was checked, and what is different there. This page is about the other two.

## What is where

- `translator/` reads the syntax tree that Clang makes of a C++ file, with all types resolved and all templates filled in, and writes Blood.
- `runtime/` is written by hand: `*.blood` is memory, exceptions and the C library; `include/` has the parts of the C++ standard library that the programs use, written for this project to behave like the ones of GCC.
- `memory/` is the memory of such a program, for all of them: `mem.u32(p)` and the others. It is a package of its own, because two of these programs can be parts of one.
- `z3/library/` and `ls4/library/` are what a program calls that one of them is a part of: `ask.c` with threads and memory, `ask.cpp` with what `main` does. `system fn ...` in `translate.txt` sends `exit`, `write` and
  so on there, so that a question can end without the program.
- `ls4/`, `z3/` and `z3-4.14/` have one Blood file for each source file, with the same names, order and comments, and `gen/` for what belongs to no file: tables of virtual functions, strings, dispatch, and the functions that are not ported. `cxx/` comes from `runtime/include`, `runtime/` is a copy of the hand-written part.

## How the C++ is represented

- Memory is one array of bytes. A pointer is an index into it, objects have the same layout as in C++ on x86-64, and every access is checked against the end of the array. The first 16 KB belong to nothing and are forbidden, so an access through a null pointer ends the program, as in C++. The runtime's own variables come after them.
- A function gets the memory as `mem`, and the end of the free stack as `sp`. `mem.u32(p, place)` reads a field of the object at `p`, `mem.set_u32(p, place, v)` writes it. Only locals whose address is needed lie on that stack (`fp`), all others are Blood variables. Functions that need neither do not get them.
- Small classes that are nothing but one number, such as `Lit`, are that number outside of memory.
- `x.f(y)` is `X.f(x, y, ...)`. Overloads have their parameter types in the name. Each instance of a template is a function of its own.
- The C library is `c.malloc`, C++'s library `cxx.string`, the runtime `rt.run`. Where such a name is defined, the package comes first (`pub fn z3.c.malloc`). Blood would take it for a name of the whole program otherwise,
  and Z3 and LS4 both have one.
- Destructors are `defer`. A C++ exception is the failure `Ex`; a function that cannot throw does not have it. `z3/translate.txt` names seven functions whose exceptions cannot come up in this program, for example when a vector gets longer than 4 GB. They stop it with a message instead, and more than half of all functions then cannot fail.
- A virtual call is a `match` on the number in the object's table (`gen/dispatch.blood`).
- C++ leaves it open in which order the arguments of a call are evaluated, and where two arguments both make something new, the program goes on in another way. The port follows the original that people on Linux run: the release of Z3 for Linux is compiled with GCC 13.3, and the Makefile of LS4 takes `g++`. GCC evaluates the arguments from right to left, Clang from left to right; `runtime/tests/arguments.cpp` shows the details. Until 24 December 2026 the port followed Clang. The release of Z3 for macOS is compiled with Clang, so it can take another path in a few files. It was not run for this. The port in Clang's order took another path than the Linux release in seven of the 9,497 files below with the options of the proof manager, and in nine without options; it never gave another answer.
- The memory goes from function to function as a slice by value, in two registers: `move mem` says that a function may write, `mem` that it only reads.

## Build

You need Linux on x86-64, Clang, LLD and Blood 0.0.22. The programs for Linux on ARM and for Macs are made there, too, with `--target linux-arm64`, `macos-arm64` or `macos-x64`.

```
cd cpp/ls4      # or cpp/z3, with z3 for ls4
blood build --lto thin --pgo use=ls4.profdata -o ls4
```

The file `ls4.profdata` says how often each function runs, so that the compiler knows what to make quick and what to make small. The program needs a quarter less time with it. It needs the version of Clang that wrote it (23) and has to be made again after changes, also of Blood's version; an old one fits only some of the functions, and with it Z3 needed 1.4 times the time of the original instead of 1.1:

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

Both are the originals with some changes, `limits.patch` in their directories: they count their work and end when a limit is reached
(`patch -p1 < cpp/z3/limits.patch` in Z3's `src`, `patch -p1 < cpp/ls4/limits.patch` in LS4 after tlapm's own patch).
[Why and how](../ocaml/README.md#limits-that-count-work). Without `-limit` they do the same steps as the originals.

Most of the places at which Z3 counts are not in its sources. `counts VARIABLE N DIRECTORY...` in `translate.txt` lets the translator add N to a variable of the program in each round of a loop that calls
a function with the memory, and in each call of a function that calls itself, but not in the files of these directories. So no search can go on for long without being counted, and no place has
to be found by hand. The program looks at the variable itself.

Two changes make Z3 quicker. The table with all of its terms begins with room for 10,240 of them and grows, as its other tables do. It had room for 532,480 from the
beginning. With this, the counts and a new profile the 2,471 questions of the proof manager that it can answer take 82.0 seconds of processor time instead of 87.4, and the original's 88.3. Without the
slowest 5 percent it is 14.6 instead of 19.1, and 26.8 with the original.

The other one is in the index in which Z3 looks for the terms that fit a pattern (`smt/mam.cpp`). It turns away most of the terms above a term by a hash of their function, but it had to go to the term and to the function to get it.
Now each node of the search has this byte itself, in a place that was empty, and the checks that only need the node come first. With an `rlimit` of 12 million, 577 of the proof manager's questions, chosen at random, take 371 seconds instead of
411, and 347 with the original. That changes no step of the search: for 2,682 questions of `tlapm` and the 10,058 below all answers are those of the original, and so are all statistics that Z3 prints, except for the one number named below, which
is what it was before. With the limit of the proof manager each of the 2,682 ends as before, too, and the 30 longest that it answers need exactly as much counted work.

## How it is checked

`tests/compare.cpp` runs an original and its port on the same files and compares what they print, on both outputs, and their exit codes. For Z3 it adds `-st`, so that the statistics of the search are compared too: conflicts, decisions, instantiations, the count for `rlimit` and the others. The times are left out, and three statistics in which the port differs from the original: `memory`, `max-memory` and `num-allocs`. "The same" below means: the same except for these. The files for Z3 are those that the proof manager keeps with `--debug tempfiles`, from its own tests, examples and library, the TLA+ examples and the community modules.

**The state of these numbers.** On 25 December 2026 the library got the sizes of GCC 13.3 and three mistakes of the translator were corrected (see the end of "Whether something got lost"). Everything in this section was compared again with this version. Later corrections of the translator did not change the code of Z3 and LS4. On 29 December the runtime left the first 16 KB of memory free, which moved every variable by as much and changed nothing else; 1,474 files for Z3 and 513 for LS4 then gave the same as before, and Z3 the same as the original. Only the run with the original proof manager is older, from 23 December.

**Two numbers for one class.** Until 25 December 2026 the translator knew a class by the name that Clang prints. Where a file says `template class theory_arith<mi_ext>;`, Clang prints that name there, and `theory_arith<smt::mi_ext>` in all other files. So 32 classes of Z3 counted as two (all of them are listed below). For 30 of them this did nothing. The other two are Z3's old solver for arithmetic, `smt::theory_arith<mi_ext>` and `<i_ext>`: `arith_value::init` finds them with a `dynamic_cast`, and that always failed. From then on Z3 did not know the bounds of any number there, went another way in its search, and with a limit such as `rlimit` it could say `unknown` where the original finds an answer, or the other way round.

- Who asks there: the solver for texts and sequences, and the one for finite sets. So a file needs both, one of these and the old arithmetic solver.
- Who uses the old solver: whoever writes `smt.arith.solver=2`; Spacer, unless it is told otherwise, so Horn clauses with texts or sequences (`(check-sat-using horn)`, `(query ...)`; with `(set-logic HORN)` Z3 knows no texts); and without any options QF_IDL, QF_RDL and QF_UFIDL and problems that Z3 takes for one of these, but they have no texts.
- The proof manager comes to neither: with its options none of the 121 logic names started the old solver (21 files each), and none of its 9,497 files has a text, a sequence or a finite set in the sense of Z3.
- What the old version did: of a first set of 600 random Horn problems it went another way in 209 and gave another answer in 12. In all 12 one of the two said `unknown`; it was never `sat` against `unsat`. Three of Z3's 1,042 regression tests had other statistics and the same answer. The new version is the same as the release in all of them.

These are the 32 classes:

- 8 have no virtual functions, so no object carries a number and nothing can go wrong: `poly_rewriter<bv_rewriter_core>`, `poly_rewriter<arith_rewriter_core>`, `bit_blaster_tpl<bit_blaster_cfg>`, `interval_manager<dep_intervals::im_config>`, `simplex::simplex<mpq_ext>`, `simplex::sparse_matrix<mpq_ext>` and two unnamed unions in it.
- 11 have virtual functions, but every object got the same one of the two numbers, and nobody asks for the class: `smt::theory_diff_logic` with `idl_ext`, `sidl_ext`, `rdl_ext` and `srdl_ext`, `smt::theory_dense_diff_logic` with `mi_ext`, `i_ext`, `smi_ext` and `si_ext`, `smt::theory_utvpi` with `idl_ext` and `rdl_ext`, and `smt::theory_arith<inf_ext>`.
- 11 had objects or tables with both numbers, but no `dynamic_cast` and no `catch` asks for them: `rewriter_tpl` with `beta_reducer_cfg`, `fpa2bv_rewriter_cfg`, `elim_term_ite_cfg`, `bool_rewriter_cfg`, `factor_rewriter_cfg`, `push_app_ite_cfg`, `ng_push_app_ite_cfg`, `elim_bounds_cfg`, `qe::simplify_rewriter_cfg`, `bv2int_rewriter_cfg` and `bv2real_rewriter_cfg`.
- 2 had both numbers and are asked for, in `smt/smt_arith_value.cpp`, lines 33 and 34: `smt::theory_arith<mi_ext>` and `smt::theory_arith<i_ext>`.

Now a class is known by the name in its `type_info`, which is the same in every file. The translator stops when a class gets two names, when two classes get one, when two files see another layout, and when a constant has two values. The search for more of this kind found three things: every `std::is_arithmetic_v<T>` in Z3 had the value of the first one (no choice that depends on it came out differently), three small classes with the same name in one file shared their layout (without an effect), and in C two `static` variables with one name in one file were the same variable (LS4 has none). LS4's code is the same as before.

**Memory.** The port has a C++ library of its own. Since 25 December 2026 its classes are as large as in GCC's library 13.3, which the release was built with, and its vectors, tables and queues grow in the same steps: of 10,384 classes that Z3 and its library have in both, six have another size (exceptions, `ios_base`, `type_info`, and Z3's timer, which works without a thread here). The global variables are set up in the order of the release. In 476 runs (238 files, with and without the options of the proof manager, `rlimit` of 2 million) `memory` and `max-memory` are within 0.5 percent of the original, and `num-allocs` is between 0.88 and 1.20 times the number of the original, in most files 0.99 times. That number is not the number of allocations: each time the memory has changed by 100,000 bytes, Z3 adds its whole counter again (`synchronize_counters`), so a few bytes at the wrong moment change it by thousands. None of the three changes from run to run. What is left: the original also makes objects for its tactics and parameters that are not ported, and the `malloc` of the GNU C library sometimes gives a larger block than needed, which the port does not do.

Z3 looks at its memory in some places. When the memory is close to a limit, one of the two programs can give up while the other goes on. That happens with the options that set a limit (`-memory:`, `memory_max_size`, `memory_high_watermark`, `memory_max_alloc_count`, `max_memory`): 330 files with limits from 12 to 32 MB and from 20,000 to 500,000 allocations are 17,820 runs, and 41 of them are different. In 15 the port says "unsat" and the original gives up, and in 26 both say "unknown" and one of them prints one message about the memory more. There is no "sat" against "unsat". Without such an option it could happen in the logics whose strategies have limits of their own, such as QF_NIA (20 and 100 MB), QF_NRA (30, 80, 300 and 600 MB) and QF_BV (300 MB), but none of the files below shows it.

**The originals.** For Z3 it is the program of the release, `z3-5.4.1-x64-glibc-2.39.zip`, which the proof manager downloads on Linux. For LS4 it is what the proof manager builds: release 1.0 with its patch, `cc -c aiger.c` and then `make` without a target in `core`. That is LS4's standard version, `-O3` with the assertions on (`-D DEBUG`), so the port has them too. (`make r` leaves them out.) It was built with g++ 14.4.1, once for plain x86-64 and once for x86-64-v3, which some systems take by default and which has an instruction that multiplies and adds with one rounding. The port prints the same as both.

**The allocator.** Z3 adds up the sizes of its memory blocks as the allocator rounds them, and some of its tactics give up when the sum gets too large. So another allocator, for example one from `LD_PRELOAD`, can change what Z3 does. All comparisons here ran with the `malloc` of the GNU C library 2.39, without `LD_PRELOAD`. The port rounds like that library since 24 December 2026; before that, 184 of the 330 files with the logic QF_NIA had another `rlimit-count`, because a tactic with a memory limit gave up earlier, and the first check of this had missed it.

**Under the proof manager's own time limits.** This is what a user meets, so it was compared for itself: 76 modules of the TLA+ examples and 531 modules of the proof manager and the community modules, all in which `PROOF`, `BY` or `OBVIOUS` stands. The port of the proof manager in `ocaml/` ran on each of them with the original provers, and everything it asked them was kept, with the time that it allows for the question: 10,314 calls of Z3, 10,058 of them different, and 513 of LS4, 439 different. Nearly all have 5 seconds, 21 have 10 to 60, two have no time limit, and those for LS4 have 10. Then each question went to the original and to the port, called exactly as the proof manager does it, without a limit for the memory (`compare -l -p -m 0`).

- LS4: all are the same, and all are in time.
- Z3: 9,765 are answered in time by both, with the same answer. 2 take the original 3.8 to 3.9 seconds of processor time and the port 4.1 to 4.4, of 5; they were in time in both when they were repeated, and over it in the port once, when the machine had much else to do. For the other 291 neither is in time. 14 of these get the same answer from both when there is more time: 12 with twice the limit, 2 with ten times.
- The remaining 277 take both more than twice their limit. With an `rlimit` of 12 million instead of a time limit both say `unknown` for each, with the same statistics, except for the one number named below.
- There is no question where the two give different answers.

LS4: the same modules give 505 temporal formulas, 434 of them different, and all are the same. So are 1,009 broken ones, and 7,997 of 8,000 runs on random formulas and on random files in AIGER, the other format that LS4 reads; one in ten of these is damaged, and five stop at an assertion, with the same message. The other three do not end within 400 seconds in either program. The port needs 1.26 to 1.27 times the time of the original on the 14 largest formulas and 1.15 to 1.17 times on every fifth. Compressed AIGER files are missing.

Z3: the proof manager writes 9,497 different files for these modules. With an `rlimit` of 12 million, which is a few seconds of work, all come to an end, and the port gives the same answer as the release for each: 40 satisfiable, 289 unknown, 9,167 unsatisfiable, and one file that asks nothing. For 9,496 all statistics are the same too. In the last one (`select_bug_test.tla`, line 40) one of them is different, `lazy-quant-instantiations`, 132,958 instead of 132,996. In the original this number depends on addresses as well: when 24 bytes are allocated before the release starts, it prints 132,958 too. Without any options, so that Z3 chooses its strategy itself, all 9,497 are the same again: 40, 315 and 9,141.

In 600 of the files a random `rlimit` stops the search early: the port stops at the same place, and everything it prints is the same.

The proof manager writes the logic UFNIA into its files, or the one after its option `--smt-logic`, and Z3 chooses its strategy by that name. 330 files with each of 121 names are 39,930 runs, with an `rlimit` of a million: 39,910 are the same, and 20 (10 with BV, 10 with UFBV) take more than 100 seconds in both. 28,223 of the answers are "unsat", 7,095 "sat" and 4,592 "unknown". The same 39,930 runs again with `smt.arith.solver=2` and with `smt.arith.solver=6`, the old and the new solver for arithmetic: each time 39,910 are the same and 20 are too long for both. Two of the names, `S` and `SAT`, Z3 itself ignores with a message, and so does the port. Most files say "unknown" with HORN, because they are not Horn clauses.

Broken obligations: `tests/broken.cpp` drops or negates an assumption, changes a number, flips a comparison, swaps arguments, writes `or` for `and`. Of 1,200 such files (with an `rlimit` of 3 million) 23 are satisfiable, for 415 Z3 does not know, 762 are still unsatisfiable, and the port says the same for each. LS4 gets temporal formulas with `sometime` for `always`, without a `next`, with another name or a negation: of 1,009 it finds 589 satisfiable, and so does the port. The port never says "unsat" where the original does not.

Damaged files: 600 files in which a few bytes are changed, missing, or doubled, also into bytes that are no text. With and without the options of the proof manager all are the same, error messages included.

Recorded calls: a recording of 24 December of what the proof manager and its port send to the original provers, and what these answer: 7,850 different calls of Z3 and 358 of LS4. For the 7,475 calls of Z3 that ended, and for all of LS4, the port prints what was recorded. The other 375 were stopped at the time limit of the recording, 8 to 20 seconds; with an `rlimit` of 3 million in its place the port prints the same as the release for each.

Time: 99 of the files, one in 95, take 1.07 times as long as with the release, and 100 others 1.01 times. The short ones, below 0.02 seconds, take 0.82 times; the eight that take 0.1 seconds or more take between 1.04 and 1.11 times. This is processor time, the best of three runs one after the other, on a machine that others used too. The 277 long questions from above took 1.08 times as long by the clock, with other runs beside them. The checks of every access are about 15 percent of the time.

What is ported was found by a run of the original on all these files, with all logics: each source file that it uses is ported whole, and others that close gaps in them, 661 files with the headers they need. No file of the proof manager reaches the rest: optimization, the newer solver `sat.smt=true`, `smt.threads`, local search, the engines for Horn clauses besides Spacer and Datalog, input in other formats, and commands that ask for a tactic by its name (24 of the 123 tactics are not there, and the port calls their names unknown). A function outside of the ported files stops the program with its name; there is no answer then. In the generated code there are 71 such functions (`z3/gen/absent.blood`), and none of them does anything but that. A call through an object or a pointer for which there is no function stops as well. The time limit `-T:` is not ported; `-t:` and `timeout=` work.

Z3's own regression tests, `regressions/smt2`, `mcsat_smt2`, `qsat` and `smt2-debug` of [z3test](https://github.com/Z3Prover/z3test) at b11c3a39, use much of what the proof manager does not. Of 1,042 files 924 are the same, 102 stop with the name of what is missing (91 of them optimization), 6 stop because they want threads, 9 ask for one of the 24 tactics, and one is too long for both. With the statistics one more is different, `t133.smt2`, where the original's number of conflicts depends on what was in its memory before.

Horn clauses: `tests/horn.cpp` writes random ones over whole numbers, texts, sequences, arrays and bit vectors, because no other test comes to the place of the mistake above. With seed 1 and an `rlimit` of 3 million all 600 are the same: 333 satisfiable, 232 unsatisfiable, 35 without an answer. The version before the fix is different in 242 of these 600, and its answer in 16.

**Whole proofs.** On 25 December the same 607 modules were proved twice, once with the original provers and once with these two, one right after the other. The proof manager was its port in `ocaml/` both times, with its port of Zenon and without Isabelle, so what needs Isabelle fails on both sides. All 607 exit codes are the same, and of 31,775 obligations 31,740 are the same in everything: status, prover, method and reason. The other 35:

- 32 are in `tcp_proof.tla`. There the proof manager itself needs seconds to prepare an obligation, and on a busy machine it stopped that before any prover saw the question ("internal timeout"), 18 times with the original provers and 14 times with these. For 27 of them Zenon then found the proof. For the other 5 it did not, so they have another status: 4 were proved only with these provers and 1 only with the original ones. With `--stretch 10`, ten times as long for everything, all 4,540 obligations of this module are proved, or trivial, with the same prover on both sides.
- 3 are questions close to the limit of 5 seconds. All three were proved both times, but on one side by Zenon, because Z3 was too late: twice with the port and once with the original. Asked again with ten times the limit, Z3 proved all three on both sides, in 4.2 to 6.0 seconds.

With the original proof manager (measured on 23 December, with the port in Clang's order): 159 modules with 8,353 proof obligations, once with the original provers and once with these two. 8,350 obligations have the same status. The other three take the original 4.4 to 6.4 seconds and the port a little more, and a prover gets about 5: when they are repeated, now one is in time and now the other. That was with 413 files of Z3; 44 of the modules again with all 661: 2,266 obligations, all with the same status. With `--smt-logic` and one of QF_LIA, AUFLIA, ALL and QF_BV for eight modules each: 512 obligations, all the same.

## Whether something got lost

A program that gives the same answers can still lack a check that never fires on good input. So the translation itself is counted.

**Where the counts begin.** There are three, and all begin at Clang, not at something that the translator has made first.

The first one begins at the source files. `tests/audit.cpp` compares the Blood code with the code that Clang itself makes of the same files without optimization; the translator has no part in that. The files have to come in the order of their names, as `*.bc` gives them: a small function of a header can call a function that each file has for itself, and then the port has only the call that the first file makes. It goes function by function (84,508 in Z3, 665 in LS4) and prints every call, `throw`, handler or text that is there less often in Blood. Assignments and statements leave a mark in the text and have to arrive with it.

| | LS4 | Z3 | in Blood |
| --- | ---: | ---: | --- |
| calls of functions | 3,412 | 491,231 | all but 853 in Z3. 243 are assignments of pairs, whose bytes the port copies at once. Of the other 610 nobody uses the result, and Blood's compiler knows that these functions change nothing, because they get no memory that they could write to, and that no exception comes out of them |
| calls through pointers and tables | 133 | 4,563 | all; 2 and 1,545 of them are direct, because only one function of the program can be meant |
| `throw` | 18 | 2,235 | all |
| handlers | 2 | 210 | all but 8, which stand around code that throws nothing |
| calls that only a passing exception comes to, mostly destructors | 83 | 39,414 | all but 23 and 10,579, where none passes |
| texts | 683 | 24,990 | all |
| assignments, `++` and `--` | 1,824 | 187,130 | all but 3, which Clang says are never reached, and 2 in the handlers from above |
| `if`, loops, `switch`, `goto`, `return`, `try` | 2,360 | 395,644 | all |

The second one begins at the syntax tree as Clang's parser leaves it. `translator/audit.cpp`, which runs when `TRANSLATOR_AUDIT=1` is set, walks the tree with Clang's own visitor. For everything in it that can run, also what the source does not show, such as implicit conversions and default arguments, it asks whether the translation came to it. A number has to stand in the text of its function too, with the value that Clang computes. Functions of headers count in each file that uses them:

| | LS4 | Z3 | |
| --- | ---: | ---: | --- |
| calls | 3,694 | 758,069 | all |
| constructors | 592 | 119,242 | all |
| `new` and `delete` | 47 | 14,406 | all |
| temporaries with a destructor | 3 | 29,269 | all |
| `throw` | 34 | 5,739 | all |
| handlers | 2 | 248 | all |
| implicit conversions | 1,489 | 369,968 | all |
| conversions in the source | 533 | 101,174 | all |
| reads of a place | 8,634 | 901,845 | all |
| members and elements | 4,134 | 508,428 | all |
| operators | 5,772 | 552,560 | all but 3 `++` of loops whose body always leaves |
| default arguments, default values of members | 2 | 12,379 | all |
| numbers | 3,149 | 337,413 | all, and their value is in the text |
| other constants, such as texts | 1,030 | 208,996 | all |
| labels of `case` | 7 | 10,717 | all but 3 that stand beside `default:` |

The third one asks whether what is there means the right thing. In Blood a class is a number, and so is a function in a table; a wrong number is no loss, so the two counts above did not find the mistake with the two numbers. `tests/audit.cpp` gets it from Clang as well: with `-flto -fvisibility=hidden -fwhole-program-vtables` Clang writes down which class each virtual call and each table is for. What a number means in Blood is not taken from the translator but from the places where it stands, and one class must have one number everywhere.

| | LS4 | Z3 | |
| --- | ---: | ---: | --- |
| `dynamic_cast`, `typeid` | 0 | 90 | each asks for the class that Clang asks for |
| `throw` and handlers | 20 | 2,374 | the same |
| virtual calls | 5 | 4,261 | each can come to the same functions |
| tables of virtual functions, their entries | 8, 45 | 1,394, 17,271 | the same |
| places that put a table into an object | 16 | 3,066 | the same table |
| numbers in the functions that look one up | 28 | 7,070 | each calls what the number stands for |
| a class that is asked for, and a class of an object | 18 | 165,304 pairs | the same part of it, or none; for 460 more the sources do not say |
| uses of a global variable, or of a function as a value | 196 | 5,239 | the same ones |
| global variables that begin with a value | 16 | 181 | the same 115 and 23,926 bytes, with the same addresses in them |

With the translator from before the fix it reports the two casts, the two functions that use their result, and the three small classes with one name, and ends with 1. To see what it can find, single numbers in Z3's Blood code were changed, 15 of each of eleven kinds, and it found all 165.

**A loss on purpose.** `TRANSLATOR_LOSE=throw:3` makes the translator forget the third `throw` of each file at its first look at the tree, and there are 13 more kinds of losses: calls, assignments, `delete`, handlers, `if`, `return`, variables, constants, conversions, default arguments, operators, objects and places. Each of 701 such losses in LS4 was looked for:

```
TRANSLATOR_LOSE=throw:3 TRANSLATOR_AUDIT=1 /tmp/translator all cpp/ls4/translate.txt <LS4 sources> /tmp/units
grep -h "LOST\|on purpose" /tmp/units/*.audit
```

696 are found. The other five forget the 0 of `while (0)`, and a lost number is replaced by 0, so nothing changes. The first try found only 590 of 638: the count took the initializers of constructors for code that never runs. That hid a mistake: when the initializer of an empty base class does something, as in `: Rule(f())`, it was left out. Neither Z3 nor LS4 has such a place, and the random programs below now have it.

`UNREACHABLE()` and `VERIFY()` are among the calls. `SASSERT` is nothing in the release build of the original either.

`tests/random.cpp` writes random programs in which nearly every operand, argument, index and condition prints something, changes something or throws. GCC with `-O0`, GCC with `-O3` and the port have to print the same:

```
clang++ -std=c++17 -O1 cpp/tests/random.cpp -o /tmp/random
/tmp/random /tmp/T/src 100 1 cpp/runtime                 # 100 programs in one, with seed 1
g++ -march=x86-64 -std=gnu++20 -fwrapv -w /tmp/T/src/main.cpp /tmp/T/src/p{0..99}.cpp -o /tmp/T/original
/tmp/translator all /tmp/T/src/translate.txt /tmp/T/src /tmp/T/units
(cd /tmp/T/src/blood && blood build --dev -o ../../port)
/tmp/T/original 7; /tmp/T/port 7                         # the program p7
```

3,000 programs, written on 24 December, print 5,775,088 lines, and the port prints the same as GCC 14.4 with `-O0` in all of them. With `-O3` one of the 3,000 prints something else: when a loop ends with `if (x >= 0.0) break;` and GCC 14.4 or 15.2 knows that `x` is NaN, it takes the comparison for true, with `-O2` and `-O3`. The port says no, like GCC without optimization. Z3 names a NaN in one place that is ported, `nlsat/transcendental_eval.cpp`, as the value of an operation that does not exist. With `-O2` GCC 14.4 compares it with nothing there; with `-O3` it compares it with itself, in `std::min` and `std::max`, where the result is NaN either way. LS4 names none.

Since 25 December the programs also share classes: templates that one file instantiates by hand, under names that mean something else in other files, and classes with the same name in different files, functions and namespaces. These are made, thrown, caught and cast across files. With the translator from before the fix such a program did not even build. They found one more mistake of the translator: in `f(a++, g())` GCC calls `g()` first, so when `g()` throws, a handler in the same function still sees the old `a`; in the port it had changed already. That is corrected, and `runtime/tests/arguments.cpp` has 15 expressions of this kind. The code of Z3 and of LS4 is the same with and without the correction, so neither has such a place. With it, 3,000 of these programs print 5,393,938 lines, the same as with GCC, with `-O0` and with `-O3`.

On 25 December three more mistakes of the translator were corrected, all in assignments whose right side changes what the assignment itself reads:

- `*p = {f(), g()}` and `*p = (f(), g())`, when `f` or `g` moves `p`: GCC takes the place on the left before the list, and in the second case between `f` and `g`. The port took it last in both.
- `*p = f()` for a `std::pair`, or for a class with a constructor and unused bytes at its end: there GCC takes the place last, the port took it first.
- `x = {++i, i}`: GCC reads a variable in the list when the whole list is evaluated, the port read it at its turn.

They were found by hand, because the random programs had no such place. Now they have: 45 of 100 came out wrong with the translator from before, and with the new one 5,000 programs (seeds 1501 to 1530 and 1601 to 1620, 13,748,839 lines) are the same as with GCC, with `-O0` and with `-O3`. In the generated code 183 functions of Z3 and 17 of LS4 changed, but only because a detour through a temporary object is gone: a program compared the reads and the calls of these functions, and no read moved past a call that writes. So neither Z3 nor LS4 has a place where this could be noticed.

Two more came up on the same day, in `switch`. A `break` as the last statement of a block with labels (`case 1: { again: a(); if (b()) goto again; break; }`) left only the loop that the translator makes for the labels, or was lost, so the block ran forever. And a `case` inside of a block (`case 1: { a(); case 2: b(); }`) stopped the translator. Both are corrected, `runtime/tests/lang.cpp` has them, and the random programs write them. Neither program has the first form: the Blood code of Z3 and LS4 is byte for byte the same with and without the correction.

The random programs then found one more: when the compiler knows the condition of a `?:`, as in `*p = (sizeof(T) > 1 ? f() : g())` or `(true ? n : 0) + f()`, GCC forgets the other side before it looks at the order, and the port did not. The same test showed that in `(c ? *p : *q) = f()` GCC calls `f` first, and that a function of the program with the name `f` or `a0` that is called through a pointer stopped Blood's compiler. All three are corrected. Z3 has five places with a known condition in a sum or an assignment, and none where the order can be noticed; neither program assigns to a `?:`. The Blood code of both is again byte for byte the same.

The programs and the counts found mistakes that no comparison of answers had shown. In the translator: places and arguments that were evaluated twice, too early or not at all, parts of half-built objects that were not destroyed when an exception came, two variables that got the same name, a variable whose memory was used again although a reference still pointed to it. In the runtime: NaN as an unsigned 64-bit number, and an exception that counted as thrown before its object was built. Five kinds occur in Z3: 87 places in which an index was looked up twice, small objects that were read before the next argument was evaluated, five half-built objects, one call whose result nobody uses (`get_value(v).is_rational()`, where `is_rational` is static), and one pair of names. The second kind occurs in LS4 too. The answers are the same with and without these mistakes, in all files.

`runtime/tests/` has programs that print what the C++ language and its library do. `arguments.cpp` (in which order what is evaluated), `assignments.cpp` (the same for assignments, 877 lines), `lang.cpp` and `std.cpp` print the same when they are compiled with GCC 14.4 and its library and when they are translated to Blood. `order.cpp` prints how often the library makes, copies and moves its elements. All five print the same as with the library of GCC 13.3; three lines of `order.cpp` are not like in 14.4.

## In which order things happen

Two operands of one expression can depend on each other: one reads a variable that a call in the other one changes. Then the order decides, and C++ leaves it open. So the order was compared with GCC's own code for the same files (g++ 14.4.1, `-O0`), not only with random programs:

- **The order of the calls.** On 81,969 lines of Z3 and 431 of LS4 more than one function is called, in all functions together. In the port they come in the same order wherever two of them could notice it. On 7,352 of these lines in Z3, and on 16 in LS4, Clang has another order than GCC and it could be noticed.
- **When a variable is read.** In LS4 there is no place where a variable, field or element is read beside a call or a change that may write it. In Z3 there are 661 by the types alone, 50 of them in sums and comparisons; nearly all are harmless, because the call does not really write that object. 511 were compared by a program and 111 by reading both codes, and the port reads at the same moment as GCC. In 37 the variable is not in memory in the port, so no call can change it; one is in a function that is not ported, and one in a header of the port itself. Two of them were different until 24 December 2026 (`math/ff/ff_unique.h`, lines 493 and 707, names of a structured binding); no result was wrong because of it.
- **Sums that are stored in a smaller type**, such as `short a = g + f()`: GCC calculates them in the smaller type and can then read `g` earlier. LS4 has no such place with a call, Z3 has two, and their calls change nothing.

What is still different from GCC, and does not show in Z3 or LS4:

- In `T &r = v.data[i]; r = f();` the place is fixed before `f` is called. When `f` changes `v.data` and `T` has 8 or 16 bytes, GCC 14.4 and 15.2 with `-O1` to `-O3` read `v.data` after the call and write to another element. The port writes to the right one, as GCC does without optimization. For `p[i] = f()` and `std::move(a[i]) = f()` GCC's order depends on the size of the class and on the optimization, and the port takes the place before the call. Z3 and LS4 have no such place, by two searches. In the code that GCC 14.4 makes of them at the end, with `-O2` and `-O3`, there are about 2,000 calls whose result goes straight to memory. None of them has an address with a value that was loaded before the call in the same stretch without a branch, and in small tests GCC moved a load only within such a stretch. And no assignment has a right side that changes what the place on its left reads: by the types alone 15 places in Z3 could be such, but there the left side reads a variable of the function itself, or in one place an entry of a table, and the calls on the right do not come to either. GCC 13.3, with which the release was built, was not at hand for this.
- GCC rearranges some sums. `-a() + b()`, `-n + b()` and `a() + (b() ? x : x)` run `b` first, `-(a() - b())` does so with whole numbers, and with unsigned ones `a() - (b() - c())` runs `a`, `c`, `b`. In `n + 1 + f()`, when `f` changes `n`, GCC adds the 1 at the end and reads `n` after the call. A comma in a sum or comparison, `(f(), n) + g()` or `n == (f(), 1)`, moves out in front of it or stays, depending on the operator. The port runs all of these from left to right, except that a variable alone is read last. Z3 and LS4 have no sum, comparison or assignment with a comma in it.
- When the destructor of a temporary object throws while a variable gets its value, GCC destroys the new variable, and Clang and the port do not. Z3 has one destructor that may throw, `~lemma_builder`, and never uses it for a temporary object.
- Some returned objects are built where the caller wants them, while GCC moves them there once more. In the classes of Z3 for which that happens a move only hands over a pointer.
- LS4's assertions say the same condition, file and line as in the original, all 201. The whole message is the same for the 105 in `aiger.c`; in the C++ files most differ in how the compiler writes the name of the function (`[T = int]` for `[with T = int]`) or in the path (`mtl/Vec.h` for `../mtl/Vec.h`).

## What happens at the edges of the port

A function that is not ported is there by name only. It calls `rt.absent`, which writes `not ported: ` and the name to the error output and ends the process at once, with exit code 134. That is not an exception, so no handler of Z3 can catch it and go on, and nothing is printed after it. Z3 prints the answer to a question after its search, so a question whose search comes to such a function gets no answer at all. The 71 functions can never turn into `unsat`, nor into `sat`. `tests/audit.cpp` checks that each of them has nothing but that call. A thread ends the program in the same way, with exit code 3.

- 102 of Z3's regression tests come to such a function. In all 102, what the port printed until then is the beginning of what the original prints. The 6 that want threads print nothing.
- The proof manager takes such an end for a failure. With a program in Z3's place that prints this message and exits with 134, the original proof manager reports all 240 obligations of 13 modules that Z3 proves otherwise as failed, and none as proved.

Three more things are different:

- Ctrl-C: Z3 answers `unknown` and ends with exit code 0, the port ends at once, by the signal. The proof manager sends SIGHUP, and there both end at once.
- `-p`, `-pd`, `-pm`, `-tactics`, `-simplifiers` and `(help-tactic)` list what there is in another order, and without what is not ported: 24 of the 123 tactics, 13 of the 44 simplifiers and two of the 23 groups of parameters (`rcf` and `sls`).
- With a core dump switched on, the reserved memory is not part of the dump.

It also ends without an answer when a check of Blood fails, for example for an address outside of the memory, or when the memory runs out (`blood trap`, exit code 101), at a call through an object or a pointer for which there is no function, and at the exceptions of the seven functions in `z3/translate.txt` (134). A command that asks for one of the 24 missing tactics gets an error line instead of an answer.
