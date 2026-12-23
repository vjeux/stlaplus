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
| `runtime` | memory, integers, files, exceptions, text of values | written by hand | |
| `isabelle` | what the program reads when it builds the sessions: the theory files of Pure and TLA+ and the ML files that they load, unchanged | Isabelle2025 and tlapm | `isabelle/COPYRIGHT`, `isabelle/src/TLA+/LICENSE` |

Not here: the other logics, the parts in Scala, the editor, the network, C functions, several threads, and ML code that nobody
knew before. A theory with ML text of its own gets an error with that text; `writeln "..."`, which is what `tlapm` writes, works.

There is one Blood file for each ML file, with the same names, the same order and the comments. They are made by the translator
in `translator`, which is written in Standard ML. It does not read ML itself: a Poly/ML with a small change writes the typed
syntax tree of everything that it compiles, so the translator knows the type of every expression and what every name stands for.

## Use

```
blood build -o stla_isabelle
./stla_isabelle --build isabelle --save tla.state
./stla_isabelle --image tla.state --theory Example
```

The second line proves everything in Pure and in the TLA+ theory (half a minute) and saves all values into a file of 5 MB. The
file has no addresses and no code in it, and it belongs to the program that wrote it. The third line loads it and checks
`Example.thy`, which can say `theory Example imports Constant Zenon`.

`tlapm` starts Poly/ML with two texts, and this program takes them as well:

```
./stla_isabelle --eval 'PolyML.SaveState.loadHierarchy ["Pure", "TLA+", "tla.state"]' \
    --eval '(use_thy "Example"; writeln "((TLAPS SUCCESS))")'
```

It loads only the last file of that list. So as `lib/tlapm/backends/Isabelle-install/poly/poly`, with the state in
`lib/tlapm/backends/Isabelle-install/heaps/Options`, it stands in for the original.

More arguments: `--facts FILE` writes all constants, axioms and theorems, `--options FROM TO` makes `etc/options.yxml` from
`etc/options`.

## How it is checked

- **The theories.** `--facts` writes every constant with its type, every axiom and every theorem of the 15 theories with its
  statement as text, a hash of the term behind it, and its hypotheses and oracles. The same ML code writes them in the
  original. The two files are identical: 161 constants, 1,293 axioms, 4,761 theorems.
- **What tlapm asks.** The original `tlapm` ran on the 573 modules of its tests, examples and library with every theory file
  kept that it wrote for Isabelle: 1,059 different ones, from a single obligation to a whole module of 7 MB. Isabelle came to
  an end for 940 of them, most within the time that `tlapm` gives it and some with more. All 940 end in the same way here: 532
  are proved, 408 fail, with the same exit code. What is written is the same for 938 of them, apart from times and the order of
  the lines. In the other two, one line that announces a proof is there only in one of the two; whether the original writes it
  depends on how far its other threads are when a proof fails. The remaining 119 were stopped in the original after a minute,
  so there is nothing to compare.
- **Memory.** `SML_STRESS=N` in the environment collects at every Nth occasion and overwrites what is free. With 1 and 3 a small
  theory gives the same answer.

## Speed

Building the two sessions takes 30 seconds, as long as the original, which uses several threads. Of the 940 theories 739 are
checked faster than by the original, because it starts in 20 milliseconds; half of them take less than 0.4 of its time. Long
proofs take about twice as long, and the largest modules, where the original has several threads busy, up to seven times.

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
- A functor is a set of generic functions. Its argument is a trait, `F.ARG`.
- `Init.NAME_12` has the values that a file or a piece of ML computes when it is loaded, `tables` has the order.

## Order of proofs

Isabelle proves many lemmas at the same time. Here a proof runs when something waits for its result, all on one thread. The
change to Isabelle's code for that is `translator/isabelle/one-thread.patch`. So messages can come in another order than from
the original, where the order is a matter of luck.

## Making the files again

1. `translator/polyml` says how to build the Poly/ML that writes syntax trees. With `POLY_DUMP=FILE` in its environment it adds
   them to that file.
2. Trees of the library of ML: let it compile `bootstrap/Stage6.sml` of its own sources.
3. Trees of Isabelle: a copy of Isabelle2025 with `translator/isabelle/one-thread.patch`, that Poly/ML in place of its own, and
   the directory `isabelle` of tlapm as `src/TLA+`. Then `isabelle build -o threads=1 -o document=false -b -f -d '~~/src/TLA+' TLA+`.
4. Trees of the main program: start that Poly/ML with the saved state of Pure and let it `use "main/main.ML"`.
5. Load the files of `translator` into the original Isabelle/ML and call `Translate.main ()`. The head of `translate.ML` says
   which variables it wants and in which order the files belong.
