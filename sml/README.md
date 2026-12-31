# Isabelle, as far as the proof manager uses it

The TLA+ proof manager `tlapm` checks proofs with [Isabelle](https://isabelle.in.tum.de), which is written in Standard ML
and runs on [Poly/ML](https://polyml.org). This directory has the part of Isabelle2025 that it needs in Blood, without an ML
compiler. It is a part of the `tlapm` in this repository, which asks it in memory instead of starting a process, and a program of
its own that does what the original `tlapm` starts Poly/ML for.

> **Take commit `1f44ff01` or a later one.** The versions before it, up to 24 December 2026, are wrong in two ways that matter for proofs.
> The translator had lost 46 calls that raise an error, ten of them in the kernel (`Thm.future_result`, `Thm.unconstrainT`), so they
> can accept something that Isabelle refuses. And it evaluated some arguments too early or too late, in 228 functions. What has been
> done to find everything of this kind is described under [Whether something got lost](#whether-something-got-lost). Still, this is a
> translation that was compared with the original, not a verified program: for a result that matters, let Isabelle check it, too.

| Directory | What | From | License |
|---|---|---|---|
| `basis` | the library of Standard ML | `basis` in Poly/ML 5.9.1 | `basis/COPYING` |
| `pure` | the logical framework Isabelle/Pure | `src/Pure` in Isabelle2025 | `pure/COPYRIGHT` |
| `tools` | the proof tools that the TLA+ theory loads: classical reasoner, blast, simplifier setup, induction | `src/Tools`, `src/Provers` in Isabelle2025 | `tools/COPYRIGHT` |
| `tla` | the ML code inside of the TLA+ theory | `isabelle` in tlapm | `tla/LICENSE` |
| `tables` | dispatch of unknown functions, constants, strings, places | written by the translator | |
| `main` | the program around it: builds the sessions, takes the command line | `main/main.ML`, written for this project | |
| `tests` | programs that show whether the translator keeps the meaning, most of them random | written for this project | |
| `runtime` | memory, threads, integers, files, exceptions, text of values | written by hand, after `libpolyml` in Poly/ML | |
| `isabelle` | what the program reads when it builds the sessions: the theory files of Pure and TLA+ and the ML files that they load, unchanged | Isabelle2025 and tlapm | `isabelle/COPYRIGHT`, `isabelle/src/TLA+/LICENSE` |

Not here: the other logics, the parts in Scala, the editor, the network, C functions, and ML code that nobody knew before. A theory with ML text of its own gets an error with that text; `writeln "..."`, which is what `tlapm` writes, works.

There is one Blood file for each ML file, with the same names, the same order and the comments. They are made by the translator
in `translator`, which is written in Standard ML. It does not read ML itself: a Poly/ML with a small change writes the typed
syntax tree of everything that it compiles, so the translator knows the type of every expression and what every name stands for.
The only C is `runtime/system.c`: the functions of the system for Linux and for Macs, with the same numbers on both, the threads,
whose stacks are larger than those of Blood, and what makes a question of another program out of this one, see
[As a part of tlapm](#as-a-part-of-tlapm).

## Use

```
blood build --lto thin --pgo use=isabelle.profdata -o stla_isabelle
./stla_isabelle --build isabelle --save tla.state
./stla_isabelle --image tla.state --theory Example
```

The second line proves everything in Pure and in the TLA+ theory (ten seconds) and saves all values into a file of 6 MB. The
file has no addresses and no code in it, and it belongs to the program that wrote it. The third line loads it and checks
`Example.thy`, which can say `theory Example imports Constant Zenon`.

This needs Blood 0.0.22, Clang 23 and LLD: with them the file `isabelle.profdata` was written, which says how often each function
ran in some typical proofs, so that the compiler knows what to make quick. The program takes a fifth to a third less time with these. Without them,
`blood build -o stla_isabelle` works, too, also with Clang 21. After a change, or for another version of Blood, it has to be made again:

```
blood build --lto thin --pgo generate -o stla_isabelle
export LLVM_PROFILE_FILE=%8m.profraw
./stla_isabelle -o threads=1 --build isabelle --save tla.state
./stla_isabelle --image tla.state -o threads=1 --theory Example      # and other theories
llvm-profdata merge -sparse -o isabelle.profdata *.profraw
```

The memory is one array of 4 GiB of addresses. With `ulimit -v` it is as large as that allows: two thirds of it, if that is less than
4 GiB. With 2 GB the third line works, and the second one, too. With less than 64 GB the stacks are smaller, a 64th for each thread: with 32 GB
two modules of 7 and 7.8 MB are refused here, while the original accepts the larger one. With less than about 24 GB the original
does not start. The limit for the stack (`ulimit -s`) makes no difference; it was tried down to 128 KB. What is not needed is never
touched: half of the 941 theories below need less than 0.1 GB, long proofs about 0.2 GB, and a module of 7 MB 2.5 GB. When the array
is full, the proof that needs so much is interrupted, as Poly/ML does it, but there it can have 16 GB before that happens. A
function that walks along a very long list does not ask for a collection on its way; if the array is used up in such a place, the
program ends with a message and exit code 1.

**Very large theory files.** 11.7 MB of text were tried and work, 15.6 MB do not: the program ends with an interrupt at the start,
since the function that takes a text apart calls itself once for each character, and the stack is too small for that. The original
checked files of 15.6 and 31 MB, with 5.6 and 10.7 GB of memory. The largest file that `tlapm` wrote for its own modules has 7 MB.

**Searches that need more than 4 GiB.** The original can have 16 GB for its objects, four times as much. Of the 118 theories for
which it needs more than a minute, eight are refused here because the memory or the stack is full, after 454 to 1,220 seconds (114
to 185 seconds before equal objects were put together). The original ran for an hour on each of them: five were refused there as
well, after 18 to 59 minutes and with 17.5 to 17.8 GB, since its memory was full, and three had not ended. So there is no proof from
it either, but it gets further. Each step of these searches needs more memory. With 8 GiB instead of 4 (tried with commit
`68b3bae0`) they were refused, too, after 98 to 482 seconds; so it stays at 4 GiB.

The original `tlapm` starts Poly/ML with two texts, and this program takes them as well:

```
./stla_isabelle --eval 'PolyML.SaveState.loadHierarchy ["Pure", "TLA+", "tla.state"]' \
    --eval '(use_thy "Example"; writeln "((TLAPS SUCCESS))")'
```

It loads only the last file of that list. So as `lib/tlapm/backends/Isabelle-install/poly/poly`, with the state in
`lib/tlapm/backends/Isabelle-install/heaps/Options`, it stands in for the original. The `tlapm` in this repository doesn't need such a
program: it only wants the state, as `heaps/Isabelle`.

More arguments: `-o NAME=VALUE` changes an option of Isabelle for what comes after it, `--facts FILE` writes all constants,
axioms and theorems, `--threads` checks the functions for threads, `--refusals` asks functions of the kernel for things that they
must refuse, `--options FROM TO` makes `etc/options.yxml` from `etc/options`.

## As a part of tlapm

The `tlapm` of this repository has this directory as a package (`ocaml/package.blood`). It is the same code, and three things are
different in a question for it:

- **It has a memory of its own,** the array of 4 GiB, and so have all others that run at the same time. They share nothing but the saved state. That
  is a file with the memory as it was, from its first word on. The first question reads it, and each one gets it as pages that the
  system copies only when somebody writes into them. (On Macs it is copied.) A memory whose question is over is cleared and used again.
- **What a program shares with others belongs to the question.** `isax_ask` in `runtime/system.c` gets the theory as a text and gives
  back what Isabelle prints, and its exit code. The theory looks like a file to Isabelle's code. What it prints is kept, a chdir is
  refused, and the standard input is empty. `exit` ends the question, on all of its threads, wherever they are, and so does `isax_stop`,
  which another thread can call at any time.
- **It has one thread of ML** instead of up to 8. There is hardly anything in a single proof that could be done at the same time, and starting
  threads and handing things over costs more than it saves. When a whole module is checked (`tlapm -C`) there are as many as before.

A question that does nothing takes 0.2 milliseconds in this way, and 3 as a process. An empty theory takes 3.

Under the name `isabelle` that `tlapm` is the program described above. So one build is enough to make the state, too:
`ln -s /path/to/tlapm isabelle; ./isabelle --build isabelle --save FILE`.

**How that was checked:** all 266 different questions that the 582 modules of tlapm ask Isabelle give the same text and the same exit
code as this program does as a process, with 1 and with 8 threads, alone and up to 24 at a time, also with collections at every
opportunity and in the same memory one after the other. In two of them a line comes only in some runs, in both. 5,700 questions were stopped, about 1 to 150
milliseconds after their start; all of them ended, and the next answers were right. `tlapm -C` prints the same for all 582 modules. If a mistake is built in on purpose that ends a question
in the middle, only that question fails.

## How it is checked

**Which runs belong to this version.** The last change is about memory: a collection comes after fewer new objects than before when
few objects are alive (see [Speed](#speed)). All checks are made again with each version, and not all of them are finished for this
one.

- Finished: the comparison of all constants, axioms and theorems, with 8 threads and with one; `--threads` and `--refusals`; the
  theories with a mistake; the 941 theories as they are, and with forced collections; too little memory; `tests/memory.ML`; all
  times; the largest theory files; the search under [Threads](#threads); what fits into 4 GiB, except for its last line.
- Not finished, so these numbers are from earlier versions, all with the same rule for equal objects: the broken theories, the
  programs of the table under [Whether something got lost](#whether-something-got-lost), the lines that come by chance, the last
  line of the table of what fits into 4 GiB, and the eight theories that need more than that (commit `9d846a52`). And from before
  that: the 118 theories for which the original needs more than a minute (the commits are named there), and what the profile saves
  (commit `0f000603`).

- **The theories.** `--facts` writes every constant with its type, every axiom and every theorem of the 15 theories with its
  statement as text, a hash of the term behind it, and its hypotheses and oracles. The same ML code writes them in the
  original. The two files are identical: 161 constants, 1,293 axioms, 4,761 theorems.
- **What tlapm asks.** The original `tlapm` ran on the 573 modules of its tests, examples and library with every theory file kept
  that it wrote for Isabelle: 1,059 different ones, from a single obligation to a whole module of 7 MB. Isabelle came to an end for
  941 of them, most within the time that `tlapm` gives it and some with more. All 941 end in the same way here: 532 are proved, 409
  fail, with the same exit code. What is written is the same, apart from times and the order of the lines, for all of them or for
  all but one or two, which is not the same in every run: these fail while several proofs run at the same time, and which lines are
  still written then is a matter of luck, in the original too. One of them ran 1,000 times in both programs, with 8 threads. The
  same line comes in some runs only, but not equally often: in 0 to 8 runs of the original and in 495 to 876 here, depending on the
  version and on what else runs on the machine. For the other one a line came in 5 of 40 runs of the original and in 20 of 40 here.
  With one thread, two theories ran 100 times, and both programs wrote the same every time. The remaining 118 were stopped in the
  original after a minute. Later they ran for ten minutes in both programs, with one thread: 36 end in both, with the same exit code
  and the same text; 26 of these fail because the stack is full, in both. 65 end in neither, with no difference in the text so far.
  14 end only here, and are refused because the memory or the stack is full. 3 end only in the original, and are refused there
  because the stack is full. That was with commit `4876933e`. With commit `68b3bae0` these 17 ran again: 6 of them end in neither
  program any more within ten minutes, 3 only in the original, and 8 only here, because the memory is full (see [Use](#use)). With
  commit `9d846a52` 87 of the 118 have run once more, ten minutes each: 21 end the same in both, 60 in neither, and 3 only here and
  3 only in the original; the text is the same in all.
- **One thread and several.** The facts are identical with `-o threads=1` and with 8 threads, build after build. `--threads`
  runs 17 checks of locks, waiting, timeouts, interrupts, cancelled proofs and deep or endless recursion; the original prints
  the same.
- **Memory.** A collection moves objects, and a reference that is forgotten then would lead to something else. With `SML_EVERY=N` in
  the environment there is a collection after every N kilobytes of new objects, and with `SML_STRESS=N` at every Nth occasion. Every
  one of them moves all new objects that it may move, some also old ones. A program with more checks (`CHECKS`) overwrites each
  object that has moved at once with numbers that are no references, and does not use its place again before most of the memory is
  used up. It stops when it finds such a number, and after collections of everything it checks every reference in the memory. All
  941 theories were run in this way, with 1, 2 or 8 threads and a collection after 32 to 3,000 kilobytes (16,384 for the two
  largest): 1.7 million collections moved 2.2 billion new objects and 149 million old ones, filled 4.5 million gaps, and made 91
  million objects one with an equal one. No object was lost, and all theories ended as in the original. In 111 of them a line was
  there or missing that comes only in some runs of the original, too. The same was done with 2,040 broken theories, others than
  those below: both programs refuse the same 1,347 and accept the same 643, with the same text. Three of them had not ended after
  ten minutes and ran again with a collection only after every 4 megabytes. The other 50 were left out, because the original did not
  end within a minute: `auto` (35), `blast` (13) or `clarsimp` (2) looks for a proof of something that most often is not true any
  more. The 2,221 programs of `effects.ML`, `folds.ML`, `shapes.ML` and `unused.ML` below gave the same answers with a collection
  after every 32 and after every 100 kilobytes.
- **References.** `tests/memory.ML` has objects of every kind and of sizes around all limits. They are reached in every way that
  there is: from values at the top level, functions that wait for an answer, arguments that were evaluated already, old arrays and
  references that got something new, closures, exceptions, streams, and threads that wait for a mutex, a condition, a time or their
  start. The 121 answers are those of the original at 17 settings: 16 different intervals, and none. The collector tells nine kinds
  of references apart when it moves objects, and four when it puts equal ones together. When it forgets one of them on purpose, this
  test fails, for eleven of them; the other two, references in the saved state, were found with theories.
- **Too little memory.** `SML_STORE=N` limits the memory to N megabytes. In 2,400 runs of theories that take more than a quarter of
  a second, with 60 to 900 MB, 2,372 gave the normal result and 20 ended with the messages of Poly/ML. The other eight ended with a
  message of this program and exit code 1: their memory was used up in a function that walks along a list with one element for each
  character of the text and does not ask for a collection on its way, so nothing can interrupt it.

## Whether something got lost

A program that gives the same answers can still lack a check that never fires on good input. So the translation itself is checked.

**Counts.** Each thing in the source has a place there, and the translator stops if it does not know what became of it:

| | in the source | |
|---|---:|---|
| applications | 107,489 | all of them are read; 298 only tell what an overloaded operator means |
| `raise` | 1,262 | 969 are in the output, 259 in functions that nothing calls, 29 in parts of the library that do not start (C functions, signals, sockets, reals of 32 bits), 3 in functions that the runtime has instead, 1 is for calls of C functions, 1 behind `if true` |
| handlers | 601 | 543 are in the output, 57 in functions that nothing calls, 1 in a part of the library that does not start |
| texts | 5,410 | 4,388 are in the output, 231 in functions that nothing calls, 579 in parts of the library that do not start; 193 are names of functions and conversions that the translator resolves, 13 headings of the file that loads the others, 6 have other reasons that it prints |

What is read, and after that every step, has to hand on what it got: 204,838 things after reading, namely each name of a function, a
value or a primitive, each argument of a call, each exception, handler, loop and setting of a value, and each constant and constructor
that a pattern asks for. Only what a step notes as expanded or unused may go, and nothing that can have an effect may be unused
(`audit` in `translator/core.ML`). In the last step, 57,050 calls, 2,403 exceptions and matches that can fail, 917 handlers and 3,480
settings arrive, all of them (some functions have several versions by then). Mistakes that were put into the translator on purpose
are found in this way.

**Programs in which nearly everything has an effect.** They are in `tests`, or are made there. Each one runs in the original and, after
the translator, here:

| | | answers | differ |
|---|---|---:|---:|
| `unused.ML` | 60 expressions that can fail or have an effect, each in 108 places that do not need its value | 6,481 | 0 |
| `effects.ML` | 953 random programs: every operand, argument, condition, field and binding can print, change or raise something; functors, references, arrays, nested handlers, local exceptions, lazy values, futures, timeouts | 16,338 | 0 |
| `folds.ML` | 840 random programs that go through trees and lists with functions of several arguments, which do things when they get the first, the second or the last one | 17,571 | 0 |
| `shapes.ML` | 320 random programs: datatypes, patterns, equality, functors that do not know a type, exceptions with arguments | 62,606 | 0 |
| `numbers.ML` | arithmetic, words, reals, text, characters and times around all limits | 328,256 | 0 |
| `library.ML` | files, directories, paths, system errors, exceptions, mathematical functions | 8,198 | 389 |

With an earlier version, which has the same translation and another collector, 1,239,965 answers of such random programs were
compared. One differs, and that is a mistake of Poly/ML: `Word.< (0wx7FFFFFFF + 0wx3FFFFFFF, ~ 0wx3FFFFFFF)` is false there. The 389 are
functions that Isabelle's files do not use. `Math` has functions of Blood's library, whose last digit can be another one than in the C
library; `OS.FileSys.setTime` is missing; and one text depends on the moment at which the test starts. `Math.sinh`, `cosh`, `tanh`, the
local time, `OS.FileSys.tmpName`, `OS.FileSys.rewindDir` and `Posix.FileSys.createf` are missing, too. Whatever is missing stops the
program with its name.

These programs found what no comparison of proofs had shown: the wrong order of evaluation, reals made from integers above 2^64 that
were rounded wrongly, and a value that got lost in `fn () => let val (1, x) = e in fn y => .. end`, which Isabelle does not have. To make
them, start the original with the saved state of Pure, then

```
use "tests/programs.ML"; use "tests/effects.ML";
Programs.write {help = "tests/help.ML", make = Effects.program, number = 200, seed = 1, file = "effects-1.ML"};
```

This keeps the programs that compile and end soon, and writes their answers to `effects-1.ML.answers`. The file `effects-1.ML` can
take the place of `main/main.ML` under [Making the files again](#making-the-files-again); the program that comes out writes the answers.

**What must be refused.** `--refusals` puts 88 questions to functions of the kernel and of the parts around it that no theory can
reach from outside, among them six of the seven checks of `Thm.future_result`; the 116 lines are the same as in the original. 51
theories with one mistake each are refused with the same text and exit code. And of theories that Isabelle proves, 2,040 broken ones
were made, by another statement, a missing hypothesis, a changed step, a cut proof, another type, a lost line or a wrong character:
both programs refuse the same 1,363 and accept the same 621, with the same text. 55 did not end within a minute in either of them.
For the last one this program gives up after a minute, because its memory is full, and the original had not ended by then. In other
runs a wrong character in ML code gave another text, as this program does not know such code.

## Speed

On a machine with 126 cores (AMD EPYC 9D25), on which other programs ran, too. Both with 8 threads, one theory after the other, the
two programs by turns:

| | this program | original |
|---|---|---|
| the theories of the two sessions Pure and TLA+ | 5.0 s | 6 to 7 s |
| 941 theories from `tlapm`, together | 727 s | 877 s |
| the 54 of them for which the original needs more than two seconds | 631 s | 688 s |
| the largest of them, 7 MB (middle of five runs) | 17 s, 2.5 GB | 22 s, 2.7 GB |
| a module of 3.9 MB (middle of five runs) | 28 s, 1.7 GB | 34 s, 1.8 GB |

The first line is the time for the theories alone, since that is what both programs do. When the original builds these two sessions
it needs 22 seconds, but about 15 of them are for compiling its own ML code, which this program has inside already. An earlier
version of this text compared 30 seconds with 5.9 seconds and did not say that.

It starts in 3 milliseconds (it was 20 when these times were taken), and 931 of the 941 theories are checked faster than by the original. Long proofs took about ten
percent less time than there on this machine, and as long as there on another one (AMD EPYC 9D64). The original sometimes ended
after five seconds with "Run out of store", although there was enough; such runs were repeated. On this machine it also aborted in 8
of 2,240 runs of four theories. The message was kept once: a check in its own collector had failed (`gc_mark_phase.cpp`, line 248).
In the last run over the 941 theories it aborted once as well, for a theory that it proved in three more runs.

**Memory of long proofs.** For proofs of more than a second it is 0.2 GB in the middle, and 0.16 GB in the original. A collection
comes after twice as many new objects as are alive, but not before 128 MB and not after 1 GB, or a 32nd of the memory of the machine
if that is less. Before (commit `e04a7d64`) it came after 128 MB for each of up to 8 threads, and these proofs needed 1.1 GB. Seven
long proofs with 8 threads need 4.8 GB together now instead of 9.6 GB, and took 0.7 percent more time. With one thread they need
more than before, 3.9 GB instead of 2.4 GB, and took 1 percent less time.

Neither the time nor the number of threads matters for this rule. Two runs with one thread still do not always collect at exactly
the same places, because Isabelle keeps times, and these numbers are not equally long. With a clock that moves by fixed steps, two
runs of three proofs collected at the same places. And when the 4 GiB are nearly full it depends on the number of threads, because
each of them has some room in hand.

How many things a program can keep in 4 GiB, in millions, when it makes others between them that it does not need:

| | this program | original |
|---|---:|---:|
| cells of a list, all of them kept | 344 | 268 |
| one of 2, one of 4, one of 10, one of 30 | 335, 334, 328, 324 | 268 each |
| entries of a table that grows | 194 | 153 |
| terms of Isabelle, all different: all kept, one of 3, one of 10 | 62, 61, 60 | 43, 42, 42 |
| the same with only 1,000 different terms | 294, 293, 292 | at least 254, 249, 252 |

In the last line the original was stopped after 25 minutes, before its memory was full; this program needed 17 to 20 minutes until
then. Both put equal objects together when memory gets short. Here a sample is taken first, when more than half of the memory is in
use, and nothing more is done if it finds few equal ones; so programs that keep only different cells or tables lose a few seconds.
Terms that are all different have equal parts: there it wins a fifth, and it took 4 minutes instead of 12 seconds until the memory
was full. This takes long when it is done, 7 to 140 seconds each time. **What it does:** proofs that keep very many equal terms can
go on where they ended before. **What it does not do:** searches that need more memory with every step end later, but they still end
(see [Use](#use)). None of the 941 theories ever used so much memory that a sample was taken, and seven long proofs took as long as
with the version before: 0.1 percent more together, and three of them in 40 more runs between 1.1 percent less and 0.2 percent more,
which is also what the same program shows against itself.

The table shows no deep recursion, and with that less fits in here: see the end of [Threads](#threads).

## Reading the translation

- `V` is an ML value: a number of 31 bits with the highest bit of the word set, or an index into the memory. `vm` is what the
  thread has for itself. `let mem = whole(vm.mem)` is the memory, which all threads share, and `x.a(0, mem)` reads the first
  field of an object there.
- `nil`, `false`, `NONE` and `()` are all 0. A constructor with an argument is an object with the fields of its argument and the
  number of the constructor.
- `bool` is `bool` inside of functions, and `unit` disappears. Everything else is a `V`, integers too: they become objects when
  they are too large for 31 bits.
- Functions take all arguments at once if they are written that way: `fun f x y` is `fn f(x, y, mut vm)`. `f_c1` is the
  number under which a value of a function knows its code, `closureN` makes one that keeps N values, and `ap_1_1(f, x, y, ..)`
  calls an unknown function with one argument and then with another. `look_ap_1_1` looks first whether the collector or another
  thread wants something. An argument that a function does not use is given as `unit`.
- `let sf = enter2(x, y, mem, mut vm)` puts two values where the collector looks for them because they are needed after a call
  that may allocate. In `enter2_1(x, y, z, ..)`, `z` is needed for that call, but not after it. `keep` adds one, `leave` and
  `vm.sp = sf` remove them. In functors, `K.collects()` says whether the functions of the instance can lead to a collection at all.
- `f_more` is `f` with one argument more: `f` answers a function, and `f_more` calls it at once. `fold_with_g` is `fold` for the
  function `g`, which it calls itself, so that nobody has to make a value of it. `if c == g_c { .. }` before an unknown call asks
  whether the function is `g`, which it often is. Such places come from measurements (`translator/usual.txt`).
- `f_direct` is for functions like `fold_aterms`, which put a function together from one for each part of a term and call it in the
  end. It goes through the term with the last argument at hand instead. This is only the same if the function that it got does nothing
  before it has all of its arguments. The translator knows for each function whether that is so, and `waits1(f)` asks.
- A recursive function `f` can have two parts: `f` answers what is known at once, such as the result for an empty list, and
  `f_rest` does everything else.
- A failure `Ex` is an exception. Operands are evaluated from left to right, as ML says.
- `return f(..)?` at the end of a branch: Blood 0.0.22 turns a call at the end of a function into a jump, which needs no stack, but
  a call that can fail only if it is the last expression of the function itself or has a `return`. At the end of an `if` branch
  without `return` the function keeps its frame until the call is over. ML needs no stack for such calls, and some searches of
  Isabelle rely on it. So the translator writes `return` there, in 2,097 places. The compiler does not promise the jump. In the
  machine code of this version, 1,027 of the 3,590 places of this form are jumps, and 230 are a jump in one copy of the function and
  a call in another. For 2,244 there is neither, because one function is a part of the other or is not needed. 89 are still calls:
  66 of them to a function with more than six arguments and more than the caller has; for the other 23 the reason is not known.
- A local function is a toplevel function whose name starts with that of the function around it. The names of operators are
  written out: `gt_gt` is `>>`.
- A functor is a set of generic functions. `F.arg_x<K>` calls the function that the instance K has for the argument x: a `match`
  over the number of the instance, which the trait `F.ARG` gives. The compiler knows it, so only the call is left.
- `Init.NAME_12` has the values that a file or a piece of ML computes when it is loaded, `tables` has the order.

## Threads

Isabelle proves many lemmas at the same time, and so does this program, with Isabelle's own code for that. As there, it uses as
many threads as the machine has cores, but not more than 8; `-o threads=N` gives another number, and with `-o threads=1` one
thing is done after the other. Messages of proofs that run at the same time can come in any order.

All threads share one memory. Its words are atomic, which costs nothing for plain reads and writes. A collection stops the other
threads where they look for requests: at the start of recursive functions that allocate and at calls of unknown functions.
Interrupts, which end proofs that take too long, arrive at the same places. So unlike in Poly/ML, a loop that neither allocates
nor calls a function that it got as a value cannot be interrupted; Isabelle has none that could run for ever.

Recursion that never ends uses up the stack. Poly/ML interrupts such a thread, and the proof that it worked on fails. The same
happens here, with the same message. A thread has 1 GiB for its stack in both programs, but calls need more of it here: in the
search that follows, this program had taken 600 MB of it after 1.6 million steps, and the original 128 MB for all its stacks.
References that functions still need are also kept in a part of the 4 GiB, so a very deep recursion needs room there, too.

This limit, and the end of the memory, are reached earlier than in the original. An example are two theories that `tlapm` wrote for
modules of its tests, when the proof was changed to `using assms by force`. Neither program came to an end of the search there, and
each step needs more stack and more memory. So many steps were done with one thread until the proof was given up:

| memory | this program | original |
|---|---:|---:|
| 1,000 MB | 1,184,684 steps, 93 s | 899,128 steps, 670 s |
| 2,000 MB | 2,319,967 steps, 149 s | 1,805,020 steps, 1,450 s |
| 4,096 MB | 2,621,256 steps, 79 s | 3,575,316 steps and no end after 1,500 s |
| no limit (on another machine) | | 9,159,064 steps and no end after 903 s, with 17 GB |

With 4,096 MB the stack of this program was full, with less the memory. With 1,000 and 2,000 MB it gets further than the original
now. The original refused the other theory with the same error, after 9,025,990 steps and ten minutes. Neither of them proves these
theories, so no proof is accepted wrongly. But a proof that needs such a long search would be refused here and not there.

Deep recursion is a weakness of the collector here. An object to which a stack leads cannot move, and in this search there are
millions of them. An earlier version (commit `4876933e`) gave up after 214,236 steps with 1,000 MB, although only 287 MB were
objects that were still needed: each object that could not move kept a line of 128 bytes, and there was no empty block any more to
which others could have moved.

## Making the files again

1. `translator/polyml` says how to build the Poly/ML that writes syntax trees. With `POLY_DUMP=FILE` in its environment it adds
   them to that file.
2. Trees of the library of ML: let it compile `bootstrap/Stage6.sml` of its own sources.
3. Trees of Isabelle: a copy of Isabelle2025 with that Poly/ML in place of its own, and the directory `isabelle` of tlapm as
   `src/TLA+`. Then `isabelle build -o threads=1 -o document=false -b -f -d '~~/src/TLA+' TLA+`.
4. Trees of the main program: start that Poly/ML with the saved state of Pure and let it `use "main/main.ML"`.
5. Load the files of `translator` into the original Isabelle/ML and call `Translate.main ()`. The head of `translate.ML` says
   which variables it wants and in which order the files belong. `often.txt` has the functions that are called most often as
   values; they come first in the tables of `tables/calls.blood`. `usual.txt` has the places where the same functions come again
   and again (see the head of `direct.ML`, `special.ML` and `usual.ML`). Both were counted in proofs, and what the program does
   does not depend on them: random programs were translated with random lists, too.
