# Isabelle, as far as the proof manager uses it

The TLA+ proof manager `tlapm` checks proofs with [Isabelle](https://isabelle.in.tum.de), which is written in Standard ML
and runs on [Poly/ML](https://polyml.org). This directory has the part of Isabelle2025 that it needs in Blood: a program
without an ML compiler that does what `tlapm` starts Poly/ML for.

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
blood build -o stla_isabelle
./stla_isabelle --build isabelle --save tla.state
./stla_isabelle --image tla.state --theory Example
```

The second line proves everything in Pure and in the TLA+ theory (ten seconds) and saves all values into a file of 5 MB. The
file has no addresses and no code in it, and it belongs to the program that wrote it. The third line loads it and checks
`Example.thy`, which can say `theory Example imports Constant Zenon`.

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
  are proved, 409 fail, with the same exit code. What is written is the same for 940 of them, apart from times and the order of
  the lines. In the other one, a line that announces a proof is missing; whether the original writes it depends on how far its
  other threads are when a proof fails. The remaining 118 were stopped in the original after a minute, so there is nothing to
  compare.
- **One thread and several.** The facts are identical with `-o threads=1` and with 8 threads, build after build. `--threads`
  runs 15 checks of locks, waiting, timeouts, interrupts, cancelled proofs and deep recursion; the original prints the same.
- **Memory.** `SML_STRESS=N` in the environment collects at every Nth occasion and overwrites what is free. The answers stay the
  same, with one thread and with several.

## Speed

On a machine with 40 cores, both with 8 threads:

| | this program | original |
|---|---|---|
| building the two sessions | 10 s | 31 s |
| 941 theories from `tlapm`, together | 1,519 s | 1,042 s |
| the largest of them, 7 MB | 41 s | 26 s |
| a module of 3.9 MB | 72 s | 34 s |

It starts in 20 milliseconds, so most theories are checked faster than by the original; long proofs take about one and a half
times as long, some large modules twice.

## Reading the translation

- `V` is an ML value: a number of 31 bits with the highest bit of the word set, or an index into the memory. `vm` has the memory,
  `x.a(0, vm)` reads the first field.
- `nil`, `false`, `NONE` and `()` are all 0. A constructor with an argument is an object with the fields of its argument and the
  number of the constructor.
- `bool` is `bool` inside of functions, and `unit` disappears. Everything else is a `V`, integers too: they become objects when
  they are too large for 31 bits.
- Functions take all arguments at once if they are written that way: `fun f x y` is `fn f(x, y, mut vm)`. `f_c1` is the
  number under which a value of a function knows its code, `closureN` makes one that keeps N values, and `ap_1_1(f, x, y, ..)`
  calls an unknown function with one argument and then with another.
- `let sf = enter2(x, y, mut vm)` puts two values where the collector looks for them because they are needed after a call that
  may allocate. `keep` adds one, `leave` and `vm.sp = sf` remove them.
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

## Making the files again

1. `translator/polyml` says how to build the Poly/ML that writes syntax trees. With `POLY_DUMP=FILE` in its environment it adds
   them to that file.
2. Trees of the library of ML: let it compile `bootstrap/Stage6.sml` of its own sources.
3. Trees of Isabelle: a copy of Isabelle2025 with that Poly/ML in place of its own, and the directory `isabelle` of tlapm as
   `src/TLA+`. Then `isabelle build -o threads=1 -o document=false -b -f -d '~~/src/TLA+' TLA+`.
4. Trees of the main program: start that Poly/ML with the saved state of Pure and let it `use "main/main.ML"`.
5. Load the files of `translator` into the original Isabelle/ML and call `Translate.main ()`. The head of `translate.ML` says
   which variables it wants and in which order the files belong.
