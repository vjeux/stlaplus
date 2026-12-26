# Tests

Everything here compares the port with the original: both run on the same input, and all that they print or write has to be the same. The JVM is the judge, there are no expected results in this directory.

You need the port (`./stla`), JDK 21, `tla2tools.jar` of the reference commit, and for most suites a checkout of [tlaplus](https://github.com/tlaplus/tlaplus) and [tlaplus/Examples](https://github.com/tlaplus/Examples).

## Whole tools

`compare/Compare.java` runs one tool over all modules below some directories. Its comment lists the suites and options.

```
java tests/compare/Compare.java --java java --jar tla2tools.jar --port ./stla --out /tmp/out sany ../tlaplus/tlatools/org.lamport.tlatools/test-model
```

## Inputs with mistakes

- `compare/Mutants.java` copies modules and configurations with one to three small mistakes in each: a token too many or too few, a value of another type, a line further left, a prime too much. Then run `Compare.java` over the copies.
- The modules in `tlatools/org.lamport.tlatools/test` of tlaplus have at least one for each error of the parser. Give that directory to `Compare.java`.
- `compare/lines/lines.txt` has command lines with wrong, missing and unusual options for each tool: suite `lines`. A few of them print other
  numbers in every run, also in Java: `-simulate` without a limit, `-dfid` with an error (it takes a random initial state), `-debug` (memory
  and threads).
- `compare/cases/*.txt` have small specifications, most of them wrong in one place, for as many messages of the tools as possible: suite
  `cases`. `--arg -tool` makes TLC print the numbers of its messages.

## Random specifications

```
javac -d /tmp/specs tests/compare/Exprs.java tests/compare/Specs.java
java -cp /tmp/specs Specs /tmp/random 500 1        # 500 specifications, seed 1
java tests/compare/Compare.java --java java --jar tla2tools.jar --port ./stla --out /tmp/out tlc /tmp/random
```

`compare/Eval.java` evaluates thousands of random expressions in one process and compares each value, how it is printed, its fingerprint, how it compares with others, and the texts of errors.

## The compiler for specifications

```
javac -d /tmp/spec -cp tla2tools.jar spec/stla/spec/*.java spec/tlc2/tool/*/*.java overlay/tlc2/tool/*.java overlay/tlc2/tool/liveness/*.java tests/spec/*.java tests/spec/stla/spec/*.java
java tests/spec/Gen.java /tmp/random 1 600                                          # 600 specifications, seed 1
java tests/spec/Gen.java /tmp/checks 1 600 checks                                   # with invariants, constraints, properties of steps
java tests/spec/Many.java /tmp/many 1 600                                           # with more states, and values that change their form late
java tests/spec/Temporal.java /tmp/temporal 1 600                                   # with temporal properties and fairness
java tests/spec/Conditions.java /tmp/conditions 1 600                               # with invariants of many conditions, one of which fails somewhere
java tests/spec/Behind.java /tmp/behind 1 600                                       # the same with conditions that read something only behind another one
java tests/spec/All.java tla2tools.jar:/tmp/spec /tmp/out 2000 /tmp/random DIR...    # each step beside TLC's evaluator
java tests/spec/Onoff.java /tmp/out 1 bin:./stla '-Dstla.compile.after=5 -Dstla.compile.machine=2' /tmp/random DIR...
```

- `All.java` runs `Check` on every model below some directories: a search by TLC's evaluator, and for each state the next states by the compiler. Their order, texts and fingerprints and the invariants must be the same. It also counts how often the code asks, and why.
- `Keyed.java` writes random specifications with SYMMETRY or VIEW: `java tests/spec/Keyed.java /tmp/keyed 1 600`. With `-Dstla.compile.machine=2`, each state that the code compares by a part of its row is also compared with TLC's smallest state.
- `Onoff.java` runs sTLA+ without and with the compiler and compares what it prints. With more than one worker, TLC itself prints other traces and depths from run to run, and with a limit on `TLCGet("level")` other numbers of states (tlaplus/tlaplus#1569). Compare such runs with several of Java.
- `PrintT.java` compares the steps of eight and four bytes in `Print` with TLC's `FP64`, for all of its polynomials.
- `MachT.java` writes random code and what the interpreter makes of it; `macht.c` runs the machine code and compares: `java -cp ... stla.spec.MachT /tmp/m 1 20000 && macht /tmp/m/cases.bin`.
- `WholeT.java` compares the code for a whole state with the code of the single actions, for the first states of a model, with layouts that are too narrow on purpose.
- `InJava.java` runs the compiler and its machine code inside of Java's TLC, with `machine.c` for the three functions that need the system. So a change can be tried without building the port.
- `Temporal.java` writes random specifications with temporal properties and fairness. About 40 % of them have a counterexample, which has to be the same as in TLC. With `-Dstla.compile.prove=true` TLC gets everything and checks again when the compiler has found nothing. `-Dstla.compile.peek=N`, which works without the compiler, too, checks after every N-th state, so what TLC would do after a minute can be compared as well.
- `Graphs.java` is like `InJava.java`, and at the end it prints a checksum of TLC's files with behavior graphs. With `-Dstla.compile.prove=true` they are the same as without the compiler, byte by byte.
- `Often.java` is like `InJava.java`, but a second thread stops the worker again and again, checks, and writes checkpoints. How such a run ends must not depend on that.
- `model/Store.tla` describes how several workers could share the store: levels, one table in which a place changes only once, and one worker that gets all rows for itself. TLC finds no error for two workers and all graphs with three nodes (52,167,076 states). The program does not do this yet.

An independent review in December 2026 found 18 mistakes that the tests above had not shown. Its cases and tools are here, too:

- `found/` has a module for each mistake that somebody found. `Found.java` runs all of them with TLC and with the compiler, with four sets of options: `java tests/spec/Found.java tla2tools.jar libmachine.so tests/spec/found bin:./stla`.
- `stla/spec/Matrix.java` runs every action of a module beside TLC's evaluator, and says where the code answers although TLC fails, prints, makes new names, or has another value or another class of value. `review/Mx.java` and `Mx2.java` write modules whose actions are all combinations of operators and kinds of values. `-Dmach=LIBRARY` runs the machine code as well.
- `review/G.java`, `G2.java` to `G5.java` write random specifications with what the others lack: values that TLC sorts or lists later, functions that it keeps without their values, printing, many kinds of lines in the configuration.

Options that make rare things frequent, for `Onoff.java`: `-Dstla.compile.after=N` compiles after N states, `.leave=N` hands everything to TLC after N states and `.again=N` comes back after N, `.hand=N` hands over in the middle of a state, `.every=N` lets TLC do every n-th state, `.narrow=SEED` begins with a layout that is too narrow, `.keys=false` takes the number of a value as the key for every VIEW and SYMMETRY, `.groups=N` forgets the groups of permutations when they have more than N numbers, `.ahead=N` looks N states ahead, `.store=false` leaves the states to TLC, `.live=false` the temporal properties, `.machine=2` checks each state against the interpreter, the single actions and TLC.

## Java itself

The port of the tools is only right if Java's own rules arrive.

- `lang/fuzz/Programs.java` writes random Java programs full of side effects. Compile them for the JVM and translate them (`stla.Main --src DIR --reflect 'T!'`), and compare the lines that `T` prints.
- `lang/Maths.java` calls every public method of `Math`, `StrictMath`, `Float` and `Double` with random and special numbers. Run it in Java with `-XX:-OmitStackTraceInFastThrow`.
- `lang/fuzz/Maps.java` and `Sorted.java` do random things with the maps, sets and queues of the library, and print a number for each round that depends on every answer and on the order of the entries after each step. Many keys have the same hash code, some comparators contradict themselves.
- `lang/fuzz/Calls.java` calls the methods of the Java library with random arguments. The library in `jdk/` is not a translation, so this is what shows whether it does the same.
- The other programs in `lang/` look at one thing each, for example `Charsets.java` at damaged UTF-8, `FileOps.java` at files, `Order.java` at the order in which operands are evaluated. Compile one, run it with `java` and with `./stla -cp CLASSES NAME`, and compare what they print.
- `lang/ClassPath.java`: jars that name other jars in their manifests. Its comment says how to run it.
- `lang/Reset.java`: a connection that the other side breaks off.
- Reflection, each with right and wrong objects, values and callers: `lang/Fields.java` reads and writes fields of all types, `lang/FinalFields.java` those that are final or belong to records, enums and interfaces, `lang/Invocations.java` calls methods and constructors with arguments of all types, `lang/Construction.java` makes objects where something is in the way and looks for methods, `lang/ArrayMethods.java` goes through `java.lang.reflect.Array`, and `lang/Access.java` asks who may use what.
- `lang/Subclasses.java`: classes below those of the library, and which of their methods the library calls.
- `lang/Clones.java`: what `clone()` gives for each class of the library, and for a class below it.
- `lang/Nested.java`: values of TLC, streams, lists and comparators that lie in each other 300,000 times. Whatever the tools do with them ends in a `StackOverflowError`, and the program goes on. Its comment says how to compile and run it.
- `lang/OwnLists.java`: lists that only say how to get at an element, and what the abstract classes above them make of that.
- `memory.c` tests `runtime/native/memory.c`.
- `lang/options/Lines.java` runs some 1,300 command lines with Java and with the port: options, files with options, variables, class paths, jars that are damaged or have odd manifests, sizes of memory, assertions, classes that cannot be started, and what happens when the memory is full.
- `lang/Signals.java`: what a signal does, with and without handlers, and what is done at the end of a program that one ends.
- `repl/Sessions.java` types at the REPL, at a terminal or through a pipe, and compares what it answers and its history file.
- `lang/Handles.java`: what `invoke` and `invokeExact` of a method handle say to each kind of method.
- `lang/tables/Options.java` asks Java for all its `-XX:` options, their types, ranges and messages, and writes `resources/tables/options.txt`.

## Memory

```
blood test --release runtime/gc_tests.blood                    # the collector itself, on a heap of a few blocks
java -Xss64m tests/Roots.java .                                # whether it finds every reference
cd tests/model && blood test --release --skip-tag huge          # its rules as a model, for every order in which threads can act
```

- `runtime/gc_tests.blood` runs all 59,049 programs of five steps (take memory of six sizes, drop something, collect), and long random ones with one to eight threads. After each step the objects in use must be whole, new memory must be clean, and if there is no memory, a plain list of what is in use must say so too.
- `tests/model` has the steps in which threads take memory and stop for a collection, one access to shared memory at a time. Blood's model checker goes through all states: no memory is given out twice, no thread runs during a collection, none goes on with what it knew before. Nine mistakes that are put in on purpose are found.
- `Roots.java` reads the code that the translator wrote and follows each reference on every way through every function: where something can collect, all that is needed later must be in a place that the collector knows. It works out by itself which functions collect. With `-Dwithout=1000` it takes away single places and says whether it notices. With `-Dprogram=./stla` (built with `--symbols`) it also says how much the native stack can grow before a thread looks whether it ends: less than half a megabyte, and there are 1.5 behind the end.
- `-Xstress=200` makes any run of the tools collect after every 200 objects and overwrites what is free.

## Languages and encodings

These programs print what depends on the user's settings. Run each with `java` and with `./stla -cp CLASSES NAME`, and compare all bytes.

- `lang/Languages.java`: numbers, dates, messages, names, encodings, for the locale in `LC_ALL` (`dnf install glibc-all-langpacks` brings 885) and for properties such as `-Duser.language=tr -Dstdout.encoding=GBK`. The text of a stack trace is the only thing that is missing here.
- `lang/Cases.java`: small and capital letters in Turkish, Azerbaijani, Lithuanian and two other languages.
- `lang/Encodings.java`: all character sets, every sequence of up to three bytes, every character, and random texts through readers and writers.

`lang/tables/` has the programs that write `resources/tables`. They ask the Java that runs them, so take JDK 21, and give them memory:

```
javac -d /tmp/tables tests/lang/tables/*.java
java -Xmx24g -cp /tmp/tables Locales resources/tables/locales.txt resources/tables/zone-names.txt
java -Xmx28g -Xss16m -cp /tmp/tables Charsets resources/tables/charsets.txt
```

## Others

- `junit/`: a small replacement for JUnit, to run the tests of the tools: suite `junit`.
- `user/`: classes that the port loads as bytecode.
- `remote/`: distributed TLC.
- `web/`: the version for browsers, see [`web/README.md`](../web/README.md).
- The proof manager and its provers have tests of their own in `ocaml/`, `cpp/` and `sml/`.
