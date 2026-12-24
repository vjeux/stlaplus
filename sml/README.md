# Isabelle, as far as the proof manager uses it

The TLA+ proof manager `tlapm` checks proofs with [Isabelle](https://isabelle.in.tum.de), which is written in Standard ML
and runs on [Poly/ML](https://polyml.org). This directory has the part of Isabelle2025 that it needs in Blood: a program
without an ML compiler that does what `tlapm` starts Poly/ML for.

> **Take this version or a later one.** The versions before it, up to 24 December 2026, are wrong in two ways that matter for proofs.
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
The only C is `runtime/stacks.c`, one function that gives threads larger stacks than Blood does.

## Use

```
blood build --lto thin --pgo use=isabelle.profdata -o stla_isabelle
./stla_isabelle --build isabelle --save tla.state
./stla_isabelle --image tla.state --theory Example
```

The second line proves everything in Pure and in the TLA+ theory (ten seconds) and saves all values into a file of 6 MB. The
file has no addresses and no code in it, and it belongs to the program that wrote it. The third line loads it and checks
`Example.thy`, which can say `theory Example imports Constant Zenon`.

The file `isabelle.profdata` says how often each function ran in some typical proofs, so that the compiler knows what to make
quick. The program takes a quarter less time with it. It needs LLD and Clang 23, which wrote it; without both,
`blood build -o stla_isabelle` works too. After a change it has to be made again:

```
blood build --lto thin --pgo generate -o stla_isabelle
export LLVM_PROFILE_FILE=%8m.profraw
./stla_isabelle -o threads=1 --build isabelle --save tla.state
./stla_isabelle --image tla.state -o threads=1 --theory Example      # and other theories
llvm-profdata merge -sparse -o isabelle.profdata *.profraw
```

The memory is one array of 4 GiB of addresses, so the memory and the swap space of the machine have to be larger than that
together, and `ulimit -v` must leave room for it. What is not needed is never touched: a small proof takes 0.2 to 0.5 GB.

`tlapm` starts Poly/ML with two texts, and this program takes them as well:

```
./stla_isabelle --eval 'PolyML.SaveState.loadHierarchy ["Pure", "TLA+", "tla.state"]' \
    --eval '(use_thy "Example"; writeln "((TLAPS SUCCESS))")'
```

It loads only the last file of that list. So as `lib/tlapm/backends/Isabelle-install/poly/poly`, with the state in
`lib/tlapm/backends/Isabelle-install/heaps/Options`, it stands in for the original.

More arguments: `-o NAME=VALUE` changes an option of Isabelle for what comes after it, `--facts FILE` writes all constants,
axioms and theorems, `--threads` checks the functions for threads, `--refusals` asks functions of the kernel for things that they
must refuse, `--options FROM TO` makes `etc/options.yxml` from `etc/options`.

## How it is checked

- **The theories.** `--facts` writes every constant with its type, every axiom and every theorem of the 15 theories with its
  statement as text, a hash of the term behind it, and its hypotheses and oracles. The same ML code writes them in the
  original. The two files are identical: 161 constants, 1,293 axioms, 4,761 theorems.
- **What tlapm asks.** The original `tlapm` ran on the 573 modules of its tests, examples and library with every theory file
  kept that it wrote for Isabelle: 1,059 different ones, from a single obligation to a whole module of 7 MB. Isabelle came to
  an end for 941 of them, most within the time that `tlapm` gives it and some with more. All 941 end in the same way here: 532
  are proved, 409 fail, with the same exit code. What is written is the same, apart from times and the order of the lines, for
  938 to 940 of them, from run to run. The others fail while several proofs run at the same time, and which lines are still
  written then is a matter of luck, in the original too. Seven such theories ran 100 to 1,000 times in both programs, by turns,
  with 2 or 8 threads. The lines that come in some runs only are the same in both, apart from a few that only the original
  wrote, in one of 100 runs or fewer. They are not always equally frequent: one of them comes in 7 of 100 runs of the original
  and in 41 of 100 here. With one thread, four of these theories were run, and both programs wrote the same every time. The
  remaining 118 were stopped in the original after a minute, so there is nothing to compare.
- **One thread and several.** The facts are identical with `-o threads=1` and with 8 threads, build after build. `--threads`
  runs 17 checks of locks, waiting, timeouts, interrupts, cancelled proofs and deep or endless recursion; the original prints
  the same.
- **Memory.** `SML_STRESS=N` in the environment collects at every Nth occasion and overwrites what is free. In 709 runs of
  theories that take less than 0.4 seconds, with random N and 1, 2 or 8 threads, a program with more checks (`CHECKS`) wrote
  nothing that the original does not write, too; 158 of them were made with this version. Another 69 runs were stopped after 150
  seconds.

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
(`audit` in `translator/core.ML`). In the last step, 54,751 calls, 2,209 exceptions and matches that can fail, 832 handlers and 3,480
settings arrive, all of them. Mistakes that were put into the translator on purpose are found in this way.

**Programs in which nearly everything has an effect.** They are in `tests`, or are made there. Each one runs in the original and, after
the translator, here:

| | | answers | differ |
|---|---|---:|---:|
| `unused.ML` | 60 expressions that can fail or have an effect, each in 108 places that do not need its value | 6,481 | 0 |
| `effects.ML` | 959 random programs: every operand, argument, condition, field and binding can print, change or raise something; functors, references, arrays, nested handlers, local exceptions, lazy values, futures, timeouts | 16,277 | 0 |
| `shapes.ML` | 319 random programs: datatypes, patterns, equality, functors that do not know a type, exceptions with arguments | 61,763 | 0 |
| `numbers.ML` | arithmetic, words, reals, text, characters and times around all limits | 328,257 | 0 |
| `library.ML` | files, directories, paths, system errors, exceptions, mathematical functions | 8,198 | 558 |

The 558 are functions that Isabelle's files do not use. `Math` has functions of Blood's library, whose last digit can be another one than
in the C library, and `Math.e` with it; `OS.FileSys.setTime` is missing; and one text depends on the moment at which the test starts.
`Math.sinh`, `cosh`, `tanh` and the local time are missing, too. Whatever is missing stops the program with its name.

These programs found what no comparison of proofs had shown: the wrong order of evaluation, reals made from integers above 2^64 that
were rounded wrongly, and a value that got lost in `fn () => let val (1, x) = e in fn y => .. end`, which Isabelle does not have. To make
them, start the original with the saved state of Pure, then

```
use "tests/programs.ML"; use "tests/effects.ML";
Programs.write {help = "tests/help.ML", make = Effects.program, number = 200, seed = 1, file = "effects-1.ML"};
```

This keeps the programs that compile and end soon, and writes their answers to `effects-1.ML.answers`. The file `effects-1.ML` can
take the place of `main/main.ML` under [Making the files again](#making-the-files-again); the program that comes out writes the answers.

**What must be refused.** `--refusals` puts 88 questions to functions of the kernel and of the parts around it that no theory can reach
from outside, among them six of the seven checks of `Thm.future_result`; the 116 lines are the same as in the original. 51 theories with
one mistake each are refused with the same text and exit code. And of theories that Isabelle proves, 1,020 broken ones were made, by
another statement, a missing hypothesis, a changed step, a cut proof, another type, a lost line or a wrong character: both programs
refuse the same 663 and accept the same 332, with the same text. The other 25 did not end within a minute in either of them.

## Speed

On a machine with 40 cores, both with 8 threads:

| | this program | original |
|---|---|---|
| building the two sessions | 8 s | 31 s |
| 941 theories from `tlapm`, together | 1,145 s | 1,042 s |
| the largest of them, 7 MB | 36 s | 26 s |
| a module of 3.9 MB | 58 s | 34 s |

It starts in 20 milliseconds, so 799 of the 941 theories are checked faster than by the original. Long proofs are
slower: the 70 for which the original needs more than two seconds take 1.2 times as long together, and the module of 3.9 MB takes
1.7 times as long.

## Reading the translation

- `V` is an ML value: a number of 31 bits with the highest bit of the word set, or an index into the memory. `vm` is what the
  thread has for itself. `let mem = vm.w.memory()` is the memory, which all threads share, and `x.a(0, mem)` reads the first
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
  that may allocate. `keep` adds one, `leave` and `vm.sp = sf` remove them. In functors, `K.collects()` says whether the
  functions of the instance can lead to a collection at all.
- A recursive function `f` can have two parts: `f` answers what is known at once, such as the result for an empty list, and
  `f_rest` does everything else.
- A failure `Ex` is an exception. Operands are evaluated from left to right, as ML says.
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
happens here, with the same message; a thread has 1 GiB for it, the original a quarter of that.

## Making the files again

1. `translator/polyml` says how to build the Poly/ML that writes syntax trees. With `POLY_DUMP=FILE` in its environment it adds
   them to that file.
2. Trees of the library of ML: let it compile `bootstrap/Stage6.sml` of its own sources.
3. Trees of Isabelle: a copy of Isabelle2025 with that Poly/ML in place of its own, and the directory `isabelle` of tlapm as
   `src/TLA+`. Then `isabelle build -o threads=1 -o document=false -b -f -d '~~/src/TLA+' TLA+`.
4. Trees of the main program: start that Poly/ML with the saved state of Pure and let it `use "main/main.ML"`.
5. Load the files of `translator` into the original Isabelle/ML and call `Translate.main ()`. The head of `translate.ML` says
   which variables it wants and in which order the files belong. `often.txt` has the functions that are called most often as
   values, from a compiler profile; they come first in the tables of `tables/calls.blood`.
