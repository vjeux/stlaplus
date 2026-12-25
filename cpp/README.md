# The provers that are written in C++

The proof manager of TLA+ starts other programs to do its proofs. Two of them are written in C++, and this directory has their ports to Blood:

- `ls4/`: [LS4](https://github.com/quickbeam123/ls4) 1.0, for temporal logic, with the patch that tlapm applies. The proof manager runs `ptl_to_trp -i FILE | ls4`.
- `z3/`: [Z3](https://github.com/Z3Prover/z3) 5.4.1, everything that a file of the proof manager can reach. It runs `z3 -smt2 -v:0 AUTO_CONFIG=false smt.MBQI=true FILE`.

**Known mistake, found on 24 December 2026, a fix is being tested:** two classes of Z3, `smt::theory_arith<mi_ext>` and `smt::theory_arith<i_ext>`, have two numbers each in the port, because Clang prints their names differently in the file that instantiates them by hand. A `dynamic_cast` to them in `arith_value::init` therefore always fails, and Z3 does not see the bounds that its old arithmetic solver knows. This changes the search, not what counts as a proof: it concerns `smt.arith.solver=2` and the logics for which Z3 takes that solver itself, not the options that the proof manager uses by default. It was found with Z3's own regression files: in 3 of 1,042 the statistics differ from the release while the answer is the same. Horn clauses with strings or sequences reach it too, and there the answer can be another one: in 3 of 24 random problems with an `rlimit` the port said `unsat` and the release `unknown`, and with a higher limit both say `unsat`. The comparisons below did not show it.

## What is where

- `translator/` reads the syntax tree that Clang makes of a C++ file, with all types resolved and all templates filled in, and writes Blood.
- `runtime/` is written by hand: `*.blood` is memory, exceptions and the C library; `include/` has the parts of the C++ standard library that the programs use, written for this project to behave like the ones of GCC.
- `ls4/` and `z3/` have one Blood file for each source file, with the same names, order and comments, and `gen/` for what belongs to no file: tables of virtual functions, strings, dispatch, and the functions that are not ported. `cxx/` comes from `runtime/include`, `runtime/` is a copy of the hand-written part.

## How the C++ is represented

- Memory is one array of bytes. A pointer is an index into it, objects have the same layout as in C++ on x86-64, and every access is checked against the end of the array.
- A function gets the memory as `mem`, and the end of the free stack as `sp`. `mem.u32(p, place)` reads a field of the object at `p`, `mem.set_u32(p, place, v)` writes it. Only locals whose address is needed lie on that stack (`fp`), all others are Blood variables. Functions that need neither do not get them.
- Small classes that are nothing but one number, such as `Lit`, are that number outside of memory.
- `x.f(y)` is `X.f(x, y, ...)`. Overloads have their parameter types in the name. Each instance of a template is a function of its own.
- Destructors are `defer`. A C++ exception is the failure `Ex`; a function that cannot throw does not have it. `z3/translate.txt` names seven functions whose exceptions cannot come up in this program, for example when a vector gets longer than 4 GB. They stop it with a message instead, and more than half of all functions then cannot fail.
- A virtual call is a `match` on the number in the object's table (`gen/dispatch.blood`).
- C++ leaves it open in which order the arguments of a call are evaluated, and where two arguments both make something new, the program goes on in another way. The port follows the original that people on Linux run: the release of Z3 for Linux is compiled with GCC 13.3, and the Makefile of LS4 takes `g++`. GCC evaluates the arguments from right to left, Clang from left to right; `runtime/tests/arguments.cpp` shows the details. Until 24 December 2026 the port followed Clang. The release of Z3 for macOS is compiled with Clang, so it can take another path in a few files. It was not run for this. The port in Clang's order took another path than the Linux release in seven of the 9,497 files below with the options of the proof manager, and in nine without options; it never gave another answer.
- The memory goes from function to function as a slice by value, in two registers: `move mem` says that a function may write, `mem` that it only reads.

## Build

You need Linux on x86-64, Clang, LLD and Blood 0.0.22.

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

## How it is checked

`tests/compare.cpp` runs an original and its port on the same files and compares what they print, on both outputs, and their exit codes. For Z3 it adds `-st`, so that the statistics of the search are compared too: conflicts, decisions, instantiations, the count for `rlimit` and the others. The times are left out, and three statistics in which the port differs from the original: `memory`, `max-memory` and `num-allocs`. "The same" below means: the same except for these. The files for Z3 are those that the proof manager keeps with `--debug tempfiles`, from its own tests, examples and library, the TLA+ examples and the community modules.

**Memory.** The port has a C++ library of its own. It asks for other blocks than GCC's library, and some of its objects are smaller. In 476 runs (238 files, with and without the options of the proof manager, `rlimit` of 2 million) `memory` is within 0.5 percent of the original, `max-memory` within 1.5 percent, and `num-allocs`, the number of allocations, is between 0.70 and 1.20 times the number of the original. None of the three changes from run to run.

Z3 looks at its memory in some places. When the memory is close to a limit, one of the two programs can give up while the other goes on. That happens with the options that set a limit (`-memory:`, `memory_max_size`, `memory_high_watermark`, `memory_max_alloc_count`, `max_memory`): 330 files with limits from 12 to 32 MB and from 20,000 to 500,000 allocations are 17,820 runs, and 53 of them are different. In 24 the port says "unsat" and the original gives up, in 2 it is the other way round, and in 27 both say "unknown" and one of them, mostly the port, prints one message about the memory more. There is no "sat" against "unsat". Without such an option it could happen in the logics whose strategies have limits of their own, such as QF_NIA (20 and 100 MB), QF_NRA (30, 80, 300 and 600 MB) and QF_BV (300 MB), but none of the files below shows it.

**The originals.** For Z3 it is the program of the release, `z3-5.4.1-x64-glibc-2.39.zip`, which the proof manager downloads on Linux. For LS4 it is what the proof manager builds: release 1.0 with its patch, `cc -c aiger.c` and then `make` without a target in `core`. That is LS4's standard version, `-O3` with the assertions on (`-D DEBUG`), so the port has them too. (`make r` leaves them out.) It was built with g++ 14.4.1, once for plain x86-64 and once for x86-64-v3, which some systems take by default and which has an instruction that multiplies and adds with one rounding. The port prints the same as both.

**The allocator.** Z3 adds up the sizes of its memory blocks as the allocator rounds them, and some of its tactics give up when the sum gets too large. So another allocator, for example one from `LD_PRELOAD`, can change what Z3 does. All comparisons here ran with the `malloc` of the GNU C library 2.39, without `LD_PRELOAD`. The port rounds like that library since 24 December 2026; before that, 184 of the 330 files with the logic QF_NIA had another `rlimit-count`, because a tactic with a memory limit gave up earlier, and the first check of this had missed it.

LS4: the same modules give 505 temporal formulas, 434 of them different, and all are the same. So are 1,009 broken ones, and 7,997 of 8,000 runs on random formulas and on random files in AIGER, the other format that LS4 reads; one in ten of these is damaged, and five stop at an assertion, with the same message. The other three do not end within 400 seconds in either program. The port needs 1.24 times the time of the original on the 14 largest formulas and 1.16 times on every fifth. Compressed AIGER files are missing.

Z3: the proof manager writes 9,497 different files for these modules. With an `rlimit` of 12 million, which is a few seconds of work, all come to an end, and the port prints the same as the release for each: 40 satisfiable, 289 unknown, 9,167 unsatisfiable, and one file that asks nothing. Without any options, so that Z3 chooses its strategy itself, all 9,497 are the same again: 40, 315 and 9,141.

In 600 of the files a random `rlimit` stops the search early: the port stops at the same place, and everything it prints is the same.

The proof manager writes the logic UFNIA into its files, or the one after its option `--smt-logic`, and Z3 chooses its strategy by that name. 330 files with each of 121 names are 39,930 runs, with an `rlimit` of a million: 39,910 are the same, and 20 (10 with BV, 10 with UFBV) take more than 100 seconds in both. 28,223 of the answers are "unsat", 7,095 "sat" and 4,592 "unknown". Two of the names, `S` and `SAT`, Z3 itself ignores with a message, and so does the port. Most files say "unknown" with HORN, because they are not Horn clauses.

Broken obligations: `tests/broken.cpp` drops or negates an assumption, changes a number, flips a comparison, swaps arguments, writes `or` for `and`. Of 1,200 such files (with an `rlimit` of 3 million) 23 are satisfiable, for 415 Z3 does not know, 762 are still unsatisfiable, and the port says the same for each. LS4 gets temporal formulas with `sometime` for `always`, without a `next`, with another name or a negation: of 1,009 it finds 589 satisfiable, and so does the port. The port never says "unsat" where the original does not.

Damaged files: 600 files in which a few bytes are changed, missing, or doubled, also into bytes that are no text. With and without the options of the proof manager all are the same, error messages included.

Recorded calls (measured on 23 December, with the port in Clang's order): 9,951 different calls of Z3 by the ported proof manager. For 9,540 the port prints the same as the original did, 378 take longer than the limit in both, and 33 did so only in the recording.

Time: 99 of the files, one in 95, take 1.07 times as long as with the release, and 100 others 0.97 times. The short ones, below 0.02 seconds, take 0.8 times; the 16 longer ones take between 0.95 and 1.24 times. The checks of every access are about 15 percent of the time.

What is ported was found by a run of the original on all these files, with all logics: each source file that it uses is ported whole, and others that close gaps in them, 661 files with the headers they need. No file of the proof manager reaches the rest: optimization, the newer solver `sat.smt=true`, `smt.threads`, local search, the engines for Horn clauses besides Spacer and Datalog, input in other formats, and commands that ask for a tactic by its name (24 of the 123 tactics are not there, and the port calls their names unknown). A function outside of the ported files stops the program with its name; there is no answer then. In the generated code there are 71 such functions (`z3/gen/absent.blood`), and none of them does anything but that. A call through an object or a pointer for which there is no function stops as well. The time limit `-T:` is not ported; `-t:` and `timeout=` work.

Z3's own regression tests (measured on 23 December, with the port in Clang's order) use much of what the proof manager does not: 924 of 1,042 files are the same, 105 stop with the name of what is missing (84 of them optimization), 12 ask for one of the 24 tactics, and one is too long for both.

With the original proof manager (measured on 23 December, with the port in Clang's order): 159 modules with 8,353 proof obligations, once with the original provers and once with these two. 8,350 obligations have the same status. The other three take the original 4.4 to 6.4 seconds and the port a little more, and a prover gets about 5: when they are repeated, now one is in time and now the other. That was with 413 files of Z3; 44 of the modules again with all 661: 2,266 obligations, all with the same status. With `--smt-logic` and one of QF_LIA, AUFLIA, ALL and QF_BV for eight modules each: 512 obligations, all the same.

## Whether something got lost

A program that gives the same answers can still lack a check that never fires on good input. So the translation itself is counted.

**Where the counts begin.** There are two, and both begin at Clang, not at something that the translator has made first.

The first one begins at the source files. `tests/audit.cpp` compares the Blood code with the code that Clang itself makes of the same files without optimization; the translator has no part in that. The files have to come in the order of their names, as `*.bc` gives them: a small function of a header can call a function that each file has for itself, and then the port has only the call that the first file makes. It goes function by function (84,145 in Z3, 665 in LS4) and prints every call, `throw`, handler or text that is there less often in Blood. Assignments and statements leave a mark in the text and have to arrive with it.

| | LS4 | Z3 | in Blood |
| --- | ---: | ---: | --- |
| calls of functions | 3,412 | 490,382 | all but 607 in Z3: nobody uses their result, and Blood's compiler knows that these functions change nothing, because they get no memory that they could write to, and that no exception comes out of them |
| calls through pointers and tables | 133 | 4,563 | all; 2 and 1,541 of them are direct, because only one function of the program can be meant |
| `throw` | 18 | 2,235 | all |
| handlers | 2 | 210 | all but 8, which stand around code that throws nothing |
| calls that only a passing exception comes to, mostly destructors | 83 | 39,424 | all but 23 and 10,588, where none passes |
| texts | 683 | 24,984 | all |
| assignments, `++` and `--` | 1,824 | 187,122 | all but 3, which Clang says are never reached, and 2 in the handlers from above |
| `if`, loops, `switch`, `goto`, `return`, `try` | 2,360 | 395,167 | all |

The second one begins at the syntax tree as Clang's parser leaves it. `translator/audit.cpp`, which runs when `TRANSLATOR_AUDIT=1` is set, walks the tree with Clang's own visitor. For everything in it that can run, also what the source does not show, such as implicit conversions and default arguments, it asks whether the translation came to it. A number has to stand in the text of its function too, with the value that Clang computes. Functions of headers count in each file that uses them:

| | LS4 | Z3 | |
| --- | ---: | ---: | --- |
| calls | 3,694 | 757,441 | all |
| constructors | 592 | 119,043 | all |
| `new` and `delete` | 47 | 14,424 | all |
| temporaries with a destructor | 3 | 29,263 | all |
| `throw` | 34 | 5,739 | all |
| handlers | 2 | 248 | all |
| implicit conversions | 1,489 | 369,775 | all |
| conversions in the source | 533 | 101,360 | all |
| reads of a place | 8,634 | 901,372 | all |
| members and elements | 4,134 | 508,408 | all |
| operators | 5,772 | 552,496 | all but 3 `++` of loops whose body always leaves |
| default arguments, default values of members | 2 | 12,331 | all |
| numbers | 3,149 | 337,390 | all, and their value is in the text |
| other constants, such as texts | 1,030 | 208,957 | all |
| labels of `case` | 7 | 10,717 | all but 3 that stand beside `default:` |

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

The last 3,000 programs print 5,775,088 lines, and the port prints the same as GCC 14.4 with `-O0` in all of them. With `-O3` one of the 3,000 prints something else: GCC takes `NaN >= -0.0` for true there. The port says no, like GCC without optimization.

The programs and the counts found mistakes that no comparison of answers had shown. In the translator: places and arguments that were evaluated twice, too early or not at all, parts of half-built objects that were not destroyed when an exception came, two variables that got the same name, a variable whose memory was used again although a reference still pointed to it. In the runtime: NaN as an unsigned 64-bit number, and an exception that counted as thrown before its object was built. Five kinds occur in Z3: 87 places in which an index was looked up twice, small objects that were read before the next argument was evaluated, five half-built objects, one call whose result nobody uses (`get_value(v).is_rational()`, where `is_rational` is static), and one pair of names. The second kind occurs in LS4 too. The answers are the same with and without these mistakes, in all files.

`runtime/tests/` has programs that print what the C++ language and its library do. `arguments.cpp` (in which order what is evaluated), `lang.cpp` and `std.cpp` print the same when they are compiled with GCC 14.4 and its library and when they are translated to Blood. `order.cpp` prints how often the library makes, copies and moves its elements: there five of the 78 lines are like in GCC 15.2 and not like in 14.4. In Z3 and LS4 these vectors and tables hold numbers, texts, pointers and lists of numbers, so a copy more or less changes nothing but the use of memory.

## In which order things happen

Two operands of one expression can depend on each other: one reads a variable that a call in the other one changes. Then the order decides, and C++ leaves it open. So the order was compared with GCC's own code for the same files (g++ 14.4.1, `-O0`), not only with random programs:

- **The order of the calls.** On 81,969 lines of Z3 and 431 of LS4 more than one function is called, in all functions together. In the port they come in the same order wherever two of them could notice it. On 7,352 of these lines in Z3, and on 16 in LS4, Clang has another order than GCC and it could be noticed.
- **When a variable is read.** In LS4 there is no place where a variable, field or element is read beside a call or a change that may write it. In Z3 there are 661 by the types alone, 50 of them in sums and comparisons; nearly all are harmless, because the call does not really write that object. 511 were compared by a program and 111 by reading both codes, and the port reads at the same moment as GCC. In 37 the variable is not in memory in the port, so no call can change it; one is in a function that is not ported, and one in a header of the port itself. Two of them were different until 24 December 2026 (`math/ff/ff_unique.h`, lines 493 and 707, names of a structured binding); no result was wrong because of it.
- **Sums that are stored in a smaller type**, such as `short a = g + f()`: GCC calculates them in the smaller type and can then read `g` earlier. LS4 has no such place with a call, Z3 has two, and their calls change nothing.

What is still different from GCC, and does not show in Z3 or LS4:

- GCC rearranges some sums: `-a() + b()` and `a() + (b() ? x : x)` run `b` first, `-(a() - b())` does so with whole numbers, and with unsigned ones `a() - (b() - c())` runs `a`, `c`, `b`. The port runs all of these from left to right.
- When the destructor of a temporary object throws while a variable gets its value, GCC destroys the new variable, and Clang and the port do not. Z3 has one destructor that may throw, `~lemma_builder`, and never uses it for a temporary object.
- Some returned objects are built where the caller wants them, while GCC moves them there once more. In the classes of Z3 for which that happens a move only hands over a pointer.
- LS4's assertions say the same condition, file and line as in the original, all 201. The whole message is the same for the 105 in `aiger.c`; in the C++ files most differ in how the compiler writes the name of the function (`[T = int]` for `[with T = int]`) or in the path (`mtl/Vec.h` for `../mtl/Vec.h`).

## What happens at the edges of the port

A function that is not ported is there by name only. It calls `rt.absent`, which writes `not ported: ` and the name to the error output and ends the process at once, with exit code 134. That is not an exception, so no handler of Z3 can catch it and go on, and nothing is printed after it. Z3 prints the answer to a question after its search, so a question whose search comes to such a function gets no answer at all. The 71 functions can never turn into `unsat`, nor into `sat`. `tests/audit.cpp` checks that each of them has nothing but that call. A thread ends the program in the same way, with exit code 3.

- 105 of Z3's regression tests come to such a function. In all 105, what the port printed until then is the beginning of what the original prints.
- The proof manager takes such an end for a failure. With a program in Z3's place that prints this message and exits with 134, the original proof manager reports all 240 obligations of 13 modules that Z3 proves otherwise as failed, and none as proved.

Three more things are different:

- Ctrl-C: Z3 answers `unknown` and ends with exit code 0, the port ends at once, by the signal. The proof manager sends SIGHUP, and there both end at once.
- `-p`, `-pd`, `-pm`, `-tactics`, `-simplifiers` and `(help-tactic)` list what there is in another order, and without what is not ported: 24 of the 123 tactics, 13 of the 44 simplifiers and two of the 23 groups of parameters (`rcf` and `sls`).
- With a core dump switched on, the reserved memory is not part of the dump.

It also ends without an answer when a check of Blood fails, for example for an address outside of the memory, or when the memory runs out (`blood trap`, exit code 101), at a call through an object or a pointer for which there is no function, and at the exceptions of the seven functions in `z3/translate.txt` (134). A command that asks for one of the 24 missing tactics gets an error line instead of an answer.
