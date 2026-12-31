# sTLA+

The [TLA+ tools](https://github.com/tlaplus/tlaplus) as one native program, without Java: the model checker TLC, the parser SANY, the PlusCal translator, TLATeX and the others. Every Java file of theirs is ported to [Blood](https://blood-lang.org/) line by line. On top of that, TLC turns your specification into machine code while it runs.

- **The same answers as TLC.** Messages, traces, numbers of states and exit codes are compared with TLC in Java, on tens of thousands of specifications for each version. What is known to differ stands on the page of each [release](https://github.com/vjeux/stlaplus/releases).
- **Faster.** On 1,336 models of 60 projects that companies and foundations have published, TLC takes 18,420 seconds and sTLA+ 457, both with one worker on the same machine. [More about speed](#speed)
- **In place of Java.** Your scripts and the TLA+ extension for VS Code run with it as they are. [How](#in-place-of-java)
- **Apalache, too.** The model checker that uses a solver is a second program here, also without Java. [More](#apalache)
- **And the proof manager.** `tlapm` with its provers Zenon, Z3, LS4 and Isabelle is a third download. [More](#the-proof-manager-and-its-provers)

**Try it in your browser:** <https://vjeux.github.io/stlaplus/check/>

## Install

It is one file, and you do not need Java. For a **Mac** with Apple Silicon and macOS 15 or newer:

```
curl -L https://github.com/vjeux/stlaplus/releases/latest/download/stla-macos-arm64.tar.gz | tar xz
./stla/stla tlc MySpec
```

For a Mac with an Intel processor it is `stla-macos-x86_64.tar.gz`.

For **Linux** it is `stla-linux-x86_64.tar.gz` or `stla-linux-arm64.tar.gz`. It needs the GNU C library 2.34 or newer (Ubuntu 22.04, Debian 12, RHEL 9), and a processor with AVX2 (nearly all since 2013) or ARMv8.2 (Raspberry Pi 5, AWS Graviton2). The program reserves 64 GB of addresses, not memory, so `ulimit -v` must not be lower.

For **Windows** on x86-64, type this into PowerShell or the command prompt:

```
curl.exe -LO https://github.com/vjeux/stlaplus/releases/latest/download/stla-windows-x86_64.zip
tar -xf stla-windows-x86_64.zip
.\stla\stla tlc MySpec
```

It needs a processor with AVX2, and was tested on Windows Server 2025. The program has no signature. So if you download it with a browser, Windows warns you when you start it, and Windows 11 can refuse it if "Smart App Control" is on. The program for Linux in WSL 2 works in either case.

If you download the file for the Mac with a browser instead of `curl`, macOS says that it can't check who made it. `xattr -d com.apple.quarantine stla/stla` tells it that you know.

## Use

```
./stla tlc MySpec          # model checker, same options as tlc2.TLC
./stla sany MySpec.tla     # parser
./stla pcal MySpec.tla     # PlusCal translator
./stla tla2tex MySpec.tla  # typesetter
./stla fmt MySpec.tla      # formatter
./stla xml MySpec.tla      # XML exporter
./stla repl
```

`./stla --version` says which version you have. It behaves like tlaplus commit [`7c00e6c4f`](https://github.com/tlaplus/tlaplus/commit/7c00e6c4f31e587b17fdd8a9a619ddd150d2bd6e) (TLC 2026.12.16). A few things are [not there](#what-is-missing).

### In place of Java

With a link to it that is called `java`, the program does what `java` does with the tools: `java -version`, `java -XX:+UseParallelGC -cp tla2tools.jar tlc2.TLC MySpec`, `java -jar tla2tools.jar MySpec`, `java -cp tla2tools.jar:CommunityModules-deps.jar tlc2.TLC MySpec`. So scripts that call Java work as they are. It runs its own tools then, not those in the jar, so another version of TLC in there makes no difference.

A class name works too: `./stla tlc2.TLC MySpec`. The options of `java` go before it, and mean the same: `-Xmx4g`, `-Xss16m`, `-Dname=value`, `-ea:tlc2...`, `-cp lib/*`, `-jar FILE`, `@FILE`, the variables `JDK_JAVA_OPTIONS`, `JAVA_TOOL_OPTIONS` and `CLASSPATH`, and so on. Options that only tune Java's machine, such as `-XX:+UseParallelGC`, are read and checked, but do nothing.

On Windows, a copy with the name `java.exe` does the same, and `;` stands between two jars as in Java.

**In VS Code,** the TLA+ extension runs with it if the setting `tlaplus.java.home` names a folder where `bin/java` is such a link:

```
mkdir -p ~/stla-java/bin && ln -s "$PWD/stla/stla" ~/stla-java/bin/java
```

Then put `"tlaplus.java.home": "/home/you/stla-java"` into your settings, with the whole path. Checking a model, the trace of an error and the debugger were tried with version 2026.12.270157 of the extension, but not on Windows. There, copy `stla\stla.exe` to `stla-java\bin\java.exe` and name the folder `stla-java`.

**Your own Java classes** work, as long as they need only a small part of the Java library: operators that a `.class` file beside the module or a jar in `-cp` overrides, and the Java part of the [CommunityModules](https://github.com/tlaplus/CommunityModules), for example. An interpreter for Java bytecode runs them. The Java part of the CommunityModules is compiled into the program, all but `Statistics` and the part of `SVG` that lays out graphs. It stands in for the classes of `CommunityModules-deps.jar` if they are the ones of December 2026, or older ones that have not changed since. They can use the classes of the tools and the parts of the Java library that are in `jdk/`; that is about a third of the library, see [below](#what-is-missing). For anything else you get a `NoClassDefFoundError` or `NoSuchMethodError`.

## Speed

**The compiler for specifications** turns the actions, invariants and constraints of a specification into machine code while the model checker runs, for x86-64 and for ARM. What it can't do goes to TLC's evaluator, so messages, traces and counts are TLC's. It is on by default, and `./stla -Dstla.compile=false tlc MySpec` turns it off. `-Dstla.compile.deopt=true` says where TLC's evaluator still has to do something, and why.

- **One worker:** 1,336 models take TLC 18,256 seconds and version 1.34.0 368, 49.6 times as fast. None of these is slower than with TLC. 76 long models are 82 % of TLC's time; the model in the middle is 33 times as fast as with TLC, and one in ten is less than 13 times as fast.
- **Eight workers:** 187 models that take TLC more than 5 seconds each with one worker take it 3,494 seconds with eight, and version 1.34.0 112, 31.3 times as fast. None of them is slower than with TLC. With temporal properties several workers search together since version 1.36.0; before that it was only one. With SYMMETRY they do since version 1.32.0, up to about eight.
- **Without the compiler** the 1,336 models took 23,148 seconds with version 1.14.0, 1.26 times as long as with TLC in Java. Those that take TLC less than 5 seconds are almost four times as fast also then, because no Java has to start. The 201 others take 1.31 times as long, because Java's compiler is good at them.
- **Very large specifications,** such as those that [tla-ts](https://github.com/aidenybai/tla-ts) makes from TypeScript, have no code, because it would take longer to make than it saves. 764 of them that people wrote for their own projects take TLC 26,241 seconds and version 1.29.0 2,784; tla-ts's own engine takes 1,798. Of 319 larger ones, TLC does none in two minutes, version 1.30.0 267, and that engine 311.

[BENCHMARKS.md](BENCHMARKS.md) has the times of each project, and the [page of 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models. All of this ran on one machine with nothing else to do: TLC with Java 21 and `-XX:+UseParallelGC`, the fastest of six settings, 4 GB, 8 models at a time (with eight workers one at a time).

[DESIGN.md](DESIGN.md) says how it works and has all mistakes of earlier versions, and [spec/ENGINE.md](spec/ENGINE.md) has the details.

## In the browser

The page at <https://vjeux.github.io/stlaplus/check/> checks a specification without sending it anywhere. `node web/build.mjs --serve` makes a page with the parser, the PlusCal translator and the model checker, as WebAssembly, and shows it on your machine. Its threads are real ones where the page may share memory between them. [`web/README.md`](web/README.md) has the details.

## Apalache

[Apalache](https://github.com/apalache-mc/apalache) checks a specification with the solver Z3, for a number of steps that you choose. Version 0.63.0 is a program of its own here, for the same five systems, and needs no Java either. For a Mac with Apple Silicon:

```
curl -L https://github.com/vjeux/stlaplus/releases/latest/download/apalache-macos-arm64.tar.gz | tar xz
./apalache/bin/apalache-mc check MySpec.tla
```

The others are `apalache-macos-x86_64.tar.gz`, `apalache-linux-x86_64.tar.gz`, `apalache-linux-arm64.tar.gz` and `apalache-windows-x86_64.zip`. Commands, options, output, files and exit codes are those of the original, but there is no cvc5. [Its page](apalache/README.md) says how it was made and checked, what is different, how fast it is, and how Quint can use it.

## What is where

- `src/` has one Blood file for each Java file of the TLA+ tools, with the same path, names, order and comments. A translator writes it from the syntax tree of the Java compiler, so to compare a file with its original, open both side by side.
- `runtime/` is written by hand in Blood: memory and its collector, threads, monitors, files, sockets.
- `jdk/` and `ext/` have the parts of the Java library and of other libraries that the tools use. Those of the Java library, LSP4J and JavaMail are written for this project, in Java, to behave like the originals, and are not ports of them. JLine, Gson and prettier4j are the original code. `lib/` has the Blood code made from all of them.
- `gen/` has tables that the translator writes: classes, strings, calls that depend on the class, reflection.
- `web/` has what the version for browsers needs instead of `runtime/native/`, and the page.
- `translator/` is the translator, `tests/` the comparison with Java ([how to run it](tests/README.md)).
- `apalache/` makes Apalache into a program, with the Z3 in `cpp/z3-4.14/`. The Blood code that comes out of it is not in this repository, but in `apalache-source.tar.gz` of each release.
- `ocaml/`, `cpp/` and `sml/` have the proof manager and its provers, see below.

[DESIGN.md](DESIGN.md) says how it works. To write `src/`, `lib/` and `gen/` again, with a checkout of tlaplus beside this one and JDK 21:

```
javac $(grep add-exports translator/java.txt) -d /tmp/translator translator/src/stla/*.java
java @translator/java.txt -cp /tmp/translator stla.Main @translator/tools.txt
```

## How it is checked

`tests/compare` runs the Java tools and the port on the same input and compares everything they print, their exit codes, and every file they write, apart from times, process numbers and names of temporary directories. State of 2026-12-24:

- Parser: 1,162 of 1,162 files are the same. XML exporter, TLATeX with its `.dvi` files, and formatter: 1,162 of 1,162 each. PlusCal translator: 148 of 148.
- Model checker on [tlaplus/Examples](https://github.com/tlaplus/Examples): 167 of 167 models are the same. Another 27 were left out because Java needs more than a minute for them.
- Model checker on the test models of tlaplus: 431 of 431, with one worker. With several, TLC itself prints other traces and depths from run to run.
- Small specifications and command lines for as many error messages as possible, among them damaged checkpoints and wrong Java overrides: 532 and 309, all the same apart from what is random in Java too.
- Inputs with mistakes, where the texts of errors have to be the same: about 4,800 copies of modules with one to three small mistakes in each, and the 384 modules in the tests of tlaplus, which have at least one for each error of the parser. All tools say the same about all of them.
- Random specifications in the model checker: 5,499 of 5,499. Random expressions in its evaluator, with how each value is printed, compared and fingerprinted: more than 200,000, all the same.
- Functions of numbers: `Math`, `StrictMath` and what `Double` and `Float` do with texts and bits give the same bits as Java for 230 methods with 20,000 random and special arguments each. `sin`, `exp`, `pow` and four others are Intel's code, as in Java on x86-64.
- Random calls of the Java library in `jdk/`, and random Java programs through the translator, against the JVM. What still differs in the library are details that no tool uses, mostly texts of exceptions for arguments that are `null`.
- The test modules of the CommunityModules, with their Java overrides: 21 of 21.
- The JUnit tests of tlaplus, translated too: 855 test classes ran, and all of them pass and fail like in Java. In another 68 classes no test runs, in Java neither: most are switched off by their authors.
- Distributed TLC: server, workers and fingerprint servers speak the protocol of Java's remote method invocation. One model ran with all mixes of Java and port, for example a server in Java with a worker of the port, and each printed the same. TLC itself refuses this mode at the moment, because its fingerprint sets cannot be sent to workers any more since February 2026; the test uses a class that brings that back.
- Serialization: about 100 kinds of objects give the same bytes.
- Languages and encodings: a program that prints everything that depends on them (numbers, dates, small and capital letters, names of files, messages of the system) says the same, byte for byte, in all 885 locales of the C library. Of 20,000 random combinations of properties such as `user.language` and `stdout.encoding` one differs: dates of `zh_SG` together with the formats of another region (`u-rg`). All 173 character sets of Java read every sequence of up to three bytes and write every character as they do there.

**`-recover` and temporal properties.** After going on from a checkpoint, TLC can miss the violation of a temporal property ([tlaplus#1527](https://github.com/tlaplus/tlaplus/issues/1527)). The port follows TLC in this, too. Check them in one run.

**A limit on the depth and several workers.** If a specification limits the search with `TLCGet("level")`, TLC can miss states within the limit, and so an error, when more than one worker runs ([tlaplus#1569](https://github.com/tlaplus/tlaplus/issues/1569)). The port follows TLC in this. Use `-workers 1` for such specifications.

## Build it yourself

You need Clang 23, LLD, Blood 0.0.22, and the packages with the headers of the C library and GCC's files for the linker (`glibc-devel` and `gcc`, or `libc6-dev` and `gcc`). It takes about 40 GB of memory and seven minutes on eight cores:

```
blood build --lto=thin --pgo use=stla.profdata -o stla
```

A program that shall run on another machine with an older system needs `BLOOD_NO_RELR=1` in front of that.

`stla.profdata` says how often each part of the program runs, so that Clang can arrange the code for it. It changes nothing but the speed. It comes from 10,740 runs for the versions up to 1.20.0, and 1,706 for this one, which count three times as much: the found cases in `tests/spec/found`, models of public projects, random ones, and models made from TypeScript. An older Clang can't read the file; then leave `--pgo use=stla.profdata` out. Clang warns that many functions have no profile: those are the ones that none of the runs needed.

Without `--lto=thin` you do not need LLD, and the program needs about 40% more time (25.2 s instead of 18.1 s for nine models, both without the profile). Blood also leaves this step out, without a message, when it finds no `ld.lld`. `readelf -p .comment stla` names LLD if it was done.

The programs for Macs, for Linux on ARM and for Windows are made on Linux, with `--target macos-arm64`, `macos-x64`, `linux-arm64` and `windows-x64`. That needs LLVM's own linkers, the headers of a Mac, the C library of an ARM Linux or the headers and libraries of LLVM-MinGW, and a `BLOOD_CC` that knows where they are.

## The proof manager and its provers

For Linux and for Macs, each release has all of them together, ready to run. For a Mac with Apple Silicon:

```
curl -L https://github.com/vjeux/stlaplus/releases/latest/download/tlapm-macos-arm64.tar.gz | tar xz
./tlapm/bin/tlapm MySpec.tla
```

The others are `tlapm-macos-x86_64.tar.gz`, `tlapm-linux-x86_64.tar.gz` and `tlapm-linux-arm64.tar.gz`. They are laid out like tlapm's own archives, with the language server for VS Code in `tlapm/bin/tlapm_lsp`. [Their page](ocaml/README.md#a-proof-manager-with-all-of-its-provers) says how they were checked. There is none for Windows, and tlapm has none either.

Each was translated from its original sources in the same way. tlapm has all of its provers in it and starts no other program for them ([more](ocaml/README.md#the-provers-are-parts-of-the-program)); each can also be built as a program of its own:

- [`ocaml/`](ocaml/README.md): tlapm, its translator for temporal logic, and Zenon.
- [`cpp/`](cpp/README.md): Z3 and LS4, and the older Z3 that Apalache calls.
- [`sml/`](sml): the part of Isabelle that the TLA+ theory needs, with the theory itself. Versions before commit `1f44ff01` lacked 46 checks of the original and could accept a proof that Isabelle refuses. They are back, and [its page](sml/README.md#whether-something-got-lost) says how the rest was searched for more of this kind. It is a translation that was compared with the original, not a verified program: for a result that matters, let Isabelle check it, too.

They have been compared with the originals one by one, and all together: with only ported programs, tlapm proves the same obligations as the original installation in all 579 modules, 6,217 obligations. Their pages say how, and what is open.

**The same proofs on every machine.** tlapm gives each prover some seconds, by the clock. So a proof can be found on a fast machine and not on a slow or busy one. The provers here count their work instead: a limit of n seconds is an amount of work, about what a fast machine does in that time, and it ends at the same place in every run. On a slow machine it just takes longer until a prover gives up. All 582 modules print the same with 24 and with 160 of them at a time on one machine. A prover that you add yourself is still stopped by the clock. [More](ocaml/README.md#limits-that-count-work)

## What is missing

- HTTPS and stack traces.
- REPL: the editor that opens with Ctrl-X Ctrl-E.
- A class of yours that takes the place of one in `tla2tools.jar`, because it comes first on the class path (a `tlc2.module.FiniteSets`, for example): the program has these classes in it, and takes its own.
- Debugger: when a front end sends something that is no proper message, or goes away while an answer is on its way, the messages on the standard error stream differ from Java's. Replies to a failed request have no stack trace.
- Recursion goes about four times as deep as in Java by default, so an operator that ends there with a `StackOverflowError` can work here. With `-Xss64m` it is 1.5 to 2.5 times as deep.
- Memory: objects and the stacks of threads share 16 GiB of addresses, so there can be at most 15 GiB of objects, whatever `-Xmx` says. With an `-Xss` of more than 16 MB it is less, down to 12 GiB from 64 MB on. Only the states that the compiler for specifications has found can use more: they get what `-Xmx` gives beyond that, up to 1,073,741,824 states. The values in them are objects and count to the 15 GiB. Without the compiler, TLC gets along with 15 GiB and has what doesn't fit on the disk. With very little memory, such as `-Xmx64m`, a run can end with "Java heap space" where it doesn't in Java.
- Options of `java` that need a Java virtual machine: agents and modules are refused, and `-Xlog`, `-XX:+HeapDumpOnOutOfMemoryError` and `-XX:+PrintFlagsFinal` do nothing.
- Started without `-XX:+UseParallelGC`, TLC says in Java that this would be faster. There is only one collector here, so that warning does not come, unless you name another one, such as `-XX:+UseSerialGC`.
- TLC's usage statistics are not sent: they need HTTPS.
- Mail with the result (`-Dresult.mail.address`): the name server is only asked over TCP, and only the first one. Where it does not answer that way, no mail is sent and the exit code is 1. The mail itself has the same text and files, but another encoding.
- `-suppressMessages` and `-messagesAsErrors` with several codes in common: the message lists them in another order.
- For your own Java classes: most of the Java library. 512 of the 1,409 public classes of its module `java.base` are there, with 3,977 of 11,968 public methods (counted anew in December 2026, with the classes inside of others). Missing are, among others, `ForkJoinPool`, `LocalDate` and most of `java.time`, parallel streams, most of `java.util.concurrent`, names of languages and countries, currencies, and `Collator`. What a `WeakReference` or a `SoftReference` points to is never taken away.
- Regular expressions of your own, also in `CSVRead` of the CommunityModules: some wrong ones are accepted (`a**`), a few right ones are not (`\X`), and `\b`, `^` with MULTILINE and CASE_INSENSITIVE differ in rare cases. 1.5% of 120,000 random ones gave another result.
- The proof manager and its provers in the browser.
- The Toolbox, which is an Eclipse application.

## License

MIT, like the TLA+ tools. See [LICENSE](LICENSE). The words and patterns of other languages in `resources/tables` come from the Unicode CLDR project and have [its license](resources/tables/UNICODE-LICENSE.txt). JLine has its [own license](ext/jline/LICENSE) (BSD), the Java part of the CommunityModules [theirs](ext/community/LICENSE) (MIT), and [Gson](ext/gson/LICENSE) and [prettier4j](ext/prettier4j/LICENSE) have the Apache License 2.0. `StrictMath` follows fdlibm (Sun Microsystems), and `IntelMath` comes from Intel's math library as it is in Android; their licenses stand at the top of the two files in `jdk/java/lang`.

The compiler for specifications in `spec/` follows the design of [blood-tla](https://github.com/BeLazy167/blood-tla) by BeLazy167: how a state is kept in few bits, how the search and its table work, that the program writes machine code itself, and that the evaluator works out once what has no code of its own. The files that follow it say so at their top. It has the MIT license, too: [spec/LICENSE-blood-tla](spec/LICENSE-blood-tla).
