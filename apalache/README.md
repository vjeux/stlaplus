# Apalache

[Apalache](https://github.com/apalache-mc/apalache) checks TLA+ specifications with an SMT solver, for a number of steps that you choose. It is written in Scala and runs in Java. Here it becomes one native program, `apalache-mc`, with the port of Z3 from `cpp/z3-4.14` inside. It is version 0.63.0, commit 67b8ec6.

## What it does

The same as the original: the same commands and options, the same output, files, exit codes, and both servers. Everything in this directory is compared with it, see `tests/README.md`.

- `apalache-mc` stands for the script of that name and reads the same variables: `JVM_ARGS`, `JVM_GC_ARGS`, `TMPDIR`. Without `-Xmx` in `JVM_ARGS` it takes 4096 MB, as the script says.
- Quint starts it like the original: with the directory `apalache` (the program is `apalache/bin/apalache-mc`) in `~/.quint/apalache-dist-0.63.0/`, and `quint verify --apalache-version=0.63.0 ...`. Or start `apalache-mc server` yourself, then Quint uses that.

What is different:

- There is no cvc5: `--smt-solver=cvc5` ends with a message.
- The solver can find another counterexample than the original if there is more than one, because the original deletes terms of Z3 whenever Java's collector comes along, and Z3's search depends on that. The same happens between two runs of the original.
- A question to the explorer whose gzip data ends too early gets an answer with status 500. The original never answers.
- `quint verify --backend=tlc` doesn't work with it: Quint looks for `lib/apalache.jar` there and gives it to Java.

## How fast it is

[apalache-bench](https://github.com/apalache-mc/apalache-bench) has 478 commands. 318 of them are done within 100 seconds with both programs. They take the original 3,073 seconds and this one 2,116, and all of them end the same.

- **Short ones gain the most,** because no Java has to start: the 247 that take the original less than 10 seconds take it 1,035 seconds, and this program 256.
- **In long ones nearly all of the time is Z3's,** and the port of Z3 is about as fast as the original: 2,038 and 1,861 seconds for the 71 others. 21 of them are slower here, and one takes 1.5 times as long.
- **Memory:** 152 MB in the middle instead of 305.

This was measured with Java 25 and the settings of Apalache's own script, 24 commands at a time on the same machine, once each.

## How it is checked

- **Its own commands.** Of the 371 command lines in Apalache's test file, 366 end like the original: the same exit code, the same output, and the same files. Three of the others need cvc5, and in two or three the original itself isn't the same twice. [`tests/README.md`](../tests/README.md#apalache) says how to run them.
- **Real machines.** 337 of these command lines and both servers gave the same on Macs with Apple Silicon (macOS 15 and 26) and with an Intel processor, on Linux with an ARM processor, and on Windows (Server 2025) as on Linux with an x86-64 processor.
- **Z3** has [its own page](../cpp/z3-4.14/README.md) with its checks.

## How it is made

`java apalache/Build.java WORK TLAPLUS APALACHE` does all of it; its comment says how to call it.

1. `tojava/ToJava.scala` is a plugin of the Scala compiler. It writes Java from the trees that the compiler has before it makes bytecode: Apalache, Scala's library and eleven other libraries, 9,000 files. Everything is still there by its name, so a difference can be looked for in Java, with a debugger.
2. `shake/Shake.java` finds what can be reached from `main`, and `shake/Prune.java` leaves the rest out. The TLA+ tools are among it: Apalache reads specifications with SANY, and this is the SANY of this repository.
3. The translator of this repository makes Blood from the Java, as for the TLA+ tools.
4. `cpp/z3-4.14` is the second package of the program. `z3/` has the calls between the two.

The Blood code that comes out of this is in `apalache-source.tar.gz` of each release. It only needs Clang, LLD, Blood 0.0.22 and 80 GB of memory, and takes ten minutes on many cores:

```
tar xzf apalache-source.tar.gz && cd apalache-source
blood build --lto=thin --pgo use=apalache.profdata -o apalache-mc
```

What is not translated:

- `scala/` has files that stand in the place of Apalache's: the two servers, which wanted ZIO, gRPC's and Jetty's libraries, and the regions of source code, which took a time that grew with the square of the length of a specification.
- `java/` has what Apalache asks of other libraries, written new: Guice, Logback, SLF4J, commons-io, commons-configuration, Jackson's databind, and HTTP/2, gRPC and HTTP/1.1 (`stla/grpc`, `stla/http`).
- `library/` has files of the libraries with small changes, mostly because Blood has no fields by name.
