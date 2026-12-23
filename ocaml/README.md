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
channels, structured output, signals, effects, the automata for ocamllex and ocamlyacc, number formats, and a collector. Like
OCaml's, it copies what survives next to each other, except what local variables refer to, since it cannot change those.
Functions in C that none of the programs needs are not there, BLAKE2 for example, or threads on several processors: a call of
one of them stops the program and says which one it was.

## What was compared

The original programs, built from the same sources, ran beside the port, and everything had to be the same byte for byte:
output, messages, exit code, the calls of the provers with their input files, fingerprints, and the other files.

| Program | Inputs | The same |
|---|---|---|
| `tlapm` | all 583 modules in its `test`, `examples` and `library`, run as its own tests do it: 4,144 calls of provers, 51,623 files | 583 |
| | 582 of them, twice in the same directory so that the second run uses the fingerprints of the first, which are printed as well | 582 |
| | 582 of them with all other provers asked before the usual ones, so that every way to write an obligation is used: 16,485 calls | 582 |
| | 579 of them with SANY as the parser (`--parser sany`): the original with SANY in Java, the port with the port of SANY | 579 |
| | 97 of them with 23 other sets of options: `--toolbox-vsn 2 --printallobs`, `-C`, `--summary`, `--strict`, `--verbose`, `--noflatten`, `--nonormal`, `--timing`, `-k`, `--stdin`, all flags of `--debug`, all options for fingerprints, wrong options and others | 97 each |
| | 21 scenes with provers that never answer: time limits, `stop` and `kill` from the Toolbox, interrupts and other signals | 21 |
| | tlapm's own 52 inline tests (`let%test`), and its test programs in `test/cli` (38 tests), `test/parser` (442 with small pieces of TLA+) and `test/sany` (31 that compare its parser with SANY), translated too | all pass; the parser's leave out the same 14 as the original |
| `tlapm_lsp` | sessions with 579 of these modules: opening, code actions, renaming, proving, editing and proving again; about 107,000 messages from the server | 579 |
| | sessions with 58 of them over TCP (`--port`) instead of standard input and output | 58 |
| | the 24 tests in tlapm's `lsp/test`, run against the port, and the server's 41 inline tests, translated too | all pass |
| `translate` | the 231 formulas that tlapm made in these runs, and 2,000 random ones with 7 sets of options | all |
| `zenon` | 519 obligations that tlapm made in these runs | see below |

Two of the sets of options depend on time: with 8 provers at once the order of the messages depends on which one ends first, and
with limits of 0.05 seconds on how busy the machine is. There up to 9 of the 97 modules differ, and as many when the original is
compared with itself.

The only things that are not compared are the paths of the two programs and OCaml's backtraces, which the port does not have.
The clock stood still in both programs, and random numbers started from the same seed, so times are the same too. The language
server sends states every half second while it proves something; of those only the last ones are compared.

**Zenon** keeps its formulas in a weak hash table. When OCaml's collector clears an entry, a later formula gets a new name for
its bound variable, so the names in Zenon's proofs depend on when the collector runs, which the port does not imitate
exactly. Of the 519 obligations about 450 gave the same output with the usual settings, and the port found every proof that the
original found; the others have other names or numbers in the proof. To see that nothing else differs, both programs were also
built with the ordinary hash table that `expr.ml` has in a comment beside the weak one. Then 515 were the same and none was
different; 3 did not end in 60 seconds with either program, and one only with the original.

Zenon stops when its memory gets larger than a gigabyte. It asks the collector for the size, which includes what was not
collected yet, and there the two collectors do not agree. So when a search gets that far, one of the programs goes on longer than
the other. This happened with two of the obligations: the port did about twice as much work before it stopped, without a proof
like the original.

**With real provers.** The runs above use recorded answers of the provers, so that both programs get the same ones. In another
one, a complete installation of the original and a complete one of the ports, made as described below, proved all 579 modules,
one prover at a time and without anything recorded (`tests/installations.ml`):

- 577 modules end in the same way with the same obligations proved and the same output.
- 6,215 of 6,217 obligations have the same result, from the same prover and for the same reason. The other 2 are long proofs by
  Z3, one in `AtomicBakery` and one in `Bakery`, which the port of Z3 did not end within the time that the module gives them.
- The original needed 1,051 seconds for all modules, the port 1,049 seconds.

In three other runs of these two modules, all of their 184 obligations had the same result twice, and once one of them ran out of
time. This is how long Z3 takes for those that come close to their limits, alone, in seconds of processor time on a busy machine:

| Obligation | Limit | Original | Port |
|---|---|---|---|
| `AtomicBakery`, line 223 | 5 | 4.2 to 4.5 | 4.8 to 5.1 |
| `AtomicBakery`, line 297 | 5 | 3.4 to 3.6 | 3.8 to 4.3 |
| `AtomicBakery`, line 313 | 20 | 10.4 to 11.6 | 12.3 to 13.2 |
| `AtomicBakery`, line 315 | 20 | 11.4 to 11.6 | 13.0 to 14.5 |
| `Bakery`, line 370 | 60 | 42.1 to 43.9 | 48.5 to 50.7 |

So the result depends on how busy the machine is. `--stretch 2` gives every prover twice the time.

**The tests of tla-ts.** [tla-ts](https://github.com/aidenybai/tla-ts) has 1,348 tests for `tlapm` with recorded results. The
complete installations of the original and of the ports, with their own provers and nothing recorded, gave the same result in
all of them: exit code, messages, and the input files for the provers. 1,096 of these results are also the recorded ones, with
both programs. The other 252 are not, with both programs in the same way: the recordings come from an older `tlapm` and another
version of Z3.

## Speed

Processor time for the same work, each pair measured side by side on a machine that others used too, so a tenth more or less says
nothing:

| | Original | Port |
|---|---|---|
| `tlapm`: 579 modules, with recorded answers of the provers | 136 s | 130 s |
| the largest of them (`VoteProof`) | 35 to 42 s | 36 to 38 s |
| `tlapm_lsp`: 579 sessions | 3,845 s | 3,840 s |
| `zenon`: 29 obligations that take it 0.4 seconds or more and end before its memory limit | 52 s | 56 s |
| `ptl_to_trp`: 231 formulas, a millisecond each | 0.3 s | 0.8 s |

The last line is the start of the program, which takes 2 milliseconds longer. For `VoteProof` the original needs 0.98 GB of memory
and the port 1.14 GB.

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
blood build main --lto thin --pgo use=ocaml.profdata -o stla_ocaml
./stla_ocaml ptl_to_trp -i formula.ptl
```

The file `ocaml.profdata` says how often each part of the program runs, which saves a sixth of the time. It needs the version of
Clang that wrote it (23), and the compiler warns when parts of it no longer fit. Without `--pgo` it works too. To make it again,
build with `--pgo generate`, run the programs on typical files with `LLVM_PROFILE_FILE=%p.profraw`, and put the results together
with `llvm-profdata merge -sparse -o ocaml.profdata *.profraw`. For that build, `"_exit"` in `runtime/sys.blood` and in
`package.blood` has to be `"exit"`, since the results are written at the end of the program.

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
(cd ocaml && blood build main --lto thin --pgo use=ocaml.profdata -o $D/bin/tlapm)
ln $D/bin/tlapm $D/bin/tlapm_lsp
ln $D/bin/tlapm $B/bin/zenon
ln $D/bin/tlapm $B/bin/ptl_to_trp
(cd cpp/ls4 && blood build --lto thin --pgo use=ls4.profdata -o $B/bin/ls4)
(cd cpp/z3 && blood build --lto thin --pgo use=z3.profdata -o $B/bin/z3)
(cd sml && blood build --lto thin --pgo use=isabelle.profdata -o $I/poly/poly && $I/poly/poly --build isabelle --save $I/heaps/Options)
printf Isabelle2025 > $I/etc/ISABELLE_IDENTIFIER
$D/bin/tlapm Example.tla
```

With `--parser sany`, `tlapm` starts `java` with SANY. The main program of this repository understands the same command line, so
it can stand for Java:

```
mkdir $D/sany; blood build --lto=thin -o $D/sany/java
PATH=$D/sany:$PATH $D/bin/tlapm --parser sany Example.tla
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
- `tests/inline` has what it takes to translate and run the tests that stand in tlapm's sources, and its test programs: small
  modules in place of the libraries for tests.
- `tests/compare.ml` runs an original program and its port on the same inputs and compares what they write and how they end.
  `tests/formulas.ml` makes random inputs for `translate`.
- `tests/programs` has small programs that test the translator and the runtime.
- `tests/roots.ml` reads all Blood files and looks for values that are still used after a call that may have moved them. It finds
  none in 23,497 functions. To see whether it works, each of the 36,611 places that put a value on the stack of roots was left
  out in turn: it noticed 35,417 of them. Ten of the others were looked at, and those values do not need to be there.
- With `STLA_OCAML=stress=1` in the environment the collector runs at every allocation and overwrites what is free, which
  finds references that it does not know.
