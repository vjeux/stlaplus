# The OCaml programs

The TLA+ proof manager and the programs it comes with are written in OCaml. This directory has them in Blood:

| Directory | What | From |
|---|---|---|
| `translate` | `ptl_to_trp`, which turns temporal formulas into the input of LS4 | `translate` in tlapm |
| `zenon` | the prover Zenon | `zenon` in tlapm |
| `tlapm` | the proof manager itself | `src` in tlapm |
| `stdlib` | the part of OCaml's standard library, of its libraries `unix` and `str` that they use | OCaml 5.5.2 |
| `cmdliner` | the command line of `translate` | cmdliner 2.1.2 |
| `xmlm`, `base32`, `camlzip`, `deriving` | small libraries: XML, base 32, zip files, printing of types | xmlm 1.4.0, base32 1.0.0, camlzip 1.14, ppx_deriving 6.2.0 |
| `own` | two modules that dune makes when it builds tlapm, written by hand | |

The language server follows.

The proof manager starts the provers as separate programs with the same command lines as the original, and looks for its
library and for them in `../lib/tlapm/stdlib` and `../lib/tlapm/backends` beside its own directory.

There is one Blood file for each `.ml` file, with the same names, the same order and the comments. They are made by the
translator in `translator`, which is written in OCaml: it reads the typed trees that the OCaml compiler writes (`.cmt`
files), so it knows the type of every expression and what every name stands for.

`runtime` is written by hand. It does what OCaml's runtime does: blocks laid out in the same way, comparison, hashing,
channels, the automata for ocamllex and ocamlyacc, number formats, and a collector.

## Reading the translation

- `V` is an OCaml value: a number with its lowest bit set, or a block. `vm` has the memory. `vm.f(x, Type.field)` reads a field.
- Functions whose types are known use plain numbers (`i64` for `int` and `char`, `bool`, `f64`); `unit` disappears.
  `i63(...)` brings a result back into the 63 bits of an OCaml `int`.
- `sp` is the first free place on a stack that the collector looks at. `x.keep(vm, sp + 1)` puts a value there because it is
  needed after something that allocates.
- Exceptions are Blood failures. Operands are evaluated from right to left, as OCaml's native compiler does it.
- A local function is a toplevel function whose name starts with the name of the function around it.

## Building

```
blood build main -o stla_ocaml
./stla_ocaml translate -i formula.ptl
```

The program to run is the first argument, or the name under which the file is called.

To make the Blood files again, build `translator` with dune and call it with `programs.txt`; the head of that file says which
directories it wants.

## Checking

`tests/compare.ml` runs an original program and its port on the same inputs and compares what they write and how they end.
`tests/formulas.ml` makes random inputs for `translate`. With `STLA_OCAML=stress=1` in the environment the collector runs at
every allocation and overwrites what is free, which finds references that it does not know.
