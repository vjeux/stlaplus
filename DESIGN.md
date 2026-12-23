# Design

## Why a translator

The tools are 678 Java files with about 117,000 lines of code. Their results depend on details that are easy to lose when code is retyped: the order in which strings are interned, the order of a `HashSet`, integer overflow, which exception wins. The translator takes these from the Java compiler instead of from a reader's memory.

## Objects

- The heap is one array of 32-bit words. A reference is the index of an object's first word, and 0 is `null`.
- Each Java class is a one-word handle, `@derive(Copy, Eq) pub struct C { pub r: u32 }`, and its methods are functions on that type, so `x.foo(y)` stays `x.foo(y, ...)`.
- An object starts with a word that holds its class. Subclasses have consecutive numbers, so `instanceof` is a range check.
- A virtual call goes through a function that matches on the class.
- Classes are initialized on first use, in Java's order. This order decides the numbers of interned strings, and those decide the order of printed sets.

## Memory

- The collector never moves objects. It stops all threads, marks and sweeps.
- Local references that must survive a call are also written to a stack that the collector reads. The caller keeps its arguments alive.
- When that stack is full, the port throws `StackOverflowError`.

## Every function

- takes the shared state `vm: VM` and the thread's state `mut th: Th` as its last arguments,
- fails with `Ex`, which holds the Java exception,
- wraps on integer overflow, as Java does.

## Library

`jdk/` has the parts of the Java library that the tools use, written for this project. Iteration order, number formatting and the like match Java's documented or observable behavior.

## What cannot be the same

- Users' own Java operator overrides (`.class` and `.jar` files) cannot be loaded by a native program. TLC then uses the operator's TLA+ definition.
- JMX and Java Flight Recorder only exist inside a JVM.
- Stack traces have no Java line numbers.
