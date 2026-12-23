# sTLA+

A port of the [TLA+ tools](https://github.com/tlaplus/tlaplus) from Java to [Blood](https://blood-lang.org/): one native program, no JVM.

The reference is tlaplus commit [`7c00e6c4f`](https://github.com/tlaplus/tlaplus/commit/7c00e6c4f31e587b17fdd8a9a619ddd150d2bd6e) (TLC 2026.12.16). The goal is the same behavior for every tool in `tla2tools.jar`. **It is not finished:** see [what is missing](#what-is-missing).

## Use

You need Linux on x86-64, Clang and Blood 0.0.19.

```
blood build -o stla
./stla tlc MySpec          # model checker, same options as tlc2.TLC
./stla sany MySpec.tla     # parser
./stla pcal MySpec.tla     # PlusCal translator
./stla tla2tex MySpec.tla  # typesetter
./stla fmt MySpec.tla      # formatter
./stla xml MySpec.tla      # XML exporter
./stla repl
```

A class name works too: `./stla tlc2.TLC MySpec`. `-Dname=value`, `-Xmx<size>`, `-ea` and `-cp <directories and jars>` go before the tool, as with `java`.

## What is where

- `src/` has one Blood file for each Java file of the TLA+ tools, with the same path, names, order and comments. A translator writes it from the syntax tree of the Java compiler, so to compare a file with its original, open both side by side.
- `runtime/` is written by hand in Blood: memory and its collector, threads, monitors, files, sockets.
- `jdk/` and `ext/` replace the parts of the Java library and of other libraries (Gson, LSP4J, JLine, JavaMail, prettier4j) that the tools use. They are written for this project, in Java, to behave like the originals. They are not ports of them. `lib/` has the Blood code made from them.
- `gen/` has tables that the translator writes: classes, strings, calls that depend on the class, reflection.
- `translator/` is the translator, `tests/` the comparison with Java.

[DESIGN.md](DESIGN.md) says how it works. To write `src/`, `lib/` and `gen/` again, with a checkout of tlaplus beside this one and JDK 21:

```
javac $(grep add-exports translator/java.txt) -d /tmp/translator translator/src/stla/*.java
java @translator/java.txt -cp /tmp/translator stla.Main @translator/tools.txt
```

## How it is checked

`tests/compare` runs the Java tools and the port on the same input and compares everything they print, their exit codes, and every file they write, apart from times, process numbers and names of temporary directories. State of 2026-12-23:

- Parser: 1,232 of 1,232 files are the same. XML exporter: 1,211 of 1,211. PlusCal translator: 142 of 142. TLATeX: 1,211 of 1,211, `.dvi` files included. Formatter: 1,209 of 1,211; the other two print the name of a temporary directory.
- Model checker on [tlaplus/Examples](https://github.com/tlaplus/Examples): 165 of 166 models are the same. Another 28 were left out because Java needs more than a minute for them.
- Model checker on the test models of tlaplus: 427 of 431. The others: one is a race in TLC itself, one took too long, one prints a shorter text for a NullPointerException, one needs a `.class` file.
- The JUnit tests of tlaplus, translated too: 855 test classes ran, and 842 of them pass and fail like in Java. Of the other 13, 9 need Java overrides from `.class` or `.jar` files, 3 are about distributed TLC, and 1 takes too long because the port allows deeper recursion than Java. In another 68 classes no test runs, in Java neither: most are switched off by their authors.

## What is missing

- Operators that are overridden by your own `.class` or `.jar` files, and with them the Java part of the CommunityModules. TLC then uses the TLA+ definitions.
- Distributed TLC.
- HTTPS, line editing in the REPL, stack traces, and the long texts of NullPointerExceptions.
- Speed: it starts faster than Java, but long runs of the model checker take two to three times as long.
- The proof manager [tlapm](https://github.com/tlaplus/tlapm) and the provers it uses are planned, but not started.

## License

MIT, like the TLA+ tools. See [LICENSE](LICENSE).
