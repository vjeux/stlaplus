# Design

## Why a translator

The tools are 678 Java files with about 117,000 lines of code. Their results depend on details that are easy to lose when code is retyped: the order in which strings are interned, the order of a `HashSet`, integer overflow, which exception wins. The translator takes these from the Java compiler instead of from a reader's memory.

Two of the files have no Blood counterpart because they have no code: `util/ByteArrayInputStream.java` is empty and `tlc2/tool/TLCStateMutSource.java` is one long comment. `overlay/` adds three small files that hold the default values of annotations, and has copies of some of TLC's files with a few lines that differ, each marked with `sTLA+`: `Context`, `FP64`, `TLCState` and `TLCStateMut` give the same answers with less work, the others know the compiler for specifications.

## Objects

- The heap is one array of 32-bit words. A reference is the index of an object's first word, and 0 is `null`. That gives 16 GiB of addresses. The stacks that the collector looks at lie behind the heap and share them.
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
- Each collection goes through all objects that are alive. If collections have taken more than a tenth of the time, twice as much memory may be used up until the next one, but no more than a third of the heap.
- So a program can keep less than in Java before the memory ends, where small objects stay between short-lived ones: a third to a half of the heap in the worst cases of `tests/lang/Keep.java`, and Java more than nine tenths. `-Xheap` prints what each collection leaves.
- Local references that must survive a call which may collect are also written to a stack that the collector reads. A method takes words there only where it keeps something, so a way through it that keeps nothing costs nothing (`translator/src/stla/Frames.java`). Code that makes the text of an error and then ends with it is in functions of its own, `NAME_x1` and so on, marked `@cold`: otherwise its references would need words on every way.
- Nodes of the syntax tree, names, and the counters for nodes are not collected while a specification is in use (`Build.LASTING` in the translator), so references to them need no words there. Each one registers itself when it is made, and an array that a node has is registered before another one takes its place (`jdk/java/lang/Lasting.java`). Before the next specification, in the REPL and when SANY reads several files, the tools say that nobody uses the old ones any more, and what cannot be reached is free again. A program of a user that reads specifications again and again keeps the nodes of all of them.
- Whether the collector finds every reference is checked in the generated code by `tests/Roots.java`, which knows nothing of how the translator decides.
- The heap's array is as long as the largest index that the program can compute, 64 GB of addresses. So the compiler proves that accesses are inside and leaves the checks out. Only the part up to `-Xmx` gets memory. In browsers the array is as long as the heap, and the checks stay.
- Blood cannot give out addresses without memory, clear or copy large pieces at once, or write a part of a word that other threads use. `runtime/native/memory.c` does these four things. It is the only C code.
- A `byte`, `char` or `short` in an array is written on its own, because Java promises that two threads can write neighbors at the same time (`tests/lang/Neighbors.java`). In browsers the port writes the whole word, so this promise does not hold there. No tool needs it.
- A thread that finds a new object without a lock sees it finished: a fence stands behind each constructor (`published`).
- `StackOverflowError` comes when that stack or the native one is full. A thread looks when it takes words of the first one, after every 512 (`LOOK`), and each cycle of calls has a method that takes some.
- `-Xstress=N` collects at every Nth allocation and overwrites what it frees. That finds references the collector does not know.

How threads take blocks from each other and stop for a collection is checked by a model, and the collector itself by programs on a small heap: `tests/README.md`, under Memory.

## The compiler for specifications

`spec/` is not a part of the original. It turns the next-state relation into machine code for x86-64 while TLC runs (`Compiler`, `Code`, `Mach`). It is on by default since 1.1.0; `-Dstla.compile=false` turns it off.

Much of its design comes from [blood-tla](https://github.com/BeLazy167/blood-tla) by BeLazy167 (MIT, `spec/LICENSE-blood-tla`), a model checker for TLA+ written in Blood; `docs/engine.md` there explains it well.

[spec/WHY.md](spec/WHY.md) goes through every operation and says why the code may answer, or that it asks.

What it must not do, and how it avoids it. An independent review in December 2026 found all of these as mistakes that the comparisons had not shown; each one is a module in `tests/spec/found`:

- **Work something out that changes TLC's own values.** A value of TLC with a part that is not listed or not sorted yet can answer in another way once somebody has asked it. The code only answers for values whose parts are all listed and sorted (`Compiler.plain`); of any other it uses the members, from a new object. Nothing is worked out ahead of time that makes a new string, because strings are in the order in which they were made.
- **Hand over a state that TLC would have in another form.** Where a constraint may print something or fail, TLC does the whole action with its own objects (`Store.tell`). A function that TLC keeps without its values is no value for the code (`Compiler.keep`).
- **Go on where TLC stops, or stop where TLC goes on.** Every pair of members has to be comparable, whichever TLC compares; long intervals, typed model values and small `-maxSetSize` are up to TLC; whatever goes wrong while code is made only means that there is no code.
- **Need more memory than TLC.** Code, lists of next states and rows have limits that depend on the heap.

**One line that is missing on purpose:** where the search on plain numbers has done the whole run, TLC's estimate of how likely it has taken two states for one is not printed, because the states were compared as a whole. Only the first ones, about 200, or some thousand with several workers, were found by TLC before there was any code, and those it compares by fingerprints: that two of so few have the same one is about as likely as 1 in 10^14, or 1 in 10^12. So `Model checking completed. No error has been found.` stands there alone (`Run.exact`). The estimate is still there with `-tool`, for programs that read the output, and when TLC has done a part of the run by fingerprints. `-Dstla.compile.estimate=true` brings it back; the comparisons with Java use that.

**Wrong results in earlier versions:** with the compiler, all versions up to commit 6838ea17 could give wrong results without a message. These mistakes are repaired, each has a test in `tests/spec/found`:

- Code for an expression takes the parts of a set or an interval that are known at its place as constants. Which values these were was not part of what the code is found again by, so code for `1..n` could answer for `2..n`, too. States were missing, and in one case a violated invariant was not reported (`KnownWords`; repaired in 98d121b7).
- Where two ways through the initial predicate meet again, the steps behind them were found by the variables that have a value, but only the first six variables counted. With seven or more, a disjunction and at least 1,000 initial states, some of these were missing (`TwoWaysMeet`).
- `SubSeq(q, m, n)` tests that the part lies inside of the sequence. That its length is not larger than the sequence was then taken for granted in other branches, too, where the same number was the end of an interval (`PartOrCount`, `BoundByTest`).
- A name whose value is always the same counted as known everywhere, also if TLC has to work out something for it that can fail. So the search could go on where TLC ends with an error (`FailsElsewhere`).
- A name of a quantifier in the initial predicate, over a set that takes TLC long, could stand for a register of another piece of code. Then initial states had wrong values (`FromOtherCode`).
- TLC goes through a large set or function for a question of the code, and after 500 members the body gets code of its own. Whether that gives a boolean or another value was kept in one place for the code and for the members that TLC still works out itself. One of the other kind changed it, and then numbers became `TRUE` (`KindOfMember`).
- In an action, TLC goes through `\A x \in S : P` with the first member first, and then from the last one to the second. An expression takes them one after the other. Both end with the first member for which `P` is false. An operator that uses itself, where it is a condition in an action, was taken for an expression, so an error or a print of another member could be missing (`TurnedAll`, `TurnedSelf`).
- TLC's fingerprint takes the low 8 bits of each character. So "Ω" and "©" are one string there, and two states that differ only in this are one state. The code left states with such strings to TLC, but it did not see them when one came out of an `IF`, a `CASE` or a table. Then it counted more states than TLC (`LettersIf`, `LettersLate` and others).
- An operator that uses itself, where it is a condition in an action, makes one next state for each way in which it is true. The code took it for a condition with one way as soon as it met a call of the operator inside of itself, whatever that call passes on. With `F(p, k) == IF k = 0 THEN p ELSE F(a \/ b, k - 1)`, `F(TRUE, 1)` has two ways. So the number of generated states was too small; the distinct states and the verdict were right (`WaysOfAnArgument`, `WaysSideBySide`, `WaysThroughLet`, `WaysPassedOn`).
- TLC keeps the value of an operator's argument as soon as somebody asks for it. If the argument then stands as a part of the action, it is one way, also if it is a disjunction with two true parts. The code went through the expression again and counted each way: with `G(p) == p => p`, `G(a \/ b)` made two next states instead of one. The same happened with initial states. The distinct states and the verdict were right (`WaysOfAKeptOne`, `WaysKeptBefore`, `WaysKeptInit`, `WaysKeptThroughLet`, `WaysKeptNext`). An action that uses an argument in both manners is left to TLC now.

- TLC keeps a function without a list of its values if somebody applies it before anybody asks for all of it: `g[1]` works out one value, and an error in `g[2]` does not come. It remembers this for a name, but not for one with a prime or inside of `ENABLED`. The code did not follow all of that. So it could say that no error has been found where TLC ends with one: if the function was applied at one place and used as a whole at another one (`KeptLater`, `KeptPrimed`, `KeptInTests`), if an operator passed it on to another operator (`PassedOn`, `PassedToTwo` and nine more), or if it was given to `IsFiniteSet` (`KeptFunctions`, `KeptAgain`, `KeptInside`).
- A value is looked up in a filter `{y \in T : P}`. As soon as TLC has a list of its members, it compares the value with them instead, and that can fail. The code went on (`ListedFilter`), or the error had other words (`ListedForCount`).
- `TLCEval` makes a function of a tuple or a record, and lists an interval. The code left them as they were. So an error could have other words, and an interval was printed as `1..2` instead of `{1, 2}` (`EvaluatedAny`, `EvaluatedSet` and three more).
- TLC prints the first warning of a run twice, because the first time there is a line about `-nowarning` with it. The second one came later or never where the compiler works something out less often than TLC. The verdict and the numbers of states were right (`WarnedTwice` and nine more).

- The code leaves a part of an action to TLC where it has to ask, and nothing that stands behind that place in the same part is ever reached. So it was not written, but its next states were counted. From there on a next state was taken for one of another action: states were missing, traces named the wrong action, and invariants were left out that read what had changed (`AsksInOnePart` and three more). Only a0a6c5cf and 6838ea17 have this mistake. A next state has its number from the start now, and nobody counts them again.
- TLC keeps one object for each constant, and sorts what stands in the domain of a function only when somebody compares it. From then on `ToString` writes it in another way: `[b |-> 2, a |-> 1] :> 7` becomes `[a |-> 1, b |-> 2] :> 7`. The code compares values of its own, so TLC's object stayed as it was, and a condition on the text could give another answer: too few states, or a violation that is not there (`SortedLater` and nine more). TLC does everything now in such a specification (`Unsorted`). In a0a6c5cf small specifications showed it with the default options, in the versions before only with others.

The first six have one cause: something that was true at one place of the code was used at another one. Comparing each state of the code with TLC's evaluator (`-Dstla.compile.machine=2`) shows each of them, but only for a specification in which the case comes up, and the random specifications of the tests had none. The version 34ceaa14 also ended with an exception if a set inside of a tuple or a record was always empty at first and then got more than 63 members (`WideInside`, repaired in 98d121b7).

**Repaired in 1.0.0,** all of them wrong in 0.1.0 with the option:

- TLC keeps `S \cup T`, `S \cap T`, `S \ T`, `UNION S` and filters over sets that it does not list as they were written. When somebody compares or counts one, it puts a sorted list into the same object, and that can be noticed later: a member that could not be compared before is found then, or the other way round. The code did not follow that where such a set is a part of another constant, comes through `CHOOSE`, an operator's argument, the condition of a filter or an `EXCEPT`, and where the code answers `=` and `Cardinality` by bits. So it made too many states, missed errors, or had some that are not there (`ListedCount`, `ListedCut`, `HiddenInFilter`, `ListedByTheCheck` and 21 more).
- Where both ways through a condition ask, the code behind it was still written and could read a register that nobody has filled. The run ended with an error.

**Repaired in 1.1.0,** all of them wrong in 1.0.0 with the option:

- For `A \cup B` where only `B` is listed, TLC looks into `B` first. The code looks into `A` first. So `0 \in Nat \cup {"none"}` is true, and TLC ends with an error, because it can't compare 0 with "none". With a model value in place of the string both say the same.
- TLC keeps the value of `TLCEval` of a constant at its place in the text, and lists what is inside of it later on. The code has a value of its own. With a set that TLC does not list inside of a tuple or a record, as in `TLCEval(<<UNION {SUBSET {1, 2}, SUBSET {2, 3}}>>)`, a specification that counts it in one state and goes through it in another one can get too many states, an error that is not there, or none where TLC has one.
- To go through `SUBSET S`, TLC counts the members of `S` first, and so `S` gets a list in TLC's own object. For `x' \in SUBSET S` and for initial states the code went through a new object.
- With several workers, all have the same objects of the constants, and whoever comes first lists one. What the others find then depends on the timing, and the code has another one: in a model where TLC with four workers ends with an error in each run, there is none with the option.

- The members of `S \cap T` are those of `S`, as they are written there. For a filter over it, the code only looked whether TLC can compare a value with the members of one of the two. With `0..2` as the domain on one side and `{0, 1, 2}` on the other one, that is not the same, and an error was missing.
- TLC looks for a value in a set that nobody has sorted from the left on, and in a sorted one by halves. The code only has sorted ones. That is the same unless there are three values of which TLC can compare the second one with both others, but not the first one with the third one, such as functions over `0..2`, over `{0, 1, 2}` and over `{m, 1, 2}` with a model value `m`. Then an error could be missing.
- TLC works out all values of a function when it makes it, if its domain has a list. Where TLC does not list one of the members of the domain, the code only looked whether the domain can be worked out. So if nobody asked for a value, as in `{1} \in DOMAIN [s \in {SUBSET {1}, {1}} |-> 1 + "a"]` or in `ENABLED (x' = [s \in S |-> ...])`, an error was missing, or a line that is printed there.

- TLC keeps a function as it was written if its domain has no list (`[p \in S \X T |-> ...]`) or if it is applied before anybody asks for all of it. Its domain is `S \X T` then, and looking for something in it that is no tuple is an error; as soon as TLC has worked out all values, the domain is a list, and the same question is false. The code took a list each time. Also, whether an error in one of the values comes at all depends on who has asked for all of them: the code thought that a name keeps its function for the whole action, but in front of the last variable that gets its value, TLC works out the names of a `LET` again wherever they are used, and an argument again after another variable has got its value. And of the conditions of an invariant the code only looks again at those that can have changed; one that uses the same name as another one belongs to it.
- `\div` and `%` of `Naturals` and of `Integers` are two methods in TLC, and the one of `Naturals` rounds to 0. The code always took the other one, also where no module has `Integers`.
- Where a condition is known while the code is made, the code wrote both ways. A constant function has a tuple's cells on one way and an interval's on the other one, and what is known is read at once, while the code is made: so a cell was read that isn't there, and the run ended. Now only the way that is taken is written, and a mistake that shows itself while code is made leaves that part to TLC and doesn't end the run.
- Whether a specification has functions that TLC keeps as they were written was not looked up in its VIEW. If the only one stands there, the code did `DOMAIN` of it as if it had a list, and an error was missing.
- `tlc2.tool.CheckImplFile` goes through the trace file after the search. With the store, most of its records were not there yet, and it went on forever.
- With several workers and more than 32,767 steps from an initial state, a run ended with "when writing the disk" as soon as many states waited.

**Repaired in 1.3.0:**

- With several workers and a temporal property, the exit code could be 255 instead of TLC's 75 if the next-state relation itself fails. Without the property it was right.

**Repaired in 1.4.0,** wrong in 1.1.0, 1.2.0 and 1.3.0:

- A constant whose members come more than once as it is written, such as `K == UNION {SUBSET {1, 2}, SUBSET {2, 3}}`, that becomes the value of a variable (`x' = K`), and an action that takes a next value out of it (`y' \in K`): the code went through all of them, and TLC through the list that it has made meanwhile. Then the number of generated states was too high. The number of distinct states and the exit code were right.

**Repaired in 1.5.0,** wrong in all versions before:

- TLC works a name of a `LET` in an action out again each time, and an argument as soon as another variable has a value in the next state. The code kept the first value. For a function with several arguments and no values that can be seen: its first copy gets a list as soon as somebody looks at it as a whole, and the next one has none. So TLC ends with an error where `<<f>>[1] \in Seq(Nat)` comes after `f = f`, and the code went on (`ListedInAnotherBranch`, `ListedBeforeAVariableHasAValue`). The same held for `IsInjective` of a function whose values can't be compared.

**Repaired in 1.6.0,** wrong in 1.1.0 to 1.5.0:

- A set that TLC keeps as it was written can be a part of another one in a state, as in `o' = [a : K]` or `K \X {1}`. In TLC that part is the object of the constant itself. It gets a list as soon as somebody compares, counts or prints the value of the state, or when it is asked for its size; from then on `o' \in K` takes each member once and in order. A row doesn't know whose object its parts are, and the engine asked such sets for their size when TLC doesn't. So the number of generated states could be another one, and the order of the next states, and with it the state that an error leads to. Now such a set only gets a row if that makes no difference for any of its parts (`Filled.calm`; `CountedInARecord`, `CountedInAProduct`, `CountedInAFunction`, `LookedAtInARecord`, `SubsetOutsideOfTheView`).

**Repaired in 1.7.0:**

- Wrong in 1.1.0 to 1.6.0: when the memory gets short, the engine throws away TLC's objects for values and makes them again from their parts. For a set that TLC keeps as it was written, only the object knows what it is, and what came out was a function. So a run could end with an error that isn't real. These objects stay now (`WrittenSetsWithLittleMemory`).
- `{[z \in {1, 2} |-> 1], <<1, 1>>}` has two members that are equal, and TLC keeps both until it sorts the set. Whoever looks into it before that and compares a third value with one of them can fail there. The code had sorted the set already: in 1.4.0 to 1.6.0 if TLC's evaluator had worked out the value of a variable, and in all versions if a next value is taken out of a set of such sets. Now it asks first whether a set loses something by that (`Questions.loses`; the cases that begin with `TwoWays`).
- Wrong in all versions: in `S \subseteq {y \in T : P}`, with an S that TLC doesn't list, the code looked for the members of S among those that pass P. TLC looks into T first, and fails if it can't compare a member of S with what is there. It also takes the members of S as they are written, and the code took them in order (`SubsetOfFilter`, `SubsetOfUnion`, `SubsetAsWritten`, `SubsetAsWrittenOther`).

**Changed in TLC's own evaluator since 1.8.0,** with and without the compiler; only the time shows it:

- A name is only looked for in a context if some context has ever had a value for it (`SymbolNode.bound`).
- A value is equal to itself without a comparison, if all of it is sorted and nothing in it can fail or be listed (`Itself`).
- The body of a definition of a module gets a chain of names of its own, which only has its arguments. TLC puts them in front of all names that there are at the place of the call. That holds if no argument is an operator, and if no constant, variable or definition has got a value in the chain, as in an instance (`Tool.scope`).

- `Quick` works the bodies of the modules' own definitions out, instead of `Tool`. When it comes to one for the first time, it looks through it once and gives each name in it a place in a small array, so nobody searches for a name later. It does everything else in TLC's order and with TLC's errors: an argument is worked out when somebody asks for it for the first time, and each name keeps a value of its own. For what it does not know, it makes TLC's chain of names and hands the expression to `Tool`. New in 1.9.0; `-Dstla.quick=false` turns it off. Since 1.11.0 it hardly makes objects:
  - The frame for a call is used again for the next one of the same depth, unless somebody still has it: an argument that nobody has asked for, or a function that is worked out later.
  - A definition with at most 16 expressions stands in the place of its call. The places where TLC reports an error and what it says stay the same, and the limit for endless recursion counts it as a call.
  - Conditions, comparisons, `t[i]`, fields, `Len`, `Head`, `Tail`, `Append` and `\o` give their results without a value in between. Names and strings are compared by their numbers: a state that comes back from the disk has objects of its own.
  - An argument that is only a name of the caller stays that name. That holds only if neither the caller nor the definition comes to anything that asks for another state (`Stirs`): inside of ENABLED, a prime has another value.
- `Once` keeps what an expression of a fairness condition is worth in a state, until the next state comes: TLC works the right side of `x' \in S` out for the next states, once more for ENABLED, and again for each step. That is only done if nothing that goes into it can be another one by then, and nobody can notice that it is not worked out again. Values change where they stand, as soon as somebody compares them, so everybody gets a copy as it was made. After an error, TLC writes down which expressions it comes to; then nothing that is kept is used. New in 1.10.0.
- Calls inside of each other take less of the stack here than in Java. An operator that calls itself without an end would go much deeper, and the work for each call can grow with the depth. So `Quick` counts what the calls would take at least in Java, and ends at twice what the stack has.

**Repaired in 1.9.0:**

- Wrong in 1.1.0 to 1.8.0: an operator that uses itself and passes on `X \cup {...}` makes a union inside of a union. The compiler asked for both parts of each one twice, so each level took twice as long, and some models never got done (`UnionInAUnion`).
- Wrong in 1.8.0: with `-debugger` and `-simulate` together, the debugger did not show the names of whoever has called a definition, because of the shorter chain above.
- With a small heap, 1.8.0 ended with "Java heap space" where TLC gets through. States and values only take the memory now that is left beside everything else, and after the compiler has stopped, nobody holds its values any more.
- Where a set loses one of two equal members when it is sorted, the code left the state to TLC since 1.7.0, also if nobody could notice it (`TwoWaysOfAConstant`).

**Repaired in 1.10.0:**

- Wrong in 1.9.0: an operator that calls itself without an end took much longer to fail than before, see above.
- With `-dump`, the text of an error could be another one of TLC's, because TLC lists a value when it writes it to the file, and the states that are made again for an error were not written. With a `VIEW`, too, nobody sorts the argument of a function in a state, and the code had it sorted (`DumpedWithAView`, `DumpedWithAViewAndFails`).

**Repaired in 1.11.0:**

- Wrong in all versions before, with the compiler: an error was missed. ENABLED makes a next state of its own, so TLC works out again there what looks at the next state, and that fails if a variable has no value yet. In `D(x) == x >= 0 /\ ENABLED (n' = x)` with `D(n')`, TLC's evaluator got the value that `x` had in the step, and the check went on (`ArgumentAgainInEnabled`, `ArgumentAgainInNext`, `ArgumentAgainInAFunction`).
- Wrong in 1.10.0: with `-coverage`, TLC's counts for a fairness condition were too low, because its values were kept. Now nothing is kept then (`CoverageOfFairness`).
- Slow in 1.9.0 and 1.10.0: an operator that uses itself and passes its set on twice, as in `R(X \cap X, k - 1)`. Each level has twice as many parts. Such an operator becomes a function of code, with a bit for each member (`SetTwiceInItself`).

**No code at the start,** since 1.11.0: with one worker, TLC's evaluator generates the first 400 states, or fewer if it has worked out about 100 expressions for each one of the specification before that (`Few`). To make code takes up to a second for a large specification, and many models are through by then. Both are counts and no times, so the same run always goes the same way. What was done until then is TLC's own, and the store takes it over. If that point comes in the middle of the initial states, code makes all of them again, and those that TLC has keep their places; if there was a warning meanwhile, TLC makes all of them, because it would be printed twice otherwise. With several workers there is code from the start: the others work meanwhile.

**Sets that TLC does not list,** since 1.11.0: TLC keeps `SUBSET S`, `S \X T`, filters of these and the like as they were written, and lists them when somebody needs that. Where nobody can tell whether it has a list, the code goes through the members itself, or has a bit for each of them (`V.Loose`).

**No code for very large specifications,** since 1.9.0: with more than 50,000 expressions, each definition counted once, TLC's evaluator does everything (`Large`). Those come from programs. tla-ts, for one, makes TLA+ from TypeScript, with an interpreter for JavaScript in it. The compiler looks through all of a specification several times before the search, and there that takes longer than it saves.

**Still open:** the text of an error can differ if an ALIAS fails for a function that TLC keeps as it was written, and if a temporal property looks for a value of another kind in a set such as `Seq({"a"})`. And with several workers and more than 32,767 steps from an initial state, a run can end with "when writing the disk" if TLC takes over a search with many waiting states from the store.

**Known differences:** its code takes memory of its own, so with a very small heap it could end where TLC does not. `tests/spec/Least.java` looks for the least heap with which a model runs. For the 25 models tried it was the same with and without the compiler up to a tenth, with 1 and with 8 workers. Of 90 random models with large values 18 needed more, mostly a few MB, at most 54 MB instead of 45. One with many states that share a large value needs 16 MB instead of 12. With less than 10 MB, TLC does everything. A variable that gets another form again and again costs time: of 156 models with large or changing values one is more than twice as slow (1.2 s instead of 0.4 s). And the search on plain numbers never takes two different states for the same one, while TLC does when their fingerprints are the same; with 10 million states the chance for that is about 1 in 370,000.

- It follows TLC's evaluator (`Tool`) method by method, in the same order. Which form the value of each variable has, it finds before the search, by running Init and Next on descriptions of values (`Infer`), and where that says nothing, it learns from the first states.
- Where so many values are possible that no form has room for them, a part of a state is the number of its value (`Shape.ANY`), from the start. A form that is learned would grow with nearly each new value, and all code would be made again each time.
- When a value has no place in its form, all rows are written again and all code is made again. So a form grows at most a few times, as in blood-tla: a number gets 8 bits, then 32; a list takes in the new values, and a sequence or a set of sets has room for twice as many; the second time, they become the number of the value. All parts of the same form grow together (`Shape.widen`). A guess gets twice the room from the start if a state takes no more words then (`Infer.forms`).
- The code of an action either ends or asks. If it asks, nothing that it did counts, and TLC's evaluator does this action for this state. That happens where TLC would report an error, and for everything that the compiler does not know. So errors, warnings and traces are always TLC's own.
- Without temporal properties, symmetry, a view, or a dump of the states, the fingerprint is made from the numbers of the code (`Print`, eight bytes at a time), and the state itself only if it is new. `Worker` has two more methods for that; all other counting, checking and queueing is TLC's.
- Constraints, invariants and implied actions are compiled too, once for each form that a next state can have, after 50 such states. The code only says "holds", "does not hold" or that it asks. Where an invariant or an implied action is not certain to hold, TLC looks at the state itself, so a violation is always TLC's own.
- A worker writes machine code only between two states. While it holds one, the others go on and may reach what lies behind that state on longer ways. That is so in TLC too, and it matters for `TLCGet("level")`: see `README.md`.
- Mostly, also with temporal properties, symmetry and a view, the search does not make states at all (`Store`, see below).
- `-Dstla.compile.machine=2` runs an interpreter for the same code beside it, makes every state and fingerprint in TLC's way too, and stops if anything differs. How it is tested: `tests/README.md`.

### The search on plain numbers

TLC's queue, its set of fingerprints and its trace file stand still while `Store` searches, in the same order: first in, first out. With several workers, the first one has the store, TLC's other workers stand still, and threads of the store help it (`Crew`, see below).

- A state is a row of 64-bit words. Each part of its value has a place in the row with as many bits as it needs (`Pack`). A value that has no place gives all rows a wider layout, and one of another form gives them new forms. Rows are never dropped, but those of states that are done can lose what is not compared, see below. A set has one bit for each value that can be in it. A set of sets that can have too many different members has their number and up to 16 places, one word of bits for each member, in TLC's order and with zeros behind the last one (`Shape.SETS`), so equal sets have equal rows.
- Whether a state is known is decided by its whole row, not by a fingerprint. So here two states can never be taken for the same one, as long as the memory is enough (see below). TLC's fingerprints are only made when TLC gets the states. A row of one word stands in the hash table itself, any other one has 32 bits of its hash and its number there. Names have small numbers of their own (`Kept`), so that rows are short; where TLC compares names, its own numbers count.
- A value that is a number of `Terms` can be written in several ways, such as `{}` and `1..0`. TLC shows that in a trace, so the row says it, too: 32 bits for each such value. These bits are only there from the first state on in which a value is not written like the first one that is equal to it (`Pack`).
- With SYMMETRY or a VIEW, only a part of the row says which state it is (`Keys`). If the view is some variables, and constant values beside them, these variables stand in front and only they are compared. Up to symmetry, the words that a permutation can change are in the row twice: the smallest ones that the permutations make of them, in front, and those of the state itself (`Images`). TLC compares the values and takes another image as the smallest one, but that makes no difference, as in blood-tla: the permutations are a group, so two states have either all images in common or none. A table knows the smallest words for nearly all states, a few words at a time, and machine code looks them up for all next states between making them and looking for them (`Lowest`). With both, only the smallest words of the view are in front, and those of the other variables say nothing but which permutations are left. For other views, and for maps that are no permutations, the key is the number of the value that TLC takes the fingerprint of.
- One piece of code makes all next states of a state, in TLC's order, with row and hash (`Whole`). It keeps values in processor registers (`Mach`). The next states of up to 64 states ahead are made at once and their places in the table are read together, because most of the time goes into waiting for memory. They are looked at one after the other, so the order does not change.
- The search itself is machine code, too (`Loop`, written with `Asm`): it makes the next states, looks them up, tests the new ones and enters them, up to 2,048 states at a time, so that whoever stops the thread does not wait long. It comes back where something else has to happen, and then nothing of the next state at that place has happened yet. Whatever ends such a batch, also an error, `Store.go` takes over what it has done: its new states are in the table, so they have to be in the rows, too, or nobody would ever go on from them. With temporal properties, and for the comparisons of `machine=2`, `Store.one` does the same in Java.
- The invariants are taken apart into conditions that all have to hold (`Compiler.hold`), and each of them knows which words of the state it reads. A step leaves most of a state as it was, and that state has passed the same conditions. So the code only looks at those that read something that the step has changed (`Store.mask`). That is right because nobody goes on from a state in which an invariant does not hold. With `-continue` TLC does, and after `-recover` nobody has looked at the states that were there, so then every condition is looked at each time. Constraints and implied actions are always looked at.
- Where an action asks, or a constraint, invariant or implied action is not certain, TLC's `Worker` gets the state from the queue as always and does what is left of it: `overlay/tlc2/tool/Worker.java` is TLC's file with a few marked lines, as is `overlay/tlc2/value/impl/SetPredValue.java`. What it finds goes back to the store.
- With several workers (`Crew`), all of them search in the same rows and the same table. The states that wait are pieces of at most 64 rows in one list. A worker takes some, makes and looks up their next states with the same code (`Loop`, with an instruction that swaps and compares where it enters a state), and puts pieces with the new ones at the end. That goes on until nothing is left, the table is full, TLC has to do something, or somebody wants the workers to stop. Then the store goes on alone, and begins again as soon as that makes sense. With one worker, a piece of code moves everything into the larger table (`Grow`). With several, the table grows by the work of all: a state stands at its place or behind it, so each of them can fill a part of the new table without looking at the others. How many workers take part depends on how much waits, and if they are not faster than one, the store works alone for a while.
- The states and the values of `Terms` share about 5/8 of the heap (`Share`). When there is no more room, three things happen, one after the other:
  1. Nobody goes on from a state that is done, so its row only needs the words that are compared. With a VIEW or SYMMETRY the others are often more than half of it. The pieces with such rows are written again without them (`Store.slim`), and the code looks into these at another distance (`Loop.known`). States are still compared as a whole.
  2. The array with the values grows in smaller steps, and may take more of the heap for the moment in which it is copied (`Terms.room`, `Share.swap`).
  3. The store hands everything over, and there is a new one with rows for the states that wait, and only the fingerprints of all others (`Run.again`, `Store.old`). Most of the memory was for states that are done and for values that only stood in those. From then on two states with the same fingerprint count as one, as in TLC, which would go on in the same way without the store; so TLC's estimate of how likely that is comes back at the end. That can happen many times in a run. If the new store would hardly have room, or if the last one has only done a few states, TLC goes on alone. With temporal properties it always does.
- Whoever needs TLC's own files gets them: before a trace is printed, before a checkpoint, when the memory is not enough, and at the level at which TLC's queue on disk gives up, the store hands everything over, with the same records at the same places in the files. Then TLC goes on, as if there had never been a store.

### Temporal properties

For temporal properties and fairness TLC keeps a behavior graph on the disk: each state with its next states, and what the predicates in the formulas say about the state and about each step. When it checks, it goes through these files once for each way in which a behavior could be a counterexample. In many models this takes most of the time.

- `Live` keeps the same graph, as numbers and bits in memory (`Records`): one list of steps for each state, with what the predicates say beside each of them. That is for one worker: with several, the others wait until the store has all states, or TLC has the graph. It does not matter who has the states: either TLC, which then evaluates the predicates as always, or the store. There, the predicates are code on rows, too (`Tests`), also `ENABLED`.
- TLC checks several formulas side by side, one for each way in which the properties could be wrong, and they share most of their predicates. TLC evaluates them again for each formula and each step, `Live` once for each state or step, if nobody can notice that.
- With a view or symmetry, TLC takes the first state that it finds for all that are alike. What the predicates say about a step still depends on the state that TLC has at hand. So the graph has nodes and steps of its own there, made in the same order as TLC makes them (`Alike`).
- Mostly, nobody asks what the predicates say about a step: only for the steps inside of a component of the graph, when TLC checks. So they are worked out then, many at once, by machine code (`Steps`), where no predicate can fail (`Sure`). `<<Next>>_vars` is not evaluated at all: each step to another state is one. In one model with 10 million steps and fairness for nine actions, that takes 1.3 seconds instead of 12.8.
- The machine code of the search writes the steps down itself, else with what the predicates say about them (`Loop`, `Graph`). Where that is not possible, each state goes into the graph one by one, after the search has found its next states.
- At the moments when TLC checks, `Loops` finds the components of the graph of the states, once for all orders of solution, and says for which of them none can be a counterexample. For the others, `Cycle` looks for one that is, with all pairs of a state and a node of the tableau. If there is none, that was all, and TLC's messages come with the same numbers.
- If there is one, TLC's own graph gets all nodes and edges, in the order in which TLC would have written them. Then TLC checks, and finds and prints the same counterexample as ever. The same happens before a checkpoint, when the memory is not enough (a quarter of the heap), and where TLC ends the search because a behavior has reached a point from which on nothing matters any more.
- With the store, TLC has not evaluated anything until it gets the graph, and it may evaluate something again afterwards. So the store only takes models in which nobody can notice how often something is evaluated: nothing in the next-state relation, the constraints and the formulas prints, stores, draws by chance, or asks for the time or the level (`Pure`).
- While TLC checks in the middle of the search, the worker waits between two states, and the store keeps them.

## Threads

Each Java thread is a thread of the system, or a worker of the page in a browser. What differs is in `runtime/native/` and `web/runtime/`. Monitors, `wait` and `notify` live in the word before each object and in 64 wait queues (`runtime/thread.blood`). Loops that wait for other threads ask the collector now and then whether it wants them to stop.

## Classes of users

- Classes that a program loads while it runs get numbers above those of all translated classes. Their objects lie on the same heap, and their `Class` object says how long they are and where they have references.
- An interpreter for bytecode runs their methods (`jdk/java/lang/Interpreter.java`, written in Java and translated like the rest). It calls translated methods by the numbers that reflection uses, for which `gen/reflect.blood` lists all public members. How to call them is in `gen/members1.blood` to `gen/members4.blood`.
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

### The profile

`stla.profdata` was made from the sources of version 1.11.0. So Clang has no counts for what is newer or has changed since, nor for what none of the runs needed. Of the 71 files of the compiler for specifications (`spec/stla/spec`), all but `Function`, `Pure`, `Sieve` and `Table` occur in it. 412 of the runs had four workers and that compiler together, and 511 had code from the first state on (`-Dstla.compile.first=0`): most of these models are through before there would be code. What is missing can only make the program slower, never wrong. `llvm-profdata show --all-functions stla.profdata` lists what is in it.

For a new one, build with `--pgo generate=DIR`, run models, and put the files in DIR together with `llvm-profdata merge --sparse`. The counts are only written when a program ends with `exit`, and this one ends with `_exit`: then they are missing, and nothing says so. For these runs `exit` has to stand in `runtime/native/os.blood` in its place, and in the list of symbols in `package.blood`.
