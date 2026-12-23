# sTLA+

A line-by-line port of the [TLA+ tools](https://github.com/tlaplus/tlaplus) from Java to [Blood](https://blood-lang.org/).

**Status: just started. Nothing runs yet.** This page will say what works as it starts to work.

## Goal

The same behavior as the Java tools, for every tool in `tla2tools.jar`: the parser (SANY), the model checker (TLC) with its debugger and distributed mode, the PlusCal translator, TLA2TeX, the formatter, the REPL and the XML exporter.

The reference is tlaplus commit [`7c00e6c4f`](https://github.com/tlaplus/tlaplus/commit/7c00e6c4f31e587b17fdd8a9a619ddd150d2bd6e) (TLC 2026.12.16).

## How it is made

Each Java file becomes one Blood file with the same path, names and order. A translator in `translator/` reads the syntax tree of the Java compiler, with all types and overloads resolved, and writes the Blood code. See [DESIGN.md](DESIGN.md).

## How it is checked

1. The unit tests of the TLA+ tools are translated too, and run against the port.
2. Both implementations run on the same specifications, and their output is compared.

## License

MIT, like the TLA+ tools. See [LICENSE](LICENSE).
