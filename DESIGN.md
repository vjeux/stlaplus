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

## Memory

- The collector (`runtime/gc.blood`) stops all threads and marks. It never moves objects.
- Local references that must survive a call which may collect are also written to a stack that the collector reads.
- `StackOverflowError` comes when that stack or the native one is full.
- `-Xstress=N` collects at every Nth allocation and overwrites what it frees. That finds references the collector does not know.

## Threads

Each Java thread is a thread of the system. Monitors, `wait` and `notify` live in the word before each object and in 64 wait queues (`runtime/thread.blood`). Loops that wait for other threads ask the collector now and then whether it wants them to stop.

## Library

`jdk/` has the parts of the Java library that the tools use. Iteration order, number formatting, random numbers, the serialization format and the texts of exceptions match Java's. Methods that call each other in Java and can be overridden call each other here too.

## What cannot be the same

- JMX and Java Flight Recorder only exist inside a JVM.
- Stack traces have no Java line numbers.
- Compressed trace files hold the same content, but other bytes.
