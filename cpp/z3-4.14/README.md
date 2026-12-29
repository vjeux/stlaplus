# Z3 4.14.1, the library that Apalache uses

[Apalache](https://github.com/apalache-mc/apalache) 0.63.0 asks [Z3](https://github.com/Z3Prover/z3) 4.14.1 through its Java classes. This directory is that library in Blood, translated from the sources of the release like [Z3 5.4.1 for the proof manager](../README.md), which says how C++ is represented and how the translation is checked. Only what is different here stands on this page.

- `api/`, `ast/`, `smt/` and so on have one Blood file for each of 690 source files (390,000 lines) with the headers they need, with the same names, order and comments. `files.txt` lists them in the order in which the original library is linked, because the variables of the files are set up in that order.
- `library/bridge.c` is what other programs call: a function `z3b_mkAdd`, `z3b_solverCheck` and so on for each method of Z3's `Native.java` that Apalache uses, with the same arguments, 106 in all. It is C, because it needs memory from the system and locks. `library/test.c` tests it.
- `replay/` is a program that plays back a log of Z3's calls, as `Z3_open_log` writes it, and prints the answers. Its reader is Z3's own (`z3_replayer.cpp`).
- `changed/` has the two files of Z3 that are not translated as they are, see below.

## Build

As a package of another program, `package.blood` of that program needs `deps: [Dep { name: "z3", source: .Path { path: "z3" }, allow_ffi: true }]`, and a file `workspace.blood` beside it `Workspace { members: [".", "z3"] }`, with this directory as `z3`. The functions of `bridge.c` are then there for an `extern service`. The program is about 4 percent faster than with a library of its own.

The program `replay`:

```
cd cpp/z3-4.14
blood build --lto thin --pgo use=z3.profdata -o replay
./replay LOG            # -a only the answers, -M models, -t times, -l MS a time limit for each check
```

To write the Blood code again you need the directory `src` of the release, after `python3 scripts/mk_make.py --build=build` there, which writes files with parameters and tactics:

```
cd cpp
translator all z3-4.14/translate.txt <Z3 sources>/src <directory for temporary files>
```

It runs on Linux on x86-64 and ARM, on macOS on both, and on Windows on x86-64.

## Contexts, threads and memory

**Each context is a Z3 of its own.** In the port, all that Z3 knows lies in one piece of memory, which every function gets. So `bridge.c` gives each context its own. Threads with a context each run side by side and share nothing. Two threads that use one context wait for each other; the original leaves that to the program. Closing a context gives its memory back.

**`interrupt` never waits.** It leaves a mark, and the Z3 that runs looks at it wherever Z3 asks whether it may go on. It then calls Z3's own function. On Linux the slowest of 20 interrupts took 1.0 ms, and 1.5 ms with the original. On four other machines it was between 0.9 and 2.4 ms, and 18 ms on a Mac with an Intel processor.

**Memory comes when it is touched.** A context gets addresses for three quarters of the machine's memory. Linux and macOS give memory for them when somebody touches a place. Windows does not, so there `bridge.c` does it in an exception handler.

**Full memory is an error, as in the original:** the call gives error 7, "out of memory", the context can be closed, and new ones work. 1 MB is kept back for the exception that says so. The original ends the program when the memory ends in a function of the C++ library; the port gives the error there, too.

**An access through a null pointer ends the program,** as in C++, because the first 16 KB are forbidden. On a system with pages of 64 KB they are not.

## What is different from the original

**Time limits.** In the original a thread waits until the time is over. In the port there is no other thread: whatever can be stopped looks at the clock from time to time (`changed/util/scoped_timer.cpp`, `rlimit.h`) and then calls the original's handler. Z3 has a switch for programs without threads, `POLLING_TIMER`, but with it the limit of one check still counts in the next ones, also with Z3's own code. In a run of Apalache with a limit of one second for each of 7,145 checks, none longer than 0.2 seconds, 17 to 28 of them ended with "unknown". Here none does. In 17 logs with limits of 1, 10, 100 and 1,000 ms no check ends before its limit, and the latest 20 ms after it (90 ms in the original).

**Threads inside of Z3** (`smt.threads`, `smt.sls.enable`) do their work one after the other, the youngest one first, and Z3 is told that the machine has one processor. With `smt.threads` the output is that of the original on such a machine.

**Where the original crashes:**

- `nlsat.max_memory` and the like, for a module that has no such parameter, and `pp.max_depth`, crash the original while it writes its message. The port says "unknown parameter".
- Z3 4.14.1 can crash when a solver is deleted, in `smt::context::undo_mk_enode`: 4 of 606 runs with other random seeds do. The port ends at the same place, with a message. 4.15.0, 4.15.1, 4.15.3, 4.15.4, 4.15.8, 4.16.0 and 5.4.1 crash there with the same four.

**What is missing:** 116 functions. They stop the program with `not ported: ` and their name on the error output, and exit code 134, so none can turn into an answer. 70 are functions of the interface: optimization (`Z3_optimize_*`), real closed fields (`Z3_rcf_*`), and quantifier elimination. Among the others are the newer solver (`sat.smt` and `sat.euf` as global parameters) and four tactics. Apalache's option for Z3's parameters does not lead there: it sets those of the solver, and there Z3 itself does not know `sat.smt` and `sat.euf`.

## How it is checked

**Recorded runs.** Apalache with the original library and `Z3_open_log` gave 511 logs, from its own tests, its benchmarks and the models of tlaplus/Examples that are made for it: 320 million calls of Z3 and 20,773 checks. The port prints the same for each: answers, 23,726 values of models, and after every check Z3's statistics, such as conflicts, decisions, simplex steps and `rlimit`; only times, memory and the number of allocations are left out. For 509 of them this also holds with 512 KB of stack for the thread that calls. 602 of 606 runs with other random seeds are the same, and 4 crash at the same place.

**Parameters.** Each of Z3's 238 parameters for a solver, and those of its modules, with other values than the usual ones: 578 settings with 40 logs each are 23,120 runs. All are the same except for the places named above and for limits of a few milliseconds, where the original is not the same twice either.

**The translation.** All three counts of [the other port](../README.md#whether-something-got-lost) are clean for these files: nothing is lost, and each class, virtual call and variable is the right one.

**The bridge.** `test.c` prints the same as over the original library: 32 threads that open and close contexts, errors and their texts, interrupts, a time limit, parameters set before and after a context.

**Systems.** 40 of the logs and `test.c` give the same output on Linux with an ARM processor, on macOS 26 and 15 with Apple's, and on macOS 15 with Intel's.

**Time.** 16 long logs take between 1.10 and 1.14 times as long as with the original library, on two machines. All of it is the checks of the memory: without them it would be 0.99 times. They stay, because a mistake then ends the program instead of turning into a wrong answer. One check for a whole object instead of one for each access was tried in two forms. They are 4 and 6 percent slower, and the machine code has more checks than before, not fewer.
