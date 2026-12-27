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
javac -d /tmp/spec -cp tla2tools.jar spec/stla/spec/*.java spec/tlc2/tool/*/*.java overlay/tlc2/tool/*.java overlay/tlc2/tool/liveness/*.java overlay/tlc2/value/impl/*.java tests/spec/*.java tests/spec/stla/spec/*.java
java tests/spec/Gen.java /tmp/random 1 600                                          # 600 specifications, seed 1
java tests/spec/Gen.java /tmp/checks 1 600 checks                                   # with invariants, constraints, properties of steps
java tests/spec/Many.java /tmp/many 1 600                                           # with more states, and values that change their form late
java tests/spec/Temporal.java /tmp/temporal 1 600                                   # with temporal properties and fairness
java tests/spec/Again.java /tmp/again 1 400                                         # with recursive operators as conditions in actions
java tests/spec/Conditions.java /tmp/conditions 1 600                               # with invariants of many conditions, one of which fails somewhere
java tests/spec/Behind.java /tmp/behind 1 600                                       # the same with conditions that read something only behind another one
java tests/spec/All.java tla2tools.jar:/tmp/spec /tmp/out 2000 /tmp/random DIR...    # each step beside TLC's evaluator
java tests/spec/Onoff.java /tmp/out 1 bin:./stla '-Dstla.compile.after=5 -Dstla.compile.machine=2' /tmp/random DIR...
```

- `All.java` runs `Check` on every model below some directories: a search by TLC's evaluator, and for each state the next states by the compiler. Their order, texts and fingerprints and the invariants must be the same. It also counts how often the code asks, and why.
- `Keyed.java` writes random specifications with SYMMETRY or VIEW, or both: `java tests/spec/Keyed.java /tmp/keyed 1 600`. With `-Dstla.compile.machine=2`, each state that the code compares by a part of its row is also compared with TLC's smallest state.
- `Miss.java` writes random specifications in which the code knows something at one place only: `java tests/spec/Miss.java /tmp/miss 3 100`. Three mistakes of December 2026 come up in them again: the question about a set or an interval whose known parts were not in its key (in 3 of these 100), the length of a part of a sequence that counted without its test (8), and code for the members of a large set whose result was read as the wrong kind (11). For the last one, compare with `-Dstla.compile.sum=true`: the number of states can be right.
- `Onoff.java` runs sTLA+ without and with the compiler and compares what it prints. With more than one worker, TLC itself prints other traces and depths from run to run, and with a limit on `TLCGet("level")` other numbers of states (tlaplus/tlaplus#1569). Compare such runs with several of Java.
- `PrintT.java` compares the steps of eight and four bytes in `Print` with TLC's `FP64`, for all of its polynomials.
- `MachT.java` writes random code and what the interpreter makes of it; `macht.c` runs the machine code and compares: `java -cp ... stla.spec.MachT /tmp/m 1 20000 && macht /tmp/m/cases.bin`.
- `WholeT.java` compares the code for a whole state with the code of the single actions, for the first states of a model, with layouts that are too narrow on purpose.
- `Same.java` compares the code that two versions of the compiler make: `java tests/spec/Same.java tla2tools.jar OLD NEW DIR...`, where OLD and NEW are directories with the classes and `libmachine.so`. The numbers of registers, questions and values do not count (`stla/spec/Meaning.java`). It is for changes that should only make the compiler itself faster.
- `ReadsT.java` asks what each condition of the invariants depends on, because the search leaves out those that a step can't have changed. A state gets other values in all words that a condition is said not to read, and the code and TLC have to say the same as before. TLC also gets a state that notes which variables it looks at. `Reads.java DIR SEED COUNT` writes models for it: `java -cp ... stla.spec.ReadsT Rd1 Rd1 400 200`.
- `FewT.java SEED COUNT` compares the possible error models of a temporal property, put together (`Live.Few`), with the plain list of them, for random tests: `java -cp ... stla.spec.FewT 1 4000`.
- `LoopsT.java` lets `Loops` and `Cycle` look for counterexamples in random behavior graphs, and compares each answer with the plain definition. The specification only says which formulas there are: `java -cp ... stla.spec.LoopsT Ring Ring 400 1`. A whole run of TLC would nearly never show a mistake there.
- `Warned.java` writes random specifications in which TLC warns, in steps, constraints, invariants, views, fairness conditions and properties: `java tests/spec/Warned.java /tmp/warned 1 400`. TLC prints its first warning twice, so what counts is how often and when something is evaluated. Java gives a warning of its own for most garbage collectors, which would be the first one: compare with `-XX:+UseParallelGC`.
- `Again.java` writes random specifications with recursive operators as conditions in actions: `java tests/spec/Again.java /tmp/again 1 400`. TLC makes a next state for each way in which such a condition is true.
- `Big.java DIR SEED COUNT` writes initial predicates with 1,000 to 4,000,000 states, so that the table and the rows grow, with sets of all kinds and filters over them.
- `Ways.java DIR SEED COUNT` writes initial predicates with 7 to 12 variables, in which `\/`, IF, CASE, `\E` and `=>` give values to different variables and then meet again. Run them also with `-Dstla.compile.infer=false`, so that the forms of the values are not known, with `-Dstla.compile.start.room=8`, so that the array for the states is full after nearly each of them, and with `-Dstla.compile.sum=true` on both sides.
- `Errors.java DIR SEED COUNT` writes models that fail late, in a value that a state shares with a constant or that TLC keeps as it was written. The whole text of the error counts, with the positions.
- `Ends.java` compares how a run ends after an error with Java's TLC: the text, the files of a trace, a checkpoint and what TLC makes of it. Its random models violate something after 10 to 30,000 states, with temporal properties, a VIEW, SYMMETRY, an ALIAS or a POSTCONDITION, and with TLC's options for traces: `java -cp CLASSES:tla2tools.jar:CommunityModules-deps.jar Ends /tmp/ends 16 java tla2tools.jar:CommunityModules-deps.jar ./stla 1 1000 -Dstla.compile.proof=true`.
- `Typed.java DIR SEED COUNT` writes models with model values of up to three types (`A_1`) beside others: most of them have an error that TLC only finds late.
- `Mix.java DIR SEED COUNT` writes models with functions whose arguments are model values and values of another kind.
- `CommonT.java` compares the rule for whether TLC can compare values with the slow one that looks at all pairs, and with TLC itself, on random values.
- `Holds.java DIR SEED COUNT` writes models whose states have sets that TLC keeps as they were written, alone and as parts of other values; some of them have SYMMETRY, a VIEW or a temporal property.
- `MeetsT.java` compares the rule for which values may be looked up in a filter (`Engine.meets`) with TLC, on random sets that TLC does not list by itself, and random values.
- `Listed.java` writes models with a constant that TLC keeps as it was written, a state in which something makes TLC list it, and others that can show whether it has a list: `java tests/spec/Listed.java /tmp/listed 1 400`. Some of them do not parse; those prove nothing.
- `Kept.java` writes models for each place where TLC keeps a set as it was written (a constant, a part of one, an argument, the domain of a function, …), with each way to make TLC list it: one state uses the set, later ones look at it. In the directory `twin` are the same models with the set written in place: where TLC says the same for both, a model proves nothing: `java tests/spec/Kept.java /tmp/kept 1 6`. A file with lines `ROW COLUMN` as fourth argument takes only these. No model says something about a set in a state or in an operator with a property, where the use makes no list or nobody looks at it later.
- `Pairs.java` writes invariants, constraints and properties with two conditions that have the same name in them, a function or a set. What the second one finds can depend on what the first one has done with it, also in a step that changes nothing that the first one reads: `java tests/spec/Pairs.java /tmp/pairs 1 3000`. In the directory `twin` the first condition has the value written in place.
- `Shares.java` has models in which one of several workers can list a set for the others, and models in which TLC lists nothing: whether there is code for them does not depend on the timing.
- `Sorted.java` writes models with something that TLC only sorts later: the argument of an action, and the S of a `Seq(S)`. One state uses it, others show whether it is sorted by now, by a text, an error or the number of next states: `java tests/spec/Sorted.java /tmp/sorted`. In the directory `twin` are the same models without the use, or with the argument written in place: where TLC says the same for both, a model proves nothing.
- `InJava.java` runs the compiler and its machine code inside of Java's TLC, with `machine.c` for the three functions that need the system. So a change can be tried without building the port.
- `Temporal.java` writes random specifications with temporal properties and fairness. About 40 % of them have a counterexample, which has to be the same as in TLC. With `-Dstla.compile.prove=true` TLC gets everything and checks again when the compiler has found nothing. With `-Dstla.compile.wide=true` each tableau counts as one with more than 64 nodes. `-Dstla.compile.peek=N`, which works without the compiler, too, checks after every N-th state, so what TLC would do after a minute can be compared as well.
- `AsMade.java` makes models in which the same state is made again and again, each time written in another way (`{0}` and `0..0`, `<<1, 2>>` and `[i \in 1..2 |-> i]`), and temporal properties print it: `java tests/spec/AsMade.java /tmp/made 1 400`. What they print shows which of the equal states TLC has at hand.
- `Loud.java` makes models from those of `Temporal.java` in which actions, predicates, invariants and constraints print: `java tests/spec/Loud.java /tmp/loud 1 400`. Everything that TLC prints has to come as often and in the same order.
- `Graphs.java` is like `InJava.java`, and at the end it prints a checksum of TLC's files with behavior graphs. With `-Dstla.compile.prove=true` they are the same as without the compiler, byte by byte.
- `Often.java` is like `InJava.java`, but a second thread stops the worker again and again, checks, and writes checkpoints. How such a run ends must not depend on that.
- `Points.java` writes checkpoints at random moments, ends the process at once, and lets TLC go on from there without the compiler: it has to find all states. With several workers and the model in `points/`: `java -cp CLASSES Points LIBRARY tests/spec/points/Files.tla 1536 4 25 1 -Dstla.compile=true,-Dstla.compile.after=20,-Dstla.compile.crew.least=8,-Dstla.compile.crew.while=0`. With `-Dpoints.on=true` the first process goes on after its checkpoint until the model ends with an error, and TLC has to come to the same end from there.
- `Stopped.java` is the same for several workers: it stops all of them at any time, writes checkpoints and takes everything from the store. While they are stopped, nothing may change.
- `-Dstla.compile.proof=true` lets TLC work out the next states of all states once more when the store has done its work: there have to be as many as were counted, each of them has to be there, and the numbers of new states and the depth have to fit. This does not depend on the order, so it is the check for several workers.
- `model/Crew.tla` describes how several workers search together on the rows of the store: how they begin, take states, enter new ones, wait, wake each other and end. TLC finds no error for two workers, neither for all graphs with three nodes (`CrewMC.cfg`, 8,710,587 states) nor for some with five, where they find the same new state at the same time or want the same place in the table (`CrewMC5.cfg`, 9,373,460 states). It finds 12 mistakes that were put into the model to see whether it would, among them a missing signal, a lost race that nobody notices, and a table without room.

An independent review in December 2026 found 18 mistakes that the tests above had not shown. Its cases and tools are here, too:

- `found/` has a module for each mistake that somebody found. `Found.java` runs all of them with TLC and with the compiler, with five sets of options: `java tests/spec/Found.java tla2tools.jar libmachine.so tests/spec/found bin:./stla`. Where a mistake only shows with other options, the module names them in a line `\* compiler: `, and then it also runs with these. With a line `\* warnings`, TLC's warnings count, too. With a line `\* workers: 4` it runs with four workers, and only the exit code and the first error count. With a line `\* timing: 0 75` TLC itself ends now with one of these exit codes and now with the other one, so both are right.
- `ByCode.java` counts the states that the code does and those that it leaves to TLC, with two versions of the classes: what goes to TLC without need is slow, and nothing else shows it.
- `Forms.java` compares the forms that the analysis before the search finds with those that stand in models of `found/`, in lines like `\* form of x: 0..8`: a form that is too small or too wide only makes a run slower, so nothing else shows it. The same with lines like `\* count: components: enough for all`, which have to stand in the report of `-Dstla.compile.count`.
- `stla/spec/Matrix.java` runs every action of a module beside TLC's evaluator, and says where the code answers although TLC fails, prints, makes new names, or has another value or another class of value. `review/Mx.java` and `Mx2.java` write modules whose actions are all combinations of operators and kinds of values. `-Dmach=LIBRARY` runs the machine code as well.
- `review/G.java`, `G2.java` to `G5.java` write random specifications with what the others lack: values that TLC sorts or lists later, functions that it keeps without their values, printing, many kinds of lines in the configuration.

With `-Dstla.compile.machine=2`, everything that the code knows about a number (its value, the least and the largest one, the bits that it can have) is compared with the number itself, wherever it is worked out: also where nobody uses it. `-Dstla.compile.apart=true` gives each piece of code other numbers for its registers, so a register that comes from another piece of code is found. `-Dstla.compile.sum=true`, with and without the compiler, prints a line at the end that is made from the fingerprints of all states, in whatever order they came: so a state with a wrong value is noticed, also if the numbers of states are right (`KindOfMember`). The first two together find each of the mistakes behind `KnownWords`, `TwoWaysMeet`, `PartOrCount`, `BoundByTest`, `FailsElsewhere` and `FromOtherCode`, but only in a specification in which the case comes up.

Options that make rare things frequent, for `Onoff.java`: `-Dstla.compile.after=N` compiles after N states, `.leave=N` hands everything to TLC after N states and `.again=N` comes back after N, `.hand=N` hands over in the middle of a state, `.every=N` lets TLC do every n-th state, `.narrow=SEED` begins with a layout that is too narrow, `.keys=false` takes the number of a value as the key for every VIEW and SYMMETRY, `.groups=N` forgets the groups of permutations when they have more than N numbers, `.ahead=N` looks N states ahead, `.store=false` leaves the states to TLC, `.live=false` the temporal properties; for these, `.graph=false` puts each state into the graph one by one, `.word=N` writes what the predicates say in words of N bits, so that there are many pieces of code, `.nodes=N` puts at most N nodes of several formulas into one word, `.out=N` begins with room for N words of next states and `.graph.room=N` with N for their records, `.graph.words=N` leaves N words of memory for the graph, `.doubt=N` lets the predicates ask TLC for every N-th state or so, `.single=true` gives each of them code of its own, as if they were too long together, `.turns=N` goes N times through all states to find the nodes that a behavior can have, `.seen=N` remembers N states that were looked at, and `.loops=false` looks at all pairs of a state and a node for each formula; `.machine=2` checks each state against the interpreter, the single actions and TLC. `.answers=N` leaves room for the answers to about N questions (`found/PairsOfWorkers.tla` needs more). For several workers: `.alone=N` lets the first one do N states alone, `.crew=N` lets N of them search together (0: none), `.crew.piece=N` in pieces of at most N states, `.crew.least=N` as soon as N states wait, `.crew.end=N` for N visits to the list at a time, `.crew.large=N` lets them fill larger tables from N places on, and `.crew.while=N` judges after N nanoseconds whether they are faster than one (0: never).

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
- `user/Community.java` calls all operators of the CommunityModules that are written in Java with random values, right and wrong ones, and compares the values and errors: `java tests/user/Community.java /tmp/out java tla2tools.jar CommunityModules-deps.jar ./stla 60 1`. It says how many had a value, because a run without any would look good, too. It also starts some programs, `echo` and `sh`.
- `user/Whose.java` checks that the user's classes count where the program has compiled ones for the CommunityModules: other classes in front or behind, another index class, a class beside the module, one changed letter, classes of the user that use or extend them, other releases, and two releases mixed.
- `remote/`: distributed TLC.
- `web/`: the version for browsers, see [`web/README.md`](../web/README.md).
- The proof manager and its provers have tests of their own in `ocaml/`, `cpp/` and `sml/`.
