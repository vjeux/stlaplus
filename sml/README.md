# Isabelle, as far as the proof manager uses it

The TLA+ proof manager `tlapm` checks proofs with [Isabelle](https://isabelle.in.tum.de), which is written in Standard ML
and runs on [Poly/ML](https://polyml.org). This directory has the part of Isabelle2025 that it needs in Blood: a program
without an ML compiler that does what `tlapm` starts Poly/ML for.

> **Until 24 December 2026, checks were missing here.** The translator lost statements of the form `val _ = A orelse error "..."`:
> 46 calls that raise an error, in 32 functions, ten of them in the kernel (`Thm.future_result`, `Thm.unconstrainT`). Versions
> before this one can accept something that Isabelle refuses, for example a theory whose name does not fit its file. The checks
> are back, and the translator stops when a call, an exception or a handler of the source does not arrive in its output. The
> search for other losses of this kind goes on. Until it is done, do not rely on "proved" from this program alone.

| Directory | What | From | License |
|---|---|---|---|
| `basis` | the library of Standard ML | `basis` in Poly/ML 5.9.1 | `basis/COPYING` |
| `pure` | the logical framework Isabelle/Pure | `src/Pure` in Isabelle2025 | `pure/COPYRIGHT` |
| `tools` | the proof tools that the TLA+ theory loads: classical reasoner, blast, simplifier setup, induction | `src/Tools`, `src/Provers` in Isabelle2025 | `tools/COPYRIGHT` |
| `tla` | the ML code inside of the TLA+ theory | `isabelle` in tlapm | `tla/LICENSE` |
| `tables` | dispatch of unknown functions, constants, strings, places | written by the translator | |
| `main` | the program around it: builds the sessions, takes the command line | `main/main.ML`, written for this project | |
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
axioms and theorems, `--threads` checks the functions for threads, `--options FROM TO` makes `etc/options.yxml` from
`etc/options`.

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
- **Memory.** `SML_STRESS=N` in the environment collects at every Nth occasion and overwrites what is free. In 551 runs of
  theories that take less than 0.4 seconds, with random N and 1, 2 or 8 threads, a program with more checks (`CHECKS`) wrote
  nothing that the original does not write, too. Another 61 runs were stopped after 150 seconds.

## Speed

On a machine with 40 cores, both with 8 threads:

| | this program | original |
|---|---|---|
| building the two sessions | 8 s | 31 s |
| 941 theories from `tlapm`, together | 1,139 s | 1,042 s |
| the largest of them, 7 MB | 33 s | 26 s |
| a module of 3.9 MB | 55 s | 34 s |

It starts in 20 milliseconds, so 789 of the 941 theories are checked faster than by the original. Long proofs are
slower: the 70 for which the original needs more than two seconds take 1.2 times as long together, and the module of 3.9 MB takes
1.6 times as long.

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
