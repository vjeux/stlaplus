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
OCaml's, it copies what survives next to each other, except what local variables refer to, since it cannot change those. The
heap can take half of the memory, or half of what `ulimit -v` allows (a quarter in `tlapm`, whose provers need the rest). The stack can take a quarter of the memory, or an eighth of what `ulimit -v` allows, between 1 and 4 GB; when
it is full, `Stack_overflow` is raised, as in OCaml.
The functions of the system are the only C (`runtime/system.c`): for Linux and for Macs, always with the numbers that Linux has for
flags, errors and signals. A Mac has no `signalfd`, so there a thread waits for the signals and writes them into a pipe.
When the collector goes through everything, it marks what is alive in small steps, each after a collection of what is new, as OCaml
does it. So the program never stands still for long, see below under Speed. Until all is marked, no memory is given back, so the
port needs more of it than before.
Functions in C that none of the programs needs are not there, BLAKE2 for example, or threads on several processors: a call of
one of them stops the program and says which one it was.

## What was compared

The original programs, built from the same sources, ran beside the port, and everything had to be the same byte for byte:
output, messages, exit code, the calls of the provers with their input files, fingerprints, and the other files. All of these
comparisons were made with Blood 0.0.22.

| Program | Inputs | The same |
|---|---|---|
| `tlapm` | all 583 modules in its `test`, `examples` and `library`: 4,109 calls of provers, 43,136 files | 583 |
| | 579 of them as its own tests run them, with other provers and what they answer: 2,689 calls | 579 |
| | 579 of them, twice in the same directory so that the second run uses the fingerprints of the first, which are printed as well | 579 |
| | 579 of them with all other provers asked before the usual ones, so that every way to write an obligation is used: 10,280 calls | 579 |
| | 579 of them with SANY as the parser (`--parser sany`): the original with SANY in Java, the port with the port of SANY | 579 |
| | 97 of them with 23 other sets of options: `--toolbox-vsn 2 --printallobs`, `-C`, `--summary`, `--strict`, `--verbose`, `--noflatten`, `--nonormal`, `--timing`, `-k`, `--stdin`, all flags of `--debug`, all options for fingerprints, wrong options and others | 97 each |
| | 21 scenes with provers that never answer: time limits, `stop` and `kill` from the Toolbox, interrupts and other signals | 21 |
| | 378 small modules, one for each message that an input can reach: errors in the syntax, in names, levels, instances, proofs and actions | 378 |
| | the same 378 with SANY in Java as the parser for both | 378 |
| | 6,000 answers of SANY with random damage, made from its answers for 512 of these modules: 4,295 are refused, 2,901 of these with a part of the answer in the message | 5,999 |
| | 5,500 modules with random damage | 5,500 |
| | 129 situations with 276 commands: fingerprints that are old, damaged or of another program, files that cannot be read, wrong options, variables of the environment, outputs that are closed or full | 129 |
| | 432 proofs of Zenon that were made wrong on purpose and checked by Isabelle (`-C`): 124 changes do no harm and are accepted, with 260 tlapm names the proof that Isabelle rejected, and with 48 it ends with another error | 432 |
| | tlapm's own 52 inline tests (`let%test`), and its test programs in `test/cli` (38 tests), `test/parser` (442 with small pieces of TLA+) and `test/sany` (31 that compare its parser with SANY), translated too | all pass; the parser's leave out the same 14 as the original |
| `tlapm_lsp` | sessions with 579 of these modules: opening, code actions, renaming, proving, editing and proving again; about 107,000 messages from the server | 579 |
| | sessions with 58 of them over TCP (`--port`) instead of standard input and output | 58 |
| | 1,000 sessions with damaged messages: texts that are no JSON, values of another kind, wrong lengths, missing fields | 1,000 |
| | 52 situations: outputs that are closed or full, exceptions that nobody catches, packets that are none | 52 |
| | the 24 tests in tlapm's `lsp/test`, run against the port, and the server's 41 inline tests, translated too | all pass |
| `translate` | the 231 formulas that tlapm made in these runs, and 2,000 random ones with 7 sets of options | all |
| `zenon` | 521 obligations that tlapm made in these runs, and 5 other ways to write the proofs | see below |
| | 134 situations with 165 commands: its options, its input languages, the ways to write a proof, and what it cannot write | 134 |
| | 12,000 runs with inputs that have random damage, in its three languages | see below |
| small programs | `tests/programs`, written for the parts of OCaml that these programs use: order of evaluation, recursive values, numbers, times, signals, exceptions, a full stack | all |
| | programs made at random | see below |

Two more sets of options depend on time, and there the two programs do not always do the same:

- With 8 provers at once (`--threads 8`) the order of the messages depends on which one ends first. When the original is compared with
  itself, 1 to 3 of the 97 modules differ, and with the port 4 or 5.
- With `--stretch 0.01` tlapm gives itself 0.05 seconds of real time to prepare an obligation for a prover, so the result can depend on how fast
  the machine is and how busy. With the port that is here this was not compared again. With the next version 95 of the 97 modules are the same.
  The other two are `PConProof` and `WellFoundedInduction_proofs`. For one obligation in `PConProof` the original needs about 55 milliseconds on the
  machine of these runs and gives up, and the port about 38 (both measured under `strace`). In 30 runs with each, the original gave up in all
  30, and the port in 1. All obligations are proved either way. `WellFoundedInduction_proofs` ended with obligations that failed in 5 of 30 runs of
  the original and in 2 of 30 of the port. With five times as much time all 97 are the same.

**With which version.** On 25 December 2026 the port changed three times: the translator got recursive values and the names of functions
right, a new collector came, and calls that are the last thing a function does became jumps. The table has the numbers of all
comparisons, also of those that were made with an older port only. This was made again, and is the same as with the original, except where
the text says something else:

| | with the new collector | with the jumps, as the port is now |
|---|---|---|
| the 579 modules, and the same twice | yes | yes |
| with SANY as the parser | yes | yes |
| the 97 modules with other sets of options | yes | no, only with the next version, which is not here yet |
| with all other provers asked first; the four largest modules | yes | yes |
| provers that never answer | yes | yes, except for one scene that depends on time, see below |
| the 378 small modules, the modules with random damage | yes | no, only with the next version |
| the 129 situations of `tlapm` | yes, 125 of them | yes |
| the situations of Zenon and of the server | yes | yes |
| sessions with 579 modules | yes | yes |
| the sessions over TCP, the damaged ones | yes | yes |
| the 521 obligations of Zenon | yes | yes; one of them is close to a limit, see the known differences |
| the 521 obligations with ordinary tables | yes | yes, except for 5 that did not end with either program |
| `translate`, the 231 formulas | yes | yes |
| the small programs | yes | yes |
| programs made at random with recursive values | 3 new sets, 16,012 lines | 2 new sets, 12,486 lines |
| tlapm's own tests | yes; the 24 of `lsp/test` with a port that is not known | the 93 inline tests and the 442 of the parser: yes; the others only with the next version |

An earlier version of this table said that the comparisons of three more rows had been made with the jumps. They had been made with the version
before, because scripts named the wrong directory.

In the first run with the jumps 20 of the 21 scenes with provers that never answer were the same, and the test did not say which one was
not. After that, 17 more runs of all scenes gave the same each time, and so did 15 runs of the original against itself. When
single scenes were run again and again, one of them differed now and then: "stop what has not begun", where the Toolbox stops two
obligations before their turn. It differed in 1 of 22 runs with the port, and in 1 of 22 with the original against itself: one program
still said that an obligation is being proved, the other one already that it was interrupted. tlapm looks for such commands once in each
round of its loop, so this depends on time. It is likely that the first run had the same difference, but this was not seen.

The 432 changed proofs of Zenon were run again with the port as it is now, with its own Isabelle, Z3 and LS4: all are the same as with the
original.

2,000 new answers of SANY with damage gave the same, too: 1,172 are refused, 804 of these with a part of the answer in the message. Only an
older port was compared with the 6,000 before them, and with the 2,000 random formulas.

**The collector** marks in steps since 25 December 2026. The 14 small programs gave the same also while it marked all the time, and with a
collection at every allocation. In 97 modules it marked all the time, and before each of 678 times when it gave memory back it searched
everything again; nothing was missing. 28 mistakes were put into it, one at a time, and `tests/programs/marking.ml` finds all of them.
What one should know about it:

- One mistake was found only after the first of these tests had passed: the collector took numbers for references in a recursive value
  whose block it had noted before the numbers were there. `tests/programs/recursive.ml` found it.
- The model does not have everything: what it leaves out is said at the head of `tests/model/marking_tests.blood`.
- It needs more memory than the one before, see under Speed.

**Long sessions.** The language server went from one fiber to the next by calls that were no jumps, so its stack grew by about 2 KB for each
message and would have been full at some point. No comparison had shown it, since their sessions are short. Now 1.5 million requests in one
session gave the same answers as the original (`tests/long_session.ml`). The memory of the port went up to 108 MB in that session, and
the original stayed at 33 MB. The port collects everything for the first time when 32 MB are old. In a session with 300,000 requests
in which it did that all the time (`always=1`) it stayed at 26 MB.

**What stood beside the port.** For `tlapm`, `tlapm_lsp`, `zenon` and `ptl_to_trp`: the original programs, built with OCaml
5.5.2. In the runs with recorded answers both programs get the same answers, which come from the original provers: Z3, Zenon,
`ptl_to_trp`, LS4 and Isabelle2025. The others that tlapm can ask are not installed and answer "unknown". Four rows of the table
say nothing about provers: the 378 small modules and those with random damage never got to one, and in the damaged sessions and
the 52 situations of the server every call of a prover ends with an error at once. The comparisons in which Isabelle is asked
were made with an older port of Isabelle at first, and then repeated with the original: 223 of the 579 modules in each way of
running, the 4 largest, 97 with 23 sets of options, 27 of the sessions over TCP, 223 of the other sessions, the changed proofs
of Zenon, the situations, and the runs with real provers. While an answer is recorded a session takes longer, and then the two
servers can say different things. This happened in 1 of the 579 sessions, and in 2 of the 223 when they were repeated. With all
answers recorded these were the same each time, three times or more. The two Isabelles were also compared directly, on the 1,538
theories that tlapm wrote in these runs: 728 are accepted by both, 615 are refused by both, and 193 did not end within 30
seconds, tlapm's limit, with either. Two are left. One was accepted by the original after 23 seconds, and the port needed more
than 30 that time, but 18 in two other runs. With the other one the original had not ended after 15 minutes, and the port gives
up after half a minute because its stack is full. No theory was accepted by one of them and refused by the other.

The only things that are not compared are the paths of the two programs and OCaml's backtraces, which the port does not have.
OCaml's own settings in `OCAMLRUNPARAM` do nothing in the port, except `R`, which its library reads itself, and neither do the
variables `OCAML_RUNTIME_EVENTS_...`. With `PPX_MODULE_TIMER` the original server prints how long the modules of its libraries took
to start; the port says that it does not have them. Whether a NaN has a minus sign after an operation depends on the instruction
that a compiler takes for it, so that can differ.
The clock stood still in both programs, and random numbers started from the same seed, so times are the same too. The language
server sends states every half second while it proves something; of those only the last ones are compared.

**Zenon** keeps its formulas in a weak hash table. When OCaml's collector clears an entry, a later formula gets a new name for
its bound variable, so the names in Zenon's proofs depend on when the collector runs, which the port does not imitate exactly.
Of the 521 obligations 459 give the same output now. With the collector before it was 456, and both programs found a proof for the
other 65. In 64 of these proofs only such names differ, and in one a variable kept the name that it had in the input. To see that nothing else differs, both programs
were also built with the ordinary hash table that `expr.ml` has in a comment beside the weak one. With it, and with up to 8 GB
of memory, 517 obligations gave the same output byte for byte, none differed, and 4 did not end within 400 seconds with either
program. With the new collector it was 516, and the one that is missing did not end within that time with the original. With the port as it is
now it is 516 again, and 5 did not end with either program. In 5 other ways to write the proofs 514 were the same, none differed, and 7 did not end within 60 seconds; that was with the port of 24 December. The inputs
with random damage: 11,665 of 12,000 runs gave the same, 55 differed and 280 did not end within 20 seconds with one or both. With the port as
it is now it was 11,625, 55 and 320: 277 of these ended with neither, 9 only with the port and 34 only with the original. 28 of those 43 were run
once more with 180 seconds, and 27 were the same; in the last one both stopped at the limit for the memory, with a different number of warnings.
Those that differed with the port of 24 December were run once more: this time 56 differed, and with the ordinary tables and up to 6 GB of memory 52 of these
were the same, none differed, and 4 did not end within 60 seconds with either program. And 4,000 inputs with random damage were
run with the ordinary tables only: 3,824 were the same, none differed, 175 did not end within 60 seconds with either program,
and 1 only with the port. That one takes the original 47 seconds and the port 63, and both write the same.

Zenon stops when its memory gets larger than a gigabyte. It asks the collector for the size, which includes what was not
collected yet, and there the two collectors do not agree. And it asks only after so many steps as it did in the last 0.3 seconds
of processor time. So a search that gets that far ends a little earlier or later each time, in both programs: for one of the
damaged inputs the original wrote between 2,973 and 3,294 warnings before it stopped, the port between 3,030 and 3,144.

**With real provers.** The runs above use recorded answers of the provers, so that both programs get the same ones. In another
one, a complete installation of the original and a complete one of the ports, made as described below, proved all 579 modules,
one prover at a time and without anything recorded (`tests/installations.ml`):

- With the port of 24 December all 579 modules ended in the same way with the same obligations proved and the same output, and all
  6,217 obligations had the same result, from the same prover and for the same reason.
- With the port as it is now, and Z3, LS4 and Isabelle as they are now, 6,216 of the 6,217 obligations had the same result. The other one
  is number 75 of `AtomicBakery`. Z3 has 5 seconds for it, and it takes about that long: the original 4.3 to 5.2 seconds of processor time
  in 5 runs, the port 4.7 to 5.4. In 4 more runs of the module the original proved it 3 times and the port never. With twice the time
  both prove it. With three times the time it was proved in 40 of 40 runs, with each of the two tlapms and each of the two versions of Z3.
- In that run 575 modules had the same output. In 3 of the others there is one message more: tlapm says that an obligation is being proved
  when a prover needs more than 3 seconds, and there it took the port 3.0 to 3.3 seconds and the original 2.1 to 2.6. This did not come
  again when these 3 modules were run 4 more times with each.

The original was tlapm with its Zenon, `ptl_to_trp` and LS4, built from the same sources, Z3 5.4.1 as it is distributed, and Isabelle2025
with the TLA+ theory made as tlapm's own build does it. Earlier runs with an older port of Z3 had up to
6 obligations that it did not end in time. The 5 of one such run are long proofs in `AtomicBakery` and `Bakery`, which come close to
their limits with the original too. So the result can depend on how busy the machine is; `--stretch 2` gives every prover twice the
time.

**The tests of tla-ts.** [tla-ts](https://github.com/aidenybai/tla-ts) has 1,348 tests for `tlapm` with recorded results. The
complete installations of the original and of the ports, the same as above, with their own provers and nothing recorded, gave
the same result in all of them, also with the port as it is now: exit code, messages, and the input files for the provers. 1,096 of these results are also the
recorded ones, with both programs. The other 252 are not, with both programs in the same way: the recordings come from an older
`tlapm` and another version of Z3.

**One damaged answer of SANY** is not the same. In it a module refers to itself, so reading it does not end. The port gives up after
50 seconds with "Stack overflow". The original was still running after 49 minutes, when it was stopped; after 42 minutes it had 25 GB of
memory. Neither of them had printed anything until then.

## Whether anything was lost

A translator can lose something without a sound: an expression whose value nobody uses can still raise an exception, print or
change something. Comparisons find that only if they get there. So the translator follows everything on its way and stops if
something is missing. The count begins at the typed trees of the OCaml compiler, in the moment they are read from their files,
before the translator makes a form of its own: 642,785 numbers for 471,153 expressions, 143,964 patterns, and 27,668 marks that
say whether a pattern of a `match` is for values or for exceptions. At the end every number must have been looked at.

**From the typed tree to the translator's tree.** Each expression must have become a node of the translator's tree that is still
there, or have a reason. This is what the sources of the four programs and of the libraries have, and it adds up to the last
one:

| In the typed trees | | What became of them | |
|---|---|---|---|
| applications | 81,000 | a node of the tree | 327,251 |
| names | 202,676 | the name of a function that is called: the call has it | 73,625 |
| constructions: tuples, constructors, records, arrays | 87,809 | a part of a larger constant, or the rest of a list | 48,000 |
| constants | 33,991 | a function that has a name | 11,882 |
| `let`, `if`, loops, sequences | 31,138 | in the tests that stand in the sources of tlapm and its server, which only a test program runs | 7,605 |
| functions | 15,138 | a tuple whose parts are used on their own | 1,515 |
| `match` | 7,338 | the `false` of `assert false` | 652 |
| assignments | 3,325 | a reference that became a variable | 415 |
| `raise` and `assert` | 1,439 | a literal in the text of a comparison | 118 |
| `try` | 496 | a second name for a constant, a parameter of a class, a name that no case looks at, `()` | 90 |
| others | 6,803 | | |
| **all** | **471,153** | **all** | **471,153** |

What can raise, catch, call or change something is also looked for by its place: from its first to its last character, as often
as the source has it there, and of the same kind. These are 77,690 places: 58,327 calls, 1,451 methods, 11,495 operations and 852
functions in C, 3,542 assignments, 862 assertions, 540 `raise`, 594 handlers, 24 new objects, and 3 patterns of a `let` that may
not fit. All of them are there. Every `match` and every function with cases covers all values, so none of them can fail.

**From this tree to the text.** Every node has a number too, which goes into the Blood text in front of what the node becomes, and
is taken out when the file is written. Of 341,541 nodes 296,023 arrive, 41,899 are in functions that no program uses, and 3,619 have
a reason: 2,336 only make a value that nobody uses, 773 are parameters that stay the same when a function calls itself, and so
on. A reason is not believed. Where a value is thrown away, the translator looks again whether anything in it can raise, write,
or call something; where code is left out behind something that always raises, a second analysis has to say that too.

**The order.** What the parts of an expression do has to happen in the order in which OCaml's native compiler does it. When all
changes to its tree are done, the translator looks at every pair of parts of which one can raise or change something and the
other one can do that too, or reads what can change: 29,650 pairs, all in OCaml's order. Where operands are written into the
text it looks again, at 4,289 pairs. Not looked at in this way are 16 calls with too few arguments, which were read one by one
and have at most one part that does anything, 248 functions with default values and 26 objects; for those there are the small
programs in `tests/programs`. The modules of the four programs also start in the order in which OCaml's linker puts them.

**Where results go.** A recursive value that is no function, as in `let rec l = 1 :: l`, exists before it is complete: OCaml's
compiler makes a block for it first, and puts the value into this block at the end. Which values need such a block, how large it
is, and which ones are computed first is what the compiler itself says: the translator calls the part of it that decides this
(`Value_rec_compiler`). Then it looks at each value that is put into a block. The block must have been made before, in the same
function, for this value and no other. So no result can get into a block that something else has too, like the one that all empty
arrays share. When the program runs, the port looks at size and tag again and stops if they do not fit.

**Beside OCaml's own code.** The translator also lets OCaml's compiler make its own code for every unit (the form it calls Lambda),
and compares two things that do not depend on any rule of the translator:

- The blocks for recursive values: how many there are, of which kind and of which size. In the units that the four programs use
  there are 49, and the compiled original has the same number in each of its files.
- All texts, among them the names of exceptions, functions and source files, and all places in a source file that an `Assert_failure` or a
  `Match_failure` names: 13,520 when they are counted by unit. Each one in OCaml's code has to be in the translation and the other way
  round.

The finished port was compared with the finished originals as well. Of the 8,369 texts in the port, 21 are in none of the four
original files: 15 from the replacements in `own`, the directory where Zenon looks for its files, one for Windows, and 4 in code of
`isabelle.ml` that OCaml throws away because its list is always empty. And a build that stops when something is written into constant
data, which includes the block of the empty arrays, did not stop in 579 modules, 97 sessions of the language server, 231 formulas and
130 obligations of Zenon. The modules, sessions and formulas gave the same as the original. Of the 130 obligations 115 did, 14 have other
names of bound variables, and 1 did not end within 60 seconds with either program. This build was made before the new collector.

**Modules of the libraries.** Only the ones that the programs refer to start in the port: 614 of the 971 modules in the original
`tlapm_lsp` do not, 256 of 426 in `tlapm`, and one each in `zenon` and `ptl_to_trp`. In all four, one of these is the module that ends
the program. To see whether the others leave anything behind, the original programs were stopped after the start of each module.
Everything that can be reached from the toplevel values of the modules that the port has too was compared with what it was before, and
so were the runtime's named values, its signal handlers, the values of the domain, and whether it records backtraces. 13 of the other
613 changed something, in `tlapm` 5 of 255:

- texts for exceptions that nothing in these programs raises, and Core's report of an exception that nobody catches, which the port has
  in `own/re2.ml`;
- names under which C code finds what belongs to effects, threads, Core and Re2;
- counters that only statistics ask for, or that number things: nothing prints these numbers, and their order is the same;
- a random state for Base and a function at the end for tests, which nothing in these programs uses;
- the place for temporary files, which the port looks up when it needs it;
- that backtraces are recorded, which `tlapm` and its server switch on themselves.

This does not see what a module does elsewhere, in memory that belongs to C code or in the system.

The modules of the libraries that start in both programs do so partly in another order. So the original programs were stopped in
the same way after each of these too, and where two of them that are in another order change the same thing outside of
themselves, their sources were read. These things are names under which C code finds exceptions, texts for exceptions, each for
a different one, and numbered keys for values of the domain; and of these modules only `Format` leaves a function for the end of
the program. None of that depends on the order. What a module only reads when it starts was not compared.

**Patterns.** The translator makes tests out of the patterns of a `match`, a `function`, a handler, a `let` or a parameter. All
14,500 of them are tried out while they are translated: `translator/probe.ml` makes values from the patterns, with something else
in some places, 552,194 in all, and runs the tests on them. They must choose the same case, give the same values to
its variables, and ask the same guards in the same order, as the patterns do when one reads them one after the other.

**Planted mistakes.** To see whether these checks work, 56 mistakes were put into the translator, one at a time: a `let` whose
expression is not translated, or translated and then forgotten; a case, a guard, a handler, a default value, half of an
or-pattern, a constant or an assignment that disappears; `A || error "..."` that is thrown away; tests, operands, arguments or
statements in the wrong order; a guard that is asked twice; a kind of code that it has to refuse and takes. 55 of them were
noticed: by a stop on these programs or on the small ones in `tests/programs`, or because `tests/programs/refused.ml` was not
refused as it should be. The other one is the order in which `let (lazy x, lazy y) = (a, b)` forces its two parts. A small
program shows it. These programs and the libraries that they use have no lazy patterns: the translator was made to say each one that it
comes to, and it said none there, and 7 in the small programs.

7 more were made for the checks of where results go and of OCaml's own code, and all 7 were noticed: recursive values without a
block, with one of another size, made after its use, with the block of another value, or in another order, and names of functions that
are made up. All 63 were run again on 25 December 2026 with the translator as it is now, with the same result. The
translator from before the change for recursive values, with the new comparison beside OCaml's code added to it, is stopped by it for each of the 21
functions named below.

**Programs made at random.** `tests/random_programs.ml` writes OCaml programs that raise, print, change and match all the time.
50 sets of them, 4,809 files, gave 213,895 lines of results with OCaml's compiler: values, exceptions, and what was printed on
the way. All were translated with the translator of 24 December, and 3 of the lines are not the same.

44 of the sets are older than the refusals below and have 7,105 places that the translator refuses now. 218 of their files, with
a shift by 63 or more, were left out, and for the others the translator was told to take the matches anyway. The 3 lines are
from one file of these sets and come from a lazy pattern in one of several cases. The other 6 sets have no such places, and all
of their 25,262 lines are the same.

**What this found.** These mistakes were in the translation, and were repaired. The recursive functions, the order of a `let rec`, the names
of functions, and the calls of something that is no function are from 24 and 25 December 2026:

- `match a, b with` evaluated `b` first. OCaml evaluates everything from right to left, but not the parts of a tuple that is matched.
  `let (p, q) = (a, b)` matches each part as soon as it has it. A function that is not known was evaluated before its arguments,
  and OCaml does it after them.
- A function or a value of type `unit` that got an argument it does not use lost what the argument does. These programs have no
  such place: the translator was made to say each argument that is not passed on although it does something. It said none in the four
  programs, and 9 in the small ones.
- When the stack was full, the port crashed. OCaml raises `Stack_overflow`, which tlapm reports. Now the port does that too, and
  goes as deep as the original or deeper.
- 70 exceptions of libraries had shorter names in messages: `Eio.Fs.E` for `Eio__Fs.E`.
- A recursive function behind a `let`, as in `let rec f = let x = ... in fun n -> ...`, did not get a block. A small program
  for the collector showed it. The comparisons that were published with the first two versions of this directory had been made before
  and had not shown it. Which of them were repeated with the corrected port is said above. There are 21 such functions:
  - 18 print values in `src/sany/xml.ml`. They found `()` where the next function should have been, and calling that did nothing. So
    with `--parser sany` some messages left out what is inside: for a damaged answer of SANY, but also for an ordinary module with
    `BY DEF` and the name of an assumption such as `C = C`. Only the text of messages was wrong. The exit code was the same.
  - Two read `DocumentSymbol` and `SelectionRange` in the language server's library. They read what a client gets as an answer, and
    the server does not do that: no function that the four programs can get to calls them. This was looked up in the Blood files, over
    calls, functions that are values, constants with functions in them, and toplevel values.
  - One, an operator in the library `psq`, was written over the block that all empty arrays share, each time the language server
    started. Then an empty array looks like a function: comparing it with `=` stops with an error, and its hash is another one.
    A build that stops when an empty array gets to a comparison, a hash or structured output gave the same as the original for 579
    modules and for 97 sessions of the server. So no empty array got there in these runs.
- The values of a `let rec` were computed in the order of the source. OCaml first computes those that do not refer to the others.
  This changed the order in two modules of `tlapm`, `method_prs.ml` and `e_parser.ml`. There 27 values are computed first now, as in OCaml.
  All of them are pieces of a parser, built from others by functions that only make a record with a function in it, so nothing depends on the
  order; these functions were read.
- `__FUNCTION__` was `Xml.xml_to_entry_kind`, and OCaml says `Tlapm_lib__Xml.xml_to_entry_kind`. The same messages have these names.
- Calling something that is no function did nothing. OCaml's type checker does not let that happen, but a mistake in the translation
  would go on without a sound, as this one did. Now the program stops.
- In the language server an exception that nobody catches is reported by the library Core, in its own words.
- `--stretch nan`, and times that do not fit into the calendar, had other errors.

Random programs and small tests found these, too. The four programs have no such place, so their Blood files stayed the same:

- A guard after alternatives, as in `(1, _) | (_, 2) when g ()`, ran again for each alternative that fits. OCaml asks it once. The programs
  have 52 guards after alternatives, and in none of them can two alternatives fit at once: OCaml's own compiler was asked about these
  patterns. In the small programs it can happen in 14 places.
- `Match_failure` named the cases of a function that takes a tuple. OCaml's native compiler names the whole function then.
- OCaml's native compiler does not always do a shift by 63 as it is defined: `float_of_int (3 lsr 63)` is 7 there, and 0 in
  bytecode. The translator stops at such a shift. There is one, in a function that nothing calls, by the
  same search as above. With 10 numbers, among them the largest and the smallest, OCaml's native code and its bytecode gave the same.
  `programs.txt` names it.
- With a lazy pattern in one of several cases, OCaml's native compiler can force the lazy value for a case that no value comes to.
  And when a guard changes a mutable field or an array that a later case looks at, the later case may see what was there before. The
  translator stops at both. `tests/programs/refused.ml` has all kinds of code that it has to refuse, and it names each of the 5 places.
- When the code of a character that is a constant was matched with numbers, the Blood text was refused by the compiler.

**Known differences that remain.** Zenon gives up when its heap is larger than a gigabyte. It asks the collector for the size, and the answer
includes what was not collected yet. For one of the 521 obligations, line 610 of `BPConProof`, the port comes much closer to this limit than the
original. The cause is known: in this search the port collects everything 6 times, and the original 21 times. So the heap of the port goes up to
1,015 MB, and that of the original to 741. With a limit of 800 MB the original finds the proof, and with 700 not. The port did not find it with 920 MB, and found it with 940
in 5 of 9 runs. With the usual limit it found it in 86 of 86 runs, although its heap is over a gigabyte for a quarter of a second there: Zenon
asks only now and then, and did not ask at that moment. The next version of the port, which is not here yet, did not find it in 10 of 86 runs.
So this is repaired first. Both programs need nearly all of the 20 seconds that the module gives Zenon for this proof: with real provers the
original found it in 4 of 6 runs, and the port in 3 of 4.

When the standard input of the language server is something that `poll` cannot look at, for example a directory that was opened only by its
name (`O_PATH`), the port stops with an error of its own. The original says that this only works on macOS. The next version does that too.

Some calls that are jumps in OCaml still need the stack here: those with more than six words of
parameters, where the memory, the place on the stack of roots and the variables of outer functions count too. In the machine code there are
220 of them from the translated programs to functions that are not known, and a few groups of functions that call each other like this:
in the reader of format strings, in the manual pages of Cmdliner, and `normalize` in `m_elab.ml`. They go as deep as their input is
long, and in the language server it matters: each proof leaves about 70 KB behind.
A session with 2,000 proofs grew to 170 MB, where the original stays at 34 MB. The answers are the same. This is being changed. When the stack is full, the program ends with `Stack_overflow` where the original goes on.

`==` can say something else than in the original for constants, and for what a small function
makes from constants. OCaml keeps equal ones only once within a module, also equal floats; the port does that for some of them
only. In a small test it also said yes once where OCaml says no, for an empty array. Of the 41 uses of `==` and `!=` in the four
programs 10 compare numbers. The other 31, and 4 places that hand `==` to another function, were read. They compare formulas of
Zenon, of which there is only one each in both programs, values that the program has made before and looks for again, and
constants without parts. In one place, a cache for levels, a "no" only means that something is computed again. The 112 uses in the
libraries were read as well. 16 compare numbers. The others compare something with a value that was read or returned a moment before,
objects that can change and so are never the same as another one, functions that have a name, constructors without parts, or
`Lexing.dummy_pos`, which only that module hands out. In `Map`, `Set` and `psq` a "no" means that an equal value is built anew. None
of them compares two constants that were written in two places.

## Speed

Each pair was measured side by side, several times where there is more than one number, on a machine that others used too, so a tenth
more or less says nothing:

| | Original | Port |
|---|---|---|
| `tlapm`: 579 modules, with recorded answers of the provers, from start to end | 109 s | 106 s |
| `tlapm`: `VoteProof`, processor time | 32.7, 32.8, 30.6 s | 34.9, 34.8, 33.2 s |
| `tlapm`: `BPConProof`, the largest module, processor time | 324, 337, 347 s | 310, 324, 339 s |
| `tlapm_lsp`: 58 sessions, from start to end | 396 s | 396 s |
| `zenon`: 29 obligations that take it 0.4 seconds or more and end before its memory limit, processor time | 58.4, 53.3, 52.5 s | 57.8, 52.8, 51.8 s |
| `ptl_to_trp`: 231 formulas, processor time | 0.1 s | 0.5 s |

How long the program stands still for its collector, at the longest, in one run each:

| | Original | Port | Port with the collector before |
|---|---|---|---|
| `PConProof` | 1.4 ms | 1.1 ms | 28 ms |
| `WellFoundedInduction_proofs` | 2.9 ms | 1.7 ms | 101 ms |
| `VoteProof` | 8.3 ms | 2.1 ms, and 2.6 ms since calls became jumps | 658 ms |
| `BPConProof`, the largest module | 40.5 ms | 2.8 ms | 2,776 ms |

The time for a whole module did not change: `VoteProof` took 32.9, 31.8 and 32.3 seconds of processor time with this collector and 33.4,
33.2 and 32.7 with the one before. With the jumps it takes 32.5, 31.2 and 32.3, and the original 32.9, 31.6 and 32.9 beside it. But it needs more memory: 1.27 GB for `VoteProof` where it was 1.08 before, and the original has
0.93, and 5.8 GB for `BPConProof`.

The last line is the start of the program, which takes about 2 milliseconds longer. The four programs are one file of 11.3 MB; the
original ones have 15.7 MB for `tlapm` alone.

## Reading the translation

- `V` is an OCaml value: a number with its lowest bit set, or a block. `vm` has the memory. `vm.f(x, Type.field)` reads a field.
- Functions whose types are known use plain numbers (`i64` for `int` and `char`, `bool`, `f64`); `unit` disappears.
  `i63(...)` brings a result back into the 63 bits of an OCaml `int`.
- `return f(...)?` stands where a call is the last thing that a function does and OCaml jumps. Blood jumps only if this is written
  there, and only if the function has given nobody the address of something on its own stack.
- `sp` is the first free place on a stack that the collector looks at. `x.keep(vm, sp + 1)` puts a value there because it is
  needed after something that allocates.
- Exceptions are Blood failures. Operands are evaluated from right to left, as OCaml's native compiler does it.
- A local function is a toplevel function whose name starts with the name of the function around it.
- Each program and each package has a namespace; OCaml's own library has none.

## Building

Z3 and LS4 are parts of `tlapm`, as packages, and Blood wants all packages of a program in one directory. So copy them here first, and the one that both need:

```
cp -r ../cpp/z3 ../cpp/ls4 ../cpp/memory .
blood build --lto thin --pgo use=ocaml.profdata -o stla_ocaml
./stla_ocaml ptl_to_trp -i formula.ptl
```

The file `ocaml.profdata` says how often each part of the program runs, also of Z3 and LS4, which saves a sixth of the time. It needs the version of
Clang that wrote it (23), and the compiler warns when parts of it no longer fit. Without `--pgo` it works too. To make it again,
build with `--pgo generate`, run the programs on typical files with `LLVM_PROFILE_FILE=%p.profraw`, and put the results together
with `llvm-profdata merge -sparse -o ocaml.profdata *.profraw`. For that build, `oc_exit` in `runtime/system.c`
has to call `exit` instead of `_exit`, since the results are written at the end of the program.

The program to run is the name under which the file is called, or else the first argument. So one file can be `tlapm`,
`tlapm_lsp`, `zenon`, `ptl_to_trp` and `isabelle`.

For Linux on ARM and for Macs it is made on Linux with `--target linux-arm64`, `macos-arm64` or `macos-x64`, like the main program.

## Limits that count work

`tlapm` gives each prover some seconds and stops it when they are over: 10 for Zenon and LS4, 5 for Z3, 30 for Isabelle, or what stands in
the proof (`SMTT(20)`) and in `--stretch`. That goes by the clock, so whether a proof is found depends on how fast the machine is and on
what else it does. [An issue of tlapm](https://github.com/tlaplus/tlapm/issues/281) is about that; for Z3 it has `SMTT("r5")`, which counts, and for
the others nothing.

Here the provers count what they do, and a limit is an amount of it. This is one of three places where the programs are not the originals, the
others are below. The changes are in three patches, which the translators read: `ocaml/limits.patch` for tlapm, `cpp/z3/limits.patch` and `cpp/ls4/limits.patch`. Zenon and
Isabelle need none, their runtimes count.

| Prover | What is counted | A second is |
|---|---|---:|
| Zenon, `ptl_to_trp` | words that it allocates | 110 million |
| Isabelle | words that it allocates, and 4 for each function that starts | 1,000 million |
| LS4 | propagations | 30 million |
| Z3 | bytes and objects that it allocates, its own steps of `rlimit`, digits of long numbers, each round of a loop, and each call of a function that calls itself | 14,000 million |

- **A limit can only end a search.** No prover answers anything else because of it, so no wrong proof can come from it. Without a limit every
  prover does the same steps as before: 3,494 of the 3,505 questions that tlapm asks for its 582 modules give the same output, for Z3 with the same statistics. The other 11 are for
  Isabelle, and neither program answers them within five minutes.
- **A second is what a fast machine does in that time, or more.** On a machine of 2024, every question that the programs without the limits
  answer within tlapm's seconds is answered within the limit. Of 904 random questions about products of numbers, which tlapm does not ask, one is not: Z3 needs 1.6 seconds for it, and
  gives up after 1.9.
- **It ends at the same place in every run.** 127 questions that take Z3 longest were asked twice, 30 and 150 at a time: the same answer
  each time, and 99 of them end with the limit. All 582 modules print the same with 24 and with 160 of them at a time on a machine with 176
  processors.
- **What it costs:** a question without an answer takes longer until it is given up. On that machine Z3 needs 2 to 14 seconds for its
  limit of 5 (4 in the middle, 102 questions) and Isabelle 45 to 103 for its 30 (11 questions). On a slower one it is more.
- `rlimit` alone is not enough for Z3. It does not see some long loops, so with the same number one question needs 8 seconds and another 400. Up to version 1.28.0 six such
  places were counted, which had been found one by one. Questions with products of variables came to others: of the 904 random ones, one was still going after 200 seconds, and giving up
  took 28 seconds in the middle. Now it takes 7, and 17 at most. The translator counts 14,542 places: each round of a loop that calls something, and each call of a function that
  calls itself, except in C++'s library and in Z3's directory `util`, see `counts` in `cpp/z3/translate.txt`.
- Three questions that Z3 answered within its limit in 1.28.0 are given up now. All three are from `Bakery`, and the original needs 7 to 10 seconds for them, more than tlapm gives it.
  All 76 obligations of this module are proved as before.
- **For your own provers nothing changes.** `tlapm` asks each program whether it counts (`STLA_LIMIT=ask`, `-counts-work`). One that does not say so
  is stopped by the clock. The ones that count also have a deadline by the clock, 60 times as long, in case one hangs without doing anything.
- `STLA_LIMIT=5000 zenon ...` gives a prover a limit by hand, in thousandths of a second, if it runs as a program; for LS4 it is `-limit=5000`, for Z3 `-limit:5000`.

## tlapm starts no other program

For one trivial theorem the original starts about 20 programs before and after the prover: shells, `ps` to find out how it could kill a prover, `mkdir`,
`cp`, `ls`, `tail` and `rm` for the history of the fingerprints, each prover for its version. It also reads its own file, for a checksum that
is only needed with `TLAPM_CACHE`. Here it does the same itself: `ocaml/starts.patch`, behind `ocaml/limits.patch`. `tlapm --version` takes 5 ms instead of 49,
and a run for that theorem without a prover (`--noproving`) 19 instead of 70 on the machine of these measurements. The provers are parts of the program, see below, so nobody
has to ask them for their versions; `built_in` in `src/params.ml` is the list. What is left are provers of your own, and Java for `--parser sany`.

What the original does is kept: the same files with the same modes, owners, access lists and times to the nanosecond, also after errors, and the messages of
`mkdir`, `ls` and `rm` in GNU's words. Four things are different, and are meant to be:

- From the eleventh run on, the original removes the oldest directory of the history with ``rm -rf `ls -1td … | tail -n +11` ``. The shell takes a name with a blank in it
  for two. With `--cache-dir "/home/me/my work/cache"` that is `rm -rf /home/me/my work/cache/…`, and a directory `/home/me/my` is gone. Here only the old history goes.
- With `` ` `` in the name of the cache, that line of the original also prints an error of the shell.
- Without `ps` in `PATH` the original ends at once. Here it isn't needed on Linux.
- The original starts `ps` each time it stops a prover, and that takes it about 10 ms. Here a prover is stopped at once. That is quicker than the shell that starts it, so the shell is
  made to stand still first, and what it has started by then is stopped with it (`linux_kill_tree` in `src/system.ml`). Versions 1.29.0 to 1.32.0 didn't do that: a prover that was stopped
  within some milliseconds after its start could go on in the background. With several provers at a time, the messages
  about other obligations can therefore come before those about the one that was stopped, instead of behind them. That shows in one of the 21 scenes of
  `tests/commands.ml`, "stop one of two". With 15 ms of waiting in front of each kill, in the same sources built with OCaml, it is as with the original. In "time limits, two provers"
  the order changes, too, but there it also does from one run of the original to the next.

Two tlapm at the same time in one directory can end with an error, here as well as in the original: they take turns with one file. In 40 runs of the original
there were 2.

`tests/history.ml` does 115 runs with each of the two programs, in 23 ways, and compares the cache after each: names, modes, owners, access lists, sizes, content without its
dates, and the times of what is older than these runs. The only run that differs is the one with `` ` ``. All 582 modules print the same as the original's. On a Mac this was not tried.

## The provers are parts of the program

The original writes each question for a prover to a file and starts `/bin/sh`, and that starts the prover, which reads the file; for LS4 there are two, `ptl_to_trp -i FILE | ls4`. Here all of them are
parts of this program: Z3, LS4 and Isabelle as packages (`cpp/z3`, `cpp/ls4`, `sml`), Zenon and `ptl_to_trp` as they always were in this directory. `tlapm` gives them the question in memory, and they answer on
a thread: `ocaml/inside.patch`, behind the other two. No process is started for them, and no file is written.

| | Original | 1.29.0, with processes | Here |
|---|---:|---:|---:|
| A quick question for Zenon, from `tlapm`'s side of it to the answer | 19.1 ms | 17.0 ms | 6.6 ms |
| The same for LS4 | 7.1 ms | 9.3 ms | 3.5 ms |
| The same for Z3 | 15.0 ms | 11.3 ms | 7.2 ms |
| The same for Isabelle | 227.3 ms | 35.6 ms | 22.1 ms |
| `THEOREM TRUE OBVIOUS`, everything together, by the clock | 83.3 ms | 28.0 ms | 6.6 ms |
| Programs that are started for that | 24 | 14 | 1, `tlapm` itself |
| Programs that are started for all 582 modules | 20,028 | 14,554 | 583 |

The first four are the processor time of a module with 100 small theorems, one at a time, less that of the same module without proofs. All 582 modules together, 12 at a time, need 1,079 seconds of the processor instead of 1,431, and 1,109 with 1.29.0:
most of that goes into long searches. The 583rd program is a shell that looks for `cvc3`, which one module asks for and which isn't installed.

- **The question isn't a text any more, except for Isabelle.** The parsers are the same, but they get their tokens from `tlapm` instead of finding them in a text: `Smtlib.tokens`, `Zenon.tokens` and `Ls4.tokens` write them,
  `scan_told` (`cpp/z3/limits.patch`), `told_token` in Zenon and in `ptl_to_trp`, and `nextTold` (`cpp/ls4/limits.patch`) read them. They are the ones that the prover would have found itself: for the 582 modules
  that is so in all 2,682 questions for Z3, 464 for Zenon and 240 for `ptl_to_trp`. If Zenon would refuse something, such as a letter outside of ASCII in a string, it gets the text, so that its message is the same.
- **Isabelle** gets the same theory as before, as a text in memory. What it has proved already, Pure and the TLA+ theory, is in the file `heaps/Isabelle`. It is read once, and each question sees it in a memory of its own, where the
  system copies a page when somebody writes into it. A question has one thread of ML here, instead of up to 8: it needs less in this way and isn't slower, since hardly anything in a single proof can be done at the same time. `tlapm -C`, which
  checks a whole module, has as many as before. All 266 different questions of the 582 modules get the same answer as from the program that Isabelle was before, with the same text, but for one line in two of them that is chance there, too.
- **The answers of the others.** For Z3, 3,237 of 3,477 questions get the same answer with the same statistics, 238 reach the limit of one second in both, and two have another line number in a message, because there are no lines now.
  All 223 different questions for LS4 get the same text as before. Of 456 for Zenon all get the same verdict as from the program that this directory had before. 434 proofs are the same as the original's apart from the
  names of bound variables, which depend on when a collector runs (see "Zenon" above), and three times Zenon reaches its limit where the original goes on and then says that it has no proof.
- **Each question has a memory of its own,** and they share nothing. What Z3 does before the first declaration is done once and copied for each question. When a question is over, its memory is given back, or for Isabelle it is
  cleared for the next one.
- **Zenon begins with a smaller table.** Its table for expressions had room for a million of them from the beginning, and filling that with zeros took most of the time of a small question. Now it begins with
  9,973 places and grows, as OCaml's tables do.
- **Stopping:** `stop` and `kill` from the Toolbox, a limit, and the end of `tlapm` end them at once. With several questions at a time each has its thread, as many as `--threads` says.
- **Your own provers** are still programs: if `lib/tlapm/backends/bin` has a `z3`, a `zenon`, an `ls4` or a `ptl_to_trp`, or `Isabelle-install/poly` a `poly`, or with `--solver` or `TLAPM_SMT_SOLVER`, everything is as in the original
  for that one.
- What Z3 says about an unknown logic (`--smt-logic FOO`) has another line number, and `--verbose` says that a prover is asked instead of its command line. With `--debug tempfiles` the questions are there as
  texts, with the answers. `tlapm -C` has Zenon's question in its theory, as before.
- `ulimit -v` counts for `tlapm` and these provers together. So with such a limit fewer questions run at a time, each with its share, but at least one. With 6 GB and more all 582 modules print the same as the original's
  do without a limit, with 5 GB all but one, and with 4 GB all but seven. Small modules need 3 GB. Versions 1.32.0 to 1.36.0 didn't do that: with less than 16 GB, and sometimes with more, Z3 found no memory, and its proofs failed.
- If the memory of the machine is full, `tlapm` ends with its provers, because they are one program. If something happens in a prover that must not (an index outside of an array, for example), only that question ends, and
  what happened is printed.

## Strings with quotes

The original writes the strings of a module into the questions as they are. For some of them the prover reads something else than what stands in the module, and then the original can prove what is wrong.
Each of these modules ends with "All 7 obligations proved":

```
THEOREM Wrong == "a|))(assert false)(check-sat)(exit)" = "b" BY Z3
THEOREM Worse == "a|))(assert false)(check-sat)(exit)" = "b" => FALSE BY Z3
THEOREM False == FALSE BY Wrong, Worse
```
```
THEOREM Wrong == "a'') = (''a'')) | ((''a" = "b" BY Isa
THEOREM Worse == "a'') = (''a'')) | ((''a" = "b" => FALSE BY Zenon
THEOREM False == FALSE BY Wrong, Worse
```
```
THEOREM Wrong == "a\\'b" = "a'b" BY Isa
THEOREM Other == "a\\'b" # "a'b" BY Zenon
THEOREM False == FALSE BY Wrong, Other
```

In the first one the `|` ends a name in the question, and the rest of the string is a command for Z3. In the second one `''` ends the string for Isabelle. In the third one a backslash and a quote are only
a quote for Isabelle. `tlapm -C` accepts the whole first module, and in the other two it accepts `Wrong` if that has an assumption (`BY T, Isa`). No prover has to be named: with `OBVIOUS` all three are proved as well.

Here none of them is proved:

- Z3 gets names, not texts, so nothing in a string can end one. Strings with `;`, `'`, `{` or `|`, for which the original's Z3 only reports an error, are proved now if they are different.
- For Isabelle a quote is written as `\\'` where two would meet. It has no way to write a backslash. So a string that has one is written as what it is for Isabelle as well, the sequence of its characters, each of them two numbers
  up to 15: `<<Strings.char(6, 1), ..>>` with `Integers.succ[..[0]]` for the numbers. Zenon writes its proofs in the same way, so `tlapm -C` accepts a right one. The original can prove nothing about such a string with Isabelle, unless it is
  wrong. A letter outside of ASCII is refused, as in the original.
- A string with an escape that TLA+ doesn't have (`"\q"`, `"\101"`) isn't sent to Z3. SANY refuses such a module, tlapm's own parser doesn't.

`tests/strings.ml` makes pairs of strings from pieces that mean something in one of these languages and asks each prover whether they are the same and whether they are not. In 39 pairs the original proves 7 wrong
theorems, this port none, and none in 237 other pairs.

## A proof manager with all of its provers

Each release of this repository has it ready, for Linux (`tlapm-linux-x86_64.tar.gz`, `tlapm-linux-arm64.tar.gz`) and for Macs
(`tlapm-macos-arm64.tar.gz`, `tlapm-macos-x86_64.tar.gz`). It is laid out like tlapm's own archives: `./tlapm/bin/tlapm MySpec.tla`.
There is none for Windows, and tlapm has none either. The TLA+ extension for VS Code uses the language server in it with these settings:

```
"tlaplus.tlaps.enabled": true,
"tlaplus.tlaps.lspServerCommand": ["/path/to/tlapm/bin/tlapm_lsp"]
```

What was compared for these archives, on December 30, 2026: 582 modules of tlapm's `test`, `examples` and `library`, each with the provers in
the archive, against tlapm's own archive for Linux on x86-64 (version 1.6.0-pre of December 29). What is printed has to be the same, in any
order, apart from traces of the stack. On a machine with 176 processors that was so for all 582, in four rounds with 24 and with 160 modules
at a time. Each question that the provers of 1.24.0 answer there within the seconds that tlapm gives them is also answered within the limit:
2,467 of 2,467 for Z3, where 3 more are answered now, 344 of 344 for Zenon, 140 of 140 for Isabelle, and all 218 for LS4. The
[page of each release](https://github.com/vjeux/stlaplus/releases) says on which other machines it was checked.

Before the limits counted work, one to three modules differed on GitHub's machines with 3 or 4 processors, `Bakery`, `AtomicBakery` and
`VoteProof`, because a proof was not found in time.

The language server gave the same on all of these machines, in sessions with everything that the extension for VS Code asks it:
open a module, let it prove everything, get the state of all steps, and the details of the steps at twelve places. There were
seven modules. The extension itself was not tried with it yet. On Linux the two programs also did the same when
they were interrupted, when the Toolbox stopped them or one proof, and with expressions that are 3,000 sums or 1,000,000
parentheses deep.

`BPConProof` needs five minutes and was left out.

To build it yourself: the proof manager looks for its library and its provers beside its own directory. These commands, from the
root of a checkout, make a complete one in `$D`: `tlapm` with all of its provers, and its language server. Nothing of the original is in it. The archives also have the two jars of tlapm's own
ones, `tla2tools.jar` for `--parser sany` and `CommunityModules.jar`.

```
D=$HOME/stla; I=$D/lib/tlapm/backends/Isabelle-install
mkdir -p $D/bin $I/heaps $I/etc
cp -r ocaml/library $D/lib/tlapm/stdlib
cp -r cpp/z3 cpp/ls4 cpp/memory ocaml/; cp -r sml ocaml/isabelle
(cd ocaml && blood build --lto thin --pgo use=ocaml.profdata -o $D/bin/tlapm)
ln $D/bin/tlapm $D/bin/tlapm_lsp
ln -s $D/bin/tlapm $D/isabelle
(cd sml && $D/isabelle --build isabelle --save $I/heaps/Isabelle)
printf Isabelle2025 > $I/etc/ISABELLE_IDENTIFIER
$D/bin/tlapm Example.tla
```

With `--parser sany`, `tlapm` starts `java` with SANY. The main program of this repository understands the same command line, so
it can stand for Java:

```
mkdir $D/sany; blood build --lto=thin -o $D/sany/java
PATH=$D/sany:$PATH $D/bin/tlapm --parser sany Example.tla
```

Building takes about ten minutes and 16 GB of memory. Under the name `isabelle` the program is the one that `sml/README.md` describes, which makes Isabelle's state in ten seconds. `cpp/README.md` says what the
`.profdata` files are and which version of Clang they need; without `--pgo` it works too, but Z3 is slower.

To make the Blood files again, build `translator` with dune and call it with `programs.txt`; the head of that file says which
directories it wants.

## Checking

- `tests/proofs.ml` runs tlapm and its port on modules and compares everything. `tests/prover.ml` stands in for the provers:
  it notes the calls and keeps the answers of the real ones. `tests/steady.c` stops the clock.
- `tests/sessions.ml` talks to the language server and to its port in the same way and compares their messages.
- `tests/commands.ml` lets provers hang and sends commands and signals to tlapm. It says what differs in a scene.
- `tests/inline` has what it takes to translate and run the tests that stand in tlapm's sources, and its test programs: small
  modules in place of the libraries for tests.
- `tests/sany_answers.ml` damages what SANY answers and compares what tlapm and its port say about it.
- `tests/messages.ml` writes the modules that tlapm refuses, `tests/broken.ml` damages modules and inputs of Zenon, and
  `tests/broken_sessions.ml` the messages to the language server.
- `tests/stopped.ml` stops a prover some milliseconds after its start and looks whether anything of it is left.
- `tests/strings.ml` asks each prover about strings that mean something in its language, see "Strings with quotes".
- `tests/tokens.ml` compares the tokens that Z3, Zenon and `ptl_to_trp` get with the text of the question, read as each of them would. `tests/told.patch` lets tlapm write both.
- `tests/history.ml` runs tlapm many times in one directory, with a history that is old, damaged, read only, a link or full of other things, and
  compares all files in the cache with those of the original.
- `tests/situations.ml` tries files, options, variables and outputs that are not as they should be, with all of these programs.
- `tests/wrong_proofs.ml` changes proofs of Zenon and lets Isabelle check them.
- `tests/random_programs.ml` makes OCaml programs at random.
- `tests/compare.ml` runs an original program and its port on the same inputs and compares what they write and how they end.
  `tests/formulas.ml` makes random inputs for `translate`.
- `tests/programs` has small programs that test the translator and the runtime. `jumps2.ml` has 19 loops in which functions call each
  other 10 or 100 million times, each in another way; they need no stack.
- `tests/long_session.ml` sends as many requests to the language server and its port as one wants, in one session, and compares the
  answers and how much memory both need.
- `tests/roots.ml` reads all Blood files and looks for values that are still used after a call that may have moved them. It finds
  none in 23,557 functions. To see whether it works, each of the 36,611 places that put a value on the stack of roots was left
  out in turn: it noticed 35,417 of them. Ten of the others were looked at, and those values do not need to be there.
- With `STLA_OCAML=stress=1` in the environment the collector runs at every allocation and overwrites what is free, which
  finds references that it does not know. With `STLA_OCAML=always=1,check=1` it marks all the time, and before it gives memory back it
  searches everything again that the program can get at, with a table of its own, and stops the program if an object is not marked.
  `slice=N` makes the steps smaller, `log=N` and `list=N` its lists, so that they are full. `stats=2` says how long the program stood still.
- `tests/programs/marking.ml` moves references around while the collector marks, in every way in which a program can write or read
  one, and looks whether each object is still what it was.
- `tests/model` has the rules of marking in steps as a model for Blood's model checker: a program with 3 objects and a weak pointer that
  changes them in every possible way, with a step of the collector between any two of its own. `blood pkg lock` and then
  `blood test --release --skip-tag huge` in that directory runs it in about 7 minutes, and it also puts 15 mistakes in, all of which
  have to be found. The two tests with the tag `huge` have 4 objects. The one without a weak pointer was proved, the other one never
  ended in the time it got.
