# The OCaml programs

The TLA+ proof manager and the programs it comes with are written in OCaml. This directory has them in Blood:

| Directory | What | From |
|---|---|---|
| `translate` | `ptl_to_trp`, which turns temporal formulas into the input of LS4 | `translate` in tlapm |
| `zenon` | the prover Zenon | `zenon` in tlapm |
| `tlapm` | the proof manager itself | `src` in tlapm |
| `lsp` | its language server, `tlapm_lsp` | `lsp` in tlapm |
| `stdlib` | the part of OCaml's standard library, of its libraries `unix` and `str` that they use | OCaml 5.5.2 |
| `packages` | the parts of other packages that they use, each with its license | see the first line of each file |
| `library` | the modules that proofs can use, unchanged, with their licenses | `library` in tlapm, and three of the CommunityModules |
| `own` | modules that stand for others: two that dune makes when it builds tlapm, and small replacements for `re2`, `eio_main`, tracing and threads | |

The proof manager starts the provers as separate programs with the same command lines as the original, and looks for its
library and for them in `../lib/tlapm/stdlib` and `../lib/tlapm/backends` beside its own directory.

There is one Blood file for each `.ml` file, with the same names, the same order and the comments. They are made by the
translator in `translator`, which is written in OCaml: it reads the typed trees that the OCaml compiler writes (`.cmt`
files), so it knows the type of every expression and what every name stands for.

`runtime` is written by hand. It does what OCaml's runtime does: blocks laid out in the same way, comparison, hashing,
channels, structured output, signals, effects, the automata for ocamllex and ocamlyacc, number formats, and a collector.

## What was compared

The original programs, built from the same sources, ran beside the port, and everything had to be the same byte for byte:
output, messages, exit code, the calls of the provers with their input files, fingerprints, and the other files.

| Program | Inputs | The same |
|---|---|---|
| `tlapm` | all 583 modules in its `test`, `examples` and `library`, run as its own tests do it: 4,144 calls of provers, 51,623 files | 583 |
| | 582 of them, twice in the same directory so that the second run uses the fingerprints of the first, which are printed as well | 582 |
| | 582 of them with all other provers asked before the usual ones, so that every way to write an obligation is used: 16,485 calls | 582 |
| | 579 of them with SANY as the parser (`--parser sany`), which is the original SANY in Java | 579 |
| | 97 of them with 23 other sets of options: `--toolbox-vsn 2 --printallobs`, `-C`, `--summary`, `--strict`, `--verbose`, `--noflatten`, `--nonormal`, `--timing`, `-k`, `--stdin`, all flags of `--debug`, all options for fingerprints, wrong options and others | 97 each |
| | 21 scenes with provers that never answer: time limits, `stop` and `kill` from the Toolbox, interrupts and other signals | 21 |
| | tlapm's own 52 inline tests (`let%test`), translated too | all pass |
| `tlapm_lsp` | sessions with 579 of these modules: opening, code actions, renaming, proving, editing and proving again; about 107,000 messages from the server | 579 |
| | the 24 tests in tlapm's `lsp/test`, run against the port, and the server's 41 inline tests, translated too | all pass |
| `translate` | the 231 formulas that tlapm made in these runs, and 2,000 random ones with 7 sets of options | all |
| `zenon` | 519 obligations that tlapm made in these runs | see below |

The only things that are not compared are the paths of the two programs and OCaml's backtraces, which the port does not have.
The clock stood still in both programs, and random numbers started from the same seed, so times are the same too. The language
server sends states every half second while it proves something; of those only the last ones are compared.

**Zenon** keeps its formulas in a weak hash table. When OCaml's collector clears an entry, a later formula gets a new name for
its bound variable, so the names in Zenon's proofs depend on when the collector runs, which the port does not imitate
exactly. Of the 519 obligations about 450 gave the same output with the usual settings, and the port found every proof that the
original found; the others have other names or numbers in the proof. To see that nothing else differs, both programs were also
built with the ordinary hash table that `expr.ml` has in a comment beside the weak one. Then 515 were the same and none was
different; 3 did not end in 60 seconds with either program, and one only with the original.

Zenon stops when its memory gets larger than a gigabyte. It asks the collector for the size, and here the two collectors
cannot agree exactly, so close to that limit one of the programs may go on a little longer than the other.

**With real provers.** The runs above use recorded answers of the provers, so that both programs get the same ones. In another
one, a complete installation of the original and a complete one of the ports, made as described below, proved all 579 modules,
one prover at a time and without anything recorded (`tests/installations.ml`):

- 577 modules end in the same way with the same obligations proved, and 574 of them have the same output. In the other three a
  proof took longer, so there is one more message that says that it is still running.
- 6,212 of 6,217 obligations have the same result, from the same prover and for the same reason. The other 5 are long proofs by
  Z3, 4 in `AtomicBakery` and 1 in `Bakery`, which the port of Z3 did not end within the time that the module gives them.
- The original needed 1,027 seconds for all modules, the port 1,247 seconds.

That was before Z3 was built with a compiler profile. With it, the two modules were run three times: twice all of their 184
obligations had the same result, once one of them ran out of time. This is how long Z3 takes for the five, alone, in seconds of
processor time on a busy machine:

| Obligation | Limit | Original | Port |
|---|---|---|---|
| `AtomicBakery`, line 223 | 5 | 4.2 to 4.5 | 4.8 to 5.1 |
| `AtomicBakery`, line 297 | 5 | 3.4 to 3.6 | 3.8 to 4.3 |
| `AtomicBakery`, line 313 | 20 | 10.4 to 11.6 | 12.3 to 13.2 |
| `AtomicBakery`, line 315 | 20 | 11.4 to 11.6 | 13.0 to 14.5 |
| `Bakery`, line 370 | 60 | 42.1 to 43.9 | 48.5 to 50.7 |

So the first one depends on how busy the machine is. `--stretch 2` gives every prover twice the time.

## Speed

Zenon needs about 1.8 times the processor time of the original for the same search: 269 seconds against 144 for the 515
obligations. `tlapm` itself needs 1.6 times the time of the original on a large module (`VoteProof`, 50 seconds against 32).

## Reading the translation

- `V` is an OCaml value: a number with its lowest bit set, or a block. `vm` has the memory. `vm.f(x, Type.field)` reads a field.
- Functions whose types are known use plain numbers (`i64` for `int` and `char`, `bool`, `f64`); `unit` disappears.
  `i63(...)` brings a result back into the 63 bits of an OCaml `int`.
- `sp` is the first free place on a stack that the collector looks at. `x.keep(vm, sp + 1)` puts a value there because it is
  needed after something that allocates.
- Exceptions are Blood failures. Operands are evaluated from right to left, as OCaml's native compiler does it.
- A local function is a toplevel function whose name starts with the name of the function around it.
- Each program and each package has a namespace; OCaml's own library has none.

## Building

```
blood build main -o stla_ocaml
./stla_ocaml ptl_to_trp -i formula.ptl
```

The program to run is the name under which the file is called, or else the first argument. So one file can be `tlapm`,
`tlapm_lsp`, `zenon` and `ptl_to_trp`.

## A proof manager with all of its provers

The proof manager looks for its library and its provers beside its own directory. These commands, from the root of a checkout,
make a complete one in `$D`: `tlapm` and its language server, Zenon and `ptl_to_trp` from this directory, Z3 and LS4 from
`cpp`, Isabelle from `sml`. Nothing of the original is in it.

```
D=$HOME/stla; B=$D/lib/tlapm/backends; I=$B/Isabelle-install
mkdir -p $D/bin $B/bin $I/poly $I/heaps $I/etc
cp -r ocaml/library $D/lib/tlapm/stdlib
(cd ocaml && blood build main -o $D/bin/tlapm)
ln $D/bin/tlapm $D/bin/tlapm_lsp
ln $D/bin/tlapm $B/bin/zenon
ln $D/bin/tlapm $B/bin/ptl_to_trp
(cd cpp/ls4 && blood build --lto thin --pgo use=ls4.profdata -o $B/bin/ls4)
(cd cpp/z3 && blood build --lto thin --pgo use=z3.profdata -o $B/bin/z3)
(cd sml && blood build -o $I/poly/poly && $I/poly/poly --build isabelle --save $I/heaps/Options)
printf Isabelle2025 > $I/etc/ISABELLE_IDENTIFIER
$D/bin/tlapm Example.tla
```

Building takes about ten minutes and 9 GB of memory, the state of Isabelle half a minute. `cpp/README.md` says what the
`.profdata` files are and which version of Clang they need; without `--pgo` it works too, but Z3 is slower.

To make the Blood files again, build `translator` with dune and call it with `programs.txt`; the head of that file says which
directories it wants.

## Checking

- `tests/proofs.ml` runs tlapm and its port on modules and compares everything. `tests/prover.ml` stands in for the provers:
  it notes the calls and keeps the answers of the real ones. `tests/steady.c` stops the clock.
- `tests/sessions.ml` talks to the language server and to its port in the same way and compares their messages.
- `tests/commands.ml` lets provers hang and sends commands and signals to tlapm.
- `tests/inline` has what it takes to translate and run the tests that stand in tlapm's sources.
- `tests/compare.ml` runs an original program and its port on the same inputs and compares what they write and how they end.
  `tests/formulas.ml` makes random inputs for `translate`.
- `tests/programs` has small programs that test the translator and the runtime.
- With `STLA_OCAML=stress=1` in the environment the collector runs at every allocation and overwrites what is free, which
  finds references that it does not know.
