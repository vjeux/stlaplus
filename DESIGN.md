# Design

## Why a translator

The tools are 678 Java files with about 117,000 lines of code. Their results depend on details that are easy to lose when code is retyped: the order in which strings are interned, the order of a `HashSet`, integer overflow, which exception wins. The translator takes these from the Java compiler instead of from a reader's memory.

Two of the files have no Blood counterpart because they have no code: `util/ByteArrayInputStream.java` is empty and `tlc2/tool/TLCStateMutSource.java` is one long comment. `overlay/` adds three small files that hold the default values of annotations.

## Objects

- The heap is one array of 32-bit words. A reference is the index of an object's first word, and 0 is `null`. So the heap has at most 16 GiB.
- Each Java class is a one-word handle, `@derive(Copy, Eq) pub struct C { pub r: u32 }`, and its methods are functions on that type, so `x.foo(y)` stays `x.foo(y, ...)`. Overloads have the types of their parameters in the name.
- An object starts with a word that holds its class. Subclasses have consecutive numbers, so `instanceof` is a range check.
- A virtual call goes through a function that matches on the class (`gen/dispatch.blood`).
- Classes are initialized on first use, in Java's order. This order decides the numbers of interned strings, and those decide the order of printed sets.

## Every function

- takes the shared state `vm: VM` and the thread's state `mut th: Th` as its last arguments, if it needs them,
- fails with `Ex`, which holds the Java exception,
- wraps on integer overflow, as Java does.

## NullPointerExceptions

Java explains them: `Cannot invoke "Object.hashCode()" because "<local4>" is null`. The translator makes these texts from the syntax trees with Java's rules (`translator/src/stla/Nulls.java`). Every place that can fail has the number of its text, and `gen/nulls.blood` lists the texts. For classes that a program loads while it runs, the texts come from the bytecode (`jdk/java/lang/NullFlow.java`).

## Memory

- The collector (`runtime/gc.blood`) stops all threads and marks. It never moves objects. The free lines of 32 bytes between them are filled again, also with larger objects.
- So a program can keep less than in Java before the memory ends, where small objects stay between short-lived ones: a third to a half of the heap in the worst cases of `tests/lang/Keep.java`, and Java more than nine tenths. `-Xheap` prints what each collection leaves.
- Local references that must survive a call which may collect are also written to a stack that the collector reads.
- The heap's array is as long as the largest index that the program can compute, 64 GB of addresses. So the compiler proves that accesses are inside and leaves the checks out. Only the part up to `-Xmx` gets memory. In browsers the array is as long as the heap, and the checks stay.
- Blood cannot give out addresses without memory, clear or copy large pieces at once, or write a part of a word that other threads use. `runtime/native/memory.c` does these four things. It is the only C code.
- A `byte`, `char` or `short` in an array is written on its own, because Java promises that two threads can write neighbors at the same time (`tests/lang/Neighbors.java`). In browsers the port writes the whole word, so this promise does not hold there. No tool needs it.
- A thread that finds a new object without a lock sees it finished: a fence stands behind each constructor (`published`).
- `StackOverflowError` comes when that stack or the native one is full.
- `-Xstress=N` collects at every Nth allocation and overwrites what it frees. That finds references the collector does not know.

How threads take blocks from each other and stop for a collection is checked by a model, and the collector itself by programs on a small heap: `tests/README.md`, under Memory.

## The compiler for specifications

`spec/` is not a part of the original. With `-Dstla.compile=true` it turns the next-state relation into machine code for x86-64 while TLC runs (`Compiler`, `Code`, `Mach`). It is off unless you ask for it.

**Known mistakes, 25 December 2026.** With this option, and only with it, TLC can say something else than without it in these cases. They are being fixed one after the other:

- A constraint prints a record or a set, or fails on it: the code has sorted it already, TLC has not.
- A function is an argument of an operator or defined by `LET`, is applied to something, and becomes the value of a variable. `IsFiniteSet` of that variable is an error in TLC, and `TRUE` here; some messages about its type have another text.
- A variable gets a set that depends on the state and that TLC does not list, like `SUBSET y`: the run ends with an exception.
- A part of the specification that is never reached has an interval with very many members: the run ends with an exception.
- An interval with more than 2^31 - 1 members is compared with a model value: TLC stops with an error, the code goes on.
- Typed model values: a value of another kind is looked for in a set of them that TLC has not sorted yet, like `Nat \in {T_a, T_b}`: TLC stops with an error, the code goes on.
- A recursive function of the specification is used as a whole in a part that is never reached: a later error message about this function has another text.
- Two states differ only in characters above U+00FF, and those agree in their low eight bits: TLC takes them for one state, the search on plain numbers for two.
- Very many next states for each state, or very many states at once, and a small heap: it can run out of memory where TLC does not.

The comparisons in `tests/spec` did not show these, because they look at results more than at what is printed, at errors and at memory. An independent review found them, and goes on.

- It learns from the first states which form the value of each variable has, and follows TLC's evaluator (`Tool`) method by method, in the same order.
- The code of an action either ends or asks. If it asks, nothing that it did counts, and TLC's evaluator does this action for this state. That happens where TLC would report an error, and for everything that the compiler does not know. So errors, warnings and traces are always TLC's own.
- With several workers, and without temporal properties, symmetry, a view, or a dump of the states, the fingerprint is made from the numbers of the code (`Print`, eight bytes at a time), and the state itself only if it is new. `Worker` has two more methods for that; all other counting, checking and queueing is TLC's.
- Constraints, invariants and implied actions are compiled too, once for each form that a next state can have, after 50 such states. The code only says "holds", "does not hold" or that it asks. Where an invariant or an implied action is not certain to hold, TLC looks at the state itself, so a violation is always TLC's own.
- A worker writes machine code only between two states. While it holds one, the others go on and may reach what lies behind that state on longer ways. That is so in TLC too, and it matters for `TLCGet("level")`: see `README.md`.
- With one worker, and under the same conditions, the search does not make states at all (`Store`, see below).
- `-Dstla.compile.machine=2` runs an interpreter for the same code beside it, makes every state and fingerprint in TLC's way too, and stops if anything differs. How it is tested: `tests/README.md`.

### The search on plain numbers

With one worker, TLC's queue, its set of fingerprints and its trace file stand still while `Store` searches, in the same order: first in, first out.

- A state is a row of 64-bit words. Each part of its value has a place in the row with as many bits as it needs (`Pack`). A value that has no place gives all rows a wider layout, and one of another form gives them new forms. Rows are never dropped.
- Whether a state is known is decided by its whole row, not by a fingerprint. So here two states can never be taken for the same one. TLC's fingerprints are made at the end, for what it says about them, and whenever TLC gets the states.
- One piece of code makes all next states of a state, in TLC's order, with row and hash (`Whole`). It keeps values in processor registers (`Mach`). The next states of up to 64 states ahead are made at once and their places in the table are read together, because most of the time goes into waiting for memory. They are looked at one after the other, so the order does not change.
- Where an action asks, or a constraint, invariant or implied action is not certain, TLC's `Worker` gets the state from the queue as always and does what is left of it: `overlay/tlc2/tool/Worker.java` is TLC's file with a few marked lines. What it finds goes back to the store.
- Whoever needs TLC's own files gets them: before a trace is printed, before a checkpoint, when the memory is not enough (a quarter of the heap), and at the level at which TLC's queue on disk gives up, the store hands everything over, with the same records at the same places in the files. Then TLC goes on, as if there had never been a store.

## Threads

Each Java thread is a thread of the system, or a worker of the page in a browser. What differs is in `runtime/native/` and `web/runtime/`. Monitors, `wait` and `notify` live in the word before each object and in 64 wait queues (`runtime/thread.blood`). Loops that wait for other threads ask the collector now and then whether it wants them to stop.

## Classes of users

- Classes that a program loads while it runs get numbers above those of all translated classes. Their objects lie on the same heap, and their `Class` object says how long they are and where they have references.
- An interpreter for bytecode runs their methods (`jdk/java/lang/Interpreter.java`, written in Java and translated like the rest). It calls translated methods by the numbers that reflection uses, for which `gen/reflect.blood` lists all public members.
- When translated code calls a method that such a class can override, and the object has a number above the translated classes, `gen/dispatch.blood` hands the call to the interpreter.
- Lambdas, annotations and `java.lang.reflect.Proxy` in such classes are made by the same means.

## Library

`jdk/` has the parts of the Java library that the tools use. Iteration order, number formatting, random numbers, the serialization format and the texts of exceptions match Java's. Methods that call each other in Java and can be overridden call each other here too.

`Math.sin` and its kind may differ in the last bit from one Java to another. On x86-64 Java uses Intel's code for `exp`, `log`, `log10`, `pow`, `sin`, `cos` and `tan`, and fdlibm for the others. `StrictMath` is fdlibm line by line. `IntelMath` is written by `translator/tools/ToJava.java` from Intel's assembly, one statement for each instruction. The instruction `rcpps` gives other bits on processors of AMD and Intel, and a few results depend on them, in Java too; in browsers there is no such instruction, so the last bit can be another one there.

`resources/zones.txt` has Java's names of the time zones (`tests/lang/tables/ZoneNames.java` prints it); when their clocks change comes from the system's files.

## Languages and encodings

Java takes the language of its messages, the one of its numbers and dates, and the encoding from the C library. `jdk/java/lang/Host.java` does that too. It also turns names of files, arguments and variables from bytes into text and back, with the same `?` for characters that the encoding does not have.

`resources/tables/` has what differs between languages, `locales.txt` and `zone-names.txt`, and the character sets, `charsets.txt`. Nothing in them is from Java's sources: the programs in `tests/lang/tables/` ask Java for every answer and write the answers down. `gen/tables.blood` has the three files as strings. English and the character sets of Unicode are in the code, so a program that needs nothing else never unpacks a table. In browsers there are only those.

## What cannot be the same

- JMX and Java Flight Recorder only exist inside a JVM.
- There are no stack traces: compiled code does not know Java's lines.
- Compressed trace files hold the same content, but other bytes.
