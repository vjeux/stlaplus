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
exactly. Of 519 obligations, 441 gave the same output with the usual settings; the others that ended in 20 seconds had other
names or numbers in the proof. To see that nothing else differs, both programs were also built with the ordinary hash table
that `expr.ml` has in a comment beside the weak one: 512 were the same, 3 did not end in 20 seconds with either, and 4 stopped
in the port at Zenon's limit for its memory, which counts words that OCaml's collector would already have given back.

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

The program to run is the first argument, or the name under which the file is called.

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
