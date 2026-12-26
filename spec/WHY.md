# Why the compiler may answer

`Compiler` turns actions, constraints and invariants into code. TLC does the same work with `Tool`. This list goes through every operation of `Compiler` and says for each

- what TLC does, in which order, and where it stops with an error,
- what else a user could notice (texts, warnings, new names, values that change their form),
- why the code gives the same answer, or that it **asks**. "Asks" means that TLC does the whole action itself, so nothing can differ.

The rule behind the list: an operation is only compiled if there is a written reason. "No reason found" means that it asks.

The numbers of mistakes (M1 to M20) are explained at the end. The list belongs to the sources of 24 December 2026, 19:45 (`Compiler.java`, 76,406 bytes).

## 1. What an evaluation can change or print, apart from its result

| What | Who does it in TLC | What the code does |
|---|---|---|
| The table of strings. The order of strings is the order in which they were made. | `\o`, `Tail`, `SubSeq` on strings, `ToString`, `TLCModelValue`, `Json` | Asks for strings there, also when all is known ahead of time (`QuietTool.makes`). M6 |
| Sorting in place: sets, the fields of records, the domains of functions | every comparison, fingerprint and `deepNormalize` | Only sorted values may be used, see section 2. M14, M16 |
| Fields that are filled later: `cupSet`, `realSet`, `capSet`, `diffSet`, `fcnRcd`, ... | `equals`, `compareTo`, `size`, `fingerPrint` | Values with such fields are never used as they are, see section 2. M15, M17 |
| Functions that stay without their values (`KeepLazy`) | `f[x]`, where `f` is made in this place or by a `LET` or an argument | The compiler follows the flag (`keep`, `outer`, `Lazy.kept`), and asks when such a function gets into a state. M11 |
| Registers, random numbers, level, time, configuration | `TLCGet`, `TLCSet`, `RandomElement`, `JavaTime`, ... | Asks: `method` lets only named methods through. |
| Warnings, exactly four: `EXCEPT` outside of the domain; a wrong kind of field for a tuple; the same for a record; `UNCHANGED` of a changed variable | | Asks in all four. |
| Printing | `Print`, `PrintT`, `Assert` | Asks. `Assert(TRUE, ...)` prints nothing and is answered. |
| Place in the trace file, worker, predecessor, action | nothing in the evaluator; `Trace` of `TLCExt` reads the place | The store keeps the place 0 until the record is written. M9 |

**Shared values.** Two actions of one state can only share values, never something that is worked out later. TLC splits `A(e)` into several actions only if `e` has level 0, and then it works out `e` once at the start. `\E` in front of a disjunction is split only if its bounds are constant. The definitions of a `LET` are in no context. A lazy value gets into the context of several actions only through a specification with a parameter, and those are made without a cache. So the rule for values in section 2 is enough. (`Compiler.shared` looks for such a lazy value and never finds one.)

## 2. Which values of TLC may be used

A value that TLC already has (a constant, an argument, a member of a set) is `V.Known` only if **every part of it is listed and sorted** (`Compiler.plain`): numbers, booleans, strings, model values and intervals; and tuples, records, functions and listed sets of such values, with their domains.

Everything else is `V.Other`: `SUBSET S`, `[S -> T]`, `UNION`, `\cup` of unlisted sets, functions without a list, records whose fields are not sorted yet, `Nat`, `STRING`, ... For these the code answers only two questions:

- `x \in S`, for `Nat`, `Int`, `STRING`, `SUBSET S`, `[S -> T]`, `[a : S]` and `S \X T`: this fills nothing in TLC, and its result does not depend on what is filled.
- the members, for `\E`, `\A` and `x' \in S`: from a **new** object with the same parts (`fresh`), so TLC's object stays as it is. For `x' \in S` the list also has to be strictly increasing. Then it makes no difference whether TLC has listed the set before.

The evaluator that works out constants ahead of time (`QuietTool`) stops at any value that is not listed and sorted, and at anything that prints or makes a new string.

There is no compiler at all

- with typed model values (`T_a`): what TLC compares, and so whether it fails, depends on whether a set is sorted already. M14
- with `-maxSetSize` below 64, because TLC would refuse sets that the code makes. M3
- with `-coverage`, `-simulate`, `-dfid` and `-dump dot,constrained`, because there TLC counts or prints the single steps.
- with constraints, if the code does not make the fingerprints (`VIEW`, `SYMMETRY`, `-dump`, and temporal properties outside of the store). M7
- with less than 10 MB of heap, or with so many actions that their code would need a large part of the heap. Without a store, that is for each of several workers. M5, M19

`-terse` needs no rule of its own: it changes only the texts of functions that were kept without their values and of unlisted sets, and both ask.

## 3. Actions

TLC keeps the rest of a conjunction in a list and goes on with it when a part is done. The compiler has the same list (`Rest`), and was compared with `getNextStates*` and `processUnchanged*` line by line.

| Form | TLC | The code |
|---|---|---|
| `A /\ B`, lists | `A` first, the others wait and are done from the front | Same. |
| `A \/ B`, lists | each part with all that waits, in order; an error in `B` comes after the states of `A` | Same. If one part asks, the whole action asks, so no state is made twice. |
| all variables have a value, and warnings are on | the rest is a plain formula: `A \/ B` gives one state, not two | Same, also with `-nowarning`. |
| `\E x \in S : A` | all bounds first, left to right; first name fastest; sorted | Same. |
| `\A x \in S : A` | first binding first, then the others from the last to the second; an expression takes them one after the other | Same, also this order, also where only the truth of a condition counts. The set has to be known. M25 |
| `IF`, `CASE`, `=>` | only the part that is chosen; not a boolean, or a `CASE` without a true part: error | Same, or asks. |
| `x' = e` | works out `e` also if `x'` has a value, then compares | Same. |
| `x' \in S` | the members of `S` as they come. A listed set is sorted first. | Listed sets and intervals: same. Others: see section 2. M17 |
| `x' \subseteq S` | the subsets in the order of `SUBSET S`, by size | Same. `S` has to be known and listed, below 2^20 members. |
| `UNCHANGED e` | a variable, a tuple from left to right, a definition, an argument; else compares both values | Same. A changed variable is a warning: asks. |
| `<<A>>_e`, `[A]_e` | `e` is compared right after `A`; `[A]_e` is `A`, then `UNCHANGED e` | Same. |
| definitions and arguments with primes | worked out again for each use | Same. |
| `LET`, labels, `INSTANCE` with substitutions | no effect of their own | Same. |
| `f[x]` as an action | with an action in the body: only the value for `x` | Asks if there is an action in it. |
| `ENABLED` | | See section 10. |
| recursive operators | the body, as for any other definition | Same, for some rounds; what goes further asks. A condition without a second way and without `\A` is taken as an expression. M25 |
| `\cdot`, theorem names | | Ask. |
| the end | all variables need a value | A variable without one asks. So does a state with an unlisted value (M12), or one with a char above U+00FF in a string (M8). |

TLC looks at the constraints before the fingerprint, and the fingerprint sorts the values. So a constraint that asks has to see TLC's own state, not one that was made from words, and the next states of one action can share values. `Store.tell` and `Run.clear` therefore decide the constraints for **all** next states of an action before the first one counts. If one of them asks, or if one is outside and its invariants or implied actions are not certain, TLC does the whole action. M7, M18

## 4. Comparing: `=`, `#`

Left side first, then the right one, then `left.equals(right)`.

- Numbers, strings, booleans, model values: compared. A model value against anything else is `FALSE`, never an error, but TLC lists an interval for that, so one with 2^20 or more members asks. Other mixtures fail in TLC: ask.
- Two intervals: TLC counts the members in 32 bits and fails above 2^31-1: asks there. Else the bounds; two empty ones are equal. M2
- Listed sets, or an interval against a listed set: TLC sorts both, compares the number of members, then the members in order, and stops at the first difference. It can't fail if all members can be compared with each other. The code needs that for all pairs (`Shape.join`, at most 63 members in all), else it asks. That is stronger than TLC needs, so the order makes no difference.
- Tuples, records, functions: the number of values, the whole domain, then the values from the first on, up to the first difference. An error behind it does not come. Same (`lazily`). Another number of values is `FALSE` for all kinds, so `[a |-> 1] = <<1, 2>>` is no error. The same number with other kinds in the domain fails: asks. A record against a function: asks.
- Sequences: the lengths, then the elements up to the length. Same.
- Both sides known: TLC's own method, ahead of time. That is safe because such values are listed and sorted.

## 5. Sets

- `x \in S`: `x` first, then `S`.
  - Interval: the bounds. A model value is `FALSE`. Anything is `FALSE` in an empty interval. Else not a number: asks.
  - Listed set: TLC compares `x` with some members or with all up to the hit, depending on whether the set is sorted. The code asks if `x` does not fit to one of them, so the order makes no difference. An empty set is `FALSE`.
  - `SUBSET S`: the members of `x` in order, up to the first that is not in `S`. `[S -> T]`: the domain, then the values in order. `[a : S, b : T]`: number of fields, then name, value, name, value. `S \X T`: number, then in order. `Seq(S)`: in order. Same, also when the parts depend on the state: they are worked out before, from left to right, even if they are not needed.
  - `x` is of another kind than these sets have: asks.
- `S \subseteq T`: the members of `S` in order, up to the first that is not in `T`. Same.
- `\cup`, `\cap`, `\`: two listed sets or intervals give a listed set. All members have to fit, else it asks. `{} \cup S` is `S` itself in TLC, so an interval stays one: asks in that case. With an unlisted set TLC keeps the operation: asks.
- `{a, b}`: left to right; sorted. The members have to be known, or booleans, or numbers from -1 to 14, or tuples and records of such; else it asks when the state comes.
- `{x \in S : P}`: `P` for every member. `S` has to be listed; else TLC keeps the filter as it is: asks.
- `{e : x \in S}`: answered if `e` is known for every member.
- `UNION S`: only if all is known. `SUBSET S`, `[S -> T]`, `[a : S]`, `S \X T`: the parts are worked out and nothing else. They may be used for `\in`, but not as the value of a variable. M12
- `Cardinality(S)`: a listed set or an interval; above 2^31-1 members it fails: asks. On an unlisted set it also fills it: asks. M17
- `IsFiniteSet` is never answered: for a function that was kept without its values it fails. M11

## 6. Quantifiers, `CHOOSE`, booleans

- `\E`, `\A`: all bounds first; an unlisted bound fails even if another one is empty. Sorted order, first name fastest. It ends with the first member that decides, so no error behind it. Same. More than 5000 bindings, or 2000 members of one set: asks.
- `CHOOSE x \in S : P`: sorted order, the first member with `P`. An error in `P` before it comes. No member: asks. More than 64 members: asks, unless all is known.
- `/\`, `\/`, `=>`, `IF`, `CASE`: left to right, only what is needed. `<=>` and `~` work out all. Not a boolean: asks. If the left side is a constant that decides, TLC does not look at the right one either.

## 7. Functions, records, tuples, sequences

- `[x \in S |-> e]`: `S` first, then `e` for each member in order. An error in any of them comes at once, except where the function is only applied: there TLC works out what is asked for. The code works out all, so there it only asks more often. `S` not listed, empty, or with more than 200 members: asks. Several names: the domain is the sorted set of tuples. Recursive functions: ask.
- `f[x]`: `f`, then `x`. Outside of the domain, or another kind than the domain has: asks, so the text of the error is TLC's own.
- `[f EXCEPT ![p] = e]`: `f`, then for each part `p` from left to right, the old value, `e` with `@`, and then the new function, which the next part sees. Same. Outside of the domain TLC only warns: asks.
- `[a |-> x, b |-> y]`: the values in the order in which they are written, then sorted by name. A name twice: asks.
- `DOMAIN f`: an interval for tuples and sequences, a set of names for records, else the domain itself. Same kinds.
- `Len`, `Head`, `Tail`, `Append`, `\o`, `SubSeq`: all arguments first. Only tuples and sequences up to 16 places; strings, and functions with the domain `1..n`, ask. `Head` and `Tail` of `<<>>`: ask. `SubSeq(s, m, n)` with `m > n` is `<<>>` before the places are looked at; else a place outside asks. `SelectSeq`, `SortSeq`: ask, unless all is known.

## 8. Numbers and the other modules

- `+`, `-`, `*`, `-x`: worked out with 64 bits; a result outside of 32 bits is an error in TLC: asks.
- `\div`, `%`: only with a known divisor above 0. Rounding down, and a remainder from 0 on, as in TLC. Else it asks.
- `^`: only if all is known, by TLC's own method.
- `<`, `<=`, `>`, `>=`, `m..n`: two numbers, else it asks. `m..n` makes no error by itself.
- `Assert(v, out)`: both are worked out first. If `v` is not `TRUE` it asks.
- `a :> b`, `f @@ g`: only if all is known, by TLC's own method.
- All other Java methods, also those of a user: ask.

## 9. Constraints, invariants, implied actions, and the store

- Order in `Store.one` and in `Worker.addElement`: constraints, action constraints, seen before, invariants, implied actions, into the queue. A state outside of the constraints counts as generated, and its invariants and implied actions are looked at again each time.
- The code only says "all of them hold". If one does not, or asks, TLC does it, so the error, the trace and the counts at that moment are TLC's.
- The store compares whole rows, TLC compares 64 bits. Two different states with the same fingerprint are one state for TLC and two for the store. With 10 million states the chance for that is about 1 in 370,000. This is the only known difference that stays.
- TLC takes the low 8 bits of each char for the fingerprint, so `"a"` and `"š"` are one string there. Such strings have no place in a row, and none in a register (`Compiler.str`): the code asks when one comes out of an `IF`. Only comparisons take them, because there TLC takes all of the characters. M8
- When the store gives up (memory, a form that has no place, a checkpoint, the end of the time), TLC gets the fingerprints, the records of the trace file at the same places, and the open states in the same order. M4, M10, M20
- **Several workers.** The first one has the store, and the others stand still in TLC's queue, as if somebody had stopped it (`StateQueue.stopOthers`). TLC can have such a run, too: workers that are slow enough get no state. So the counts, the verdict, the prints and the trace are those of a run that TLC can have. Until the code is ready all of them work, and the states that they have done go into the store (`Run.together`). Whoever wants to stop the workers, for a checkpoint or for temporal properties, only has to wait for the first one meanwhile (`Store.Queue.suspendAll`). With temporal properties the first one begins alone, because `Live` knows the states by the order of one worker; as soon as the others go on, TLC has the graph (`Live.release`). Without a store, each worker has code of its own. M21, M22

### Which states are the same with SYMMETRY or VIEW

| | TLC | The store |
|---|---|---|
| A state with SYMMETRY | the fingerprint of the smallest state that the permutations make of it, by the order of values, one variable after the other | the smallest words that they make of its row. The permutations have to be a group (`Keys.few` tries all products), and none makes the same of two values. Then two states have the same images or none in common, and any way to choose one of them says the same, as in blood-tla (`docs/engine.md` there, section 15). |
| Values that TLC can't compare | it fails when it comes to compare two of them. It only compares images of the same state, up to the first difference | Values of one form can always be compared. For values that are only numbers, all that came to one place have to fit together (`Mould`, as in blood-tla), or at least those of this state; else TLC does the state. |
| The forms of the values | | Lists, and functions over them, have room for all that the permutations make of their values (`Keys.close`); else the value becomes a number. So an image always has a place. |
| A VIEW without SYMMETRY | the fingerprint of its value | If it is some variables in tuples, two values are equal exactly if these variables are. For anything else the value gets a number. |
| A state that is found again | the first one stays. TLC looks at the constraints of each next state before it looks for its fingerprint | Same. The constraints can hold for one state and not for another one with the same key, so with a key the code always looks at them (`Store.one`), also if the state is known. |
| Fingerprints, when TLC gets the states | of the smallest state in its own order | `Images.smallest` looks for that one again, in TLC's order. |

## 10. Temporal properties

TLC keeps a behavior graph (`LiveCheck.addNextState`, `DiskGraph`, `TableauDiskGraph`) and looks for counterexamples in it (`LiveWorker`). `Live` and `Cycle` do the same with numbers, as long as there is none.

| What | TLC | Here |
|---|---|---|
| Which state is it | its fingerprint | Its place in the order in which TLC finds the states. One worker takes them from the queue in the same order, so the state with number `n` is done after `n` others. If one comes out of turn, TLC goes on alone. |
| Initial states | one that is new goes into the queue; then each order of solution looks with which of the first nodes of its tableau it is consistent, or fails, and then the search ends at this state | If code makes them (`Start`), the tests look at the rows of all of them before the store takes one (`Tests.first`). If a test fails, or if there is no store, nothing has happened yet and TLC makes them itself, so it ends at the same one. TLC's own graph gets these nodes when it is needed. |
| Next states of a state | all inside of the constraints, in a `SetOfStates`, and at last the state itself | Their numbers, each once, in the order in which they are found. |
| Order of the edges. It decides which counterexample TLC finds. | the order of the places in that set: the fingerprint modulo its size. It begins with 16 times `multiplier`, and grows to 2n + 1 places when it is half full, whatever comes next. `multiplier` is one higher after a state whose set has grown. | The same table with numbers (`Live.order`). A state that comes twice can only make the set grow earlier, not in another way, because the state itself comes after it in any case. |
| What the predicates say | for each order of solution: the tests of steps for each next state, the tests of the state, then each node of the tableau for each next state. The graph changes after that. An error comes for each order of solution when it has its turn. | If TLC has the states, it does that. If nobody can notice (`Pure`), each part of a predicate is only evaluated the first time for a state or a step; a second time it would say the same, and an error comes the first time. Parts are the same if TLC says so (`LiveExprNode.equals`: the same place in the formula). If it fails, TLC's graph gets the state for the orders of solution in front, as in TLC. In the store the code does it; where it asks, TLC's evaluator does it in this order; if that fails, TLC does the whole state again and fails in its own way. |
| A state gets a node of the tableau after it was done | its next states are made and evaluated again: first the step to itself, then the others in the order of the actions | The edges are known already. So with a tableau something is evaluated less often than in TLC. That is only done if nobody can notice (`Pure`). |
| A view or symmetry: states that are alike count as the same one | the first one that it finds stands for all. But when it evaluates a predicate, it takes the state that it has at hand: for a step the next state as it was made, and for a state that gets a node later the one through which it got it. So what holds for a step can depend on the way to it. Two next states that are alike are both in its set. | `Alike` makes the nodes and steps as TLC makes them, one by one, each with what is said about exactly this state. The store keeps the next states of the present state as they were found (`Kin`); two of them are the same one if all their words are, not only the key. If a state that is only like one of the known ones leads to a state that the search does not know, which a view or steps that are not symmetric make possible, TLC goes on alone. |
| TLC ends the search | when a state that is done gets a node, and a node from which on everything is allowed can come next and is consistent with the same state; only for formulas without fairness and the like (`hasEmptyPEM`) | `Live.reach` keeps the nodes of each state for these formulas. In this case TLC gets all states before this one, and does it itself. |
| The next states of a state are not complete, because something is violated or fails | with a tableau, it may work them out again when it puts the state into the graph, and find also those behind the error, or the same error | Such a state is up to TLC (`Live.failed`). |
| Counterexample | a component of the graph without the edges that a `<>[]` forbids; more than one node, or a step to itself; each `[]<>` holds somewhere in it; each promise is kept somewhere in it | The same question. A component without some edges lies inside of one with all edges. So all components are found once, and only those that can still satisfy a model are divided further. States that are not done are not in the graph, in TLC neither. |
| `N total distinct states` | the sum over the orders of solution: all states that are done, with a tableau also those that have got a node | The same (`Live.size`). |
| When it checks | at the end, and every minute if a graph has more than a tenth new nodes, see `-lncheck` | TLC's own `doPeriodicWork`. `Live.doLiveCheck` only knows bounds while the worker goes on, so it may stop the worker once more than TLC does; then `check` decides with the exact number. |

`Live` is not used outside of the store with several workers, with `-dump`, with `-coverage` (TLC counts there how often something is evaluated), with `-dfid`, or with more than 64 nodes or promises in a tableau.

**`ENABLED`** (`Compiler.can`) was compared with `enabled`, `enabledAppl` and `enabledUnchanged` line by line. They are like those for next states (section 3), with these differences:

| Form | TLC | The code |
|---|---|---|
| `A \/ B`, `\E x \in S : A`, `x' \in S` | the first way that leads to a next state ends it, so an error behind it never comes | Same: what stands behind is only worked out if there was none. |
| a variable that gets no value | no error: `ENABLED` is true as soon as all parts are done | Same. If its value is asked for: asks. |
| `<<A>>_v`, `WF_v(A)`, `SF_v(A)` | `A`, then the rest, then `v` in the state and in the next state; the same value: this is no way | Same. Fairness with `[A]_v` and `v`: always true, without evaluating anything. |
| `UNCHANGED e` | a variable: its value, or a warning if it has another one already; a tuple: the first part, then from the last one to the second; else both values | Same. Where there would be a warning, it asks. |
| variables of an instance | `x'` is the variable `x` of the instance itself, by its name, and not what the instance puts in its place | Same (`Scope.near`), up to 8 such variables. |
| `ENABLED` inside of `ENABLED`, functions with actions in them, recursive operators | | Ask. |

## 11. Evidence

- **Matrix.** 677 modules with about 2 million actions: every operator with all pairs of 107 (and in a second set 109) kinds of values, and 53 forms of actions, on 3 states each, beside TLC's evaluator. 646,078 answers of the code are the same as TLC's: number and order of the next states, their texts, the classes of the values, new names, prints and errors. 5,386,559 times the code asked. This ran with the classes in Java, on the sources of 18:47; since then only the limit of 2^20 members for intervals was added. For each answer the fingerprint, the row, and the value read back from the row were compared, too. In 58 places the code answers with an interval that is too long for TLC; TLC's error comes when the state is stored, at the same place.
- **Machine code against the interpreter** for the same actions: 5,845,455 runs, no difference.
- **Values that are filled later**: 60 values, each new and after its fingerprint, 22,173 observations.
- **Several workers.** 1,591 models with 4 workers. If the first one does the first states alone (`-Dstla.compile.alone`), every line is the one of TLC with one worker. If all of them work, the verdict and the counts are the same, but for models where TLC itself has other counts from run to run (a view or symmetry, sets that are listed late); in 1,020 of them TLC worked out the next states of all states once more at the end, and found as many as were counted, all of them there (`-Dstla.compile.proof`). `tests/spec/Stopped.java` stops all workers again and again at any time, writes checkpoints and takes everything from the store: nobody works while all are stopped, and nothing is lost.
- **Whole runs** against Java's TLC, everything that is printed, since the rules of section 2 exist: about 34,000 random models, half of them with the built program; 729 models that aim at single rules; the 434 test models of TLC that run by themselves; and 147 models of tlaplus/Examples.

What the matrix does not cover: values that are nested deeper than three levels, sets with more than 63 members except a few, and more than three operators inside of each other. Only the random models do that.

## 12. The mistakes behind the rules

| | What was wrong | Rule |
|---|---|---|
| M1 | A function over an empty interval | It asks. |
| M2 | Intervals above 2^31-1 members | Section 4 |
| M3 | `-maxSetSize` below 64 | Section 2 |
| M4 | The time limit lost the last file of the queue | TLC's queue ends last. |
| M5 | Out of memory while code was made | Limits for the code from the heap |
| M6 | Strings made ahead of time | Section 1 |
| M7 | Constraints saw sorted values | Section 3 |
| M8 | Chars above U+00FF | Section 9 |
| M9 | A state without a place in the trace file | Section 1 |
| M10 | Out of memory while the store took over: states were lost | All is counted before the first state leaves TLC's queue. |
| M11 | Functions that TLC keeps without their values | Section 1 |
| M12 | Unlisted sets as values of variables | Section 3 |
| M13 | Errors of TLC's classes while code was made for parts that are never reached | Whatever goes wrong there makes the code ask. |
| M14 | Both sides known, but not sorted | Section 2 |
| M15 | `fcnRcd` filled early changed the text of an error | Section 2 |
| M16 | Unsorted records in the domain of a constant | Section 2 |
| M17 | `\cup` and `UNION` that are not listed give members twice until somebody lists them | Section 2 |
| M18 | A late change of form in a model with a constraint | `tell` only for states that the code has done |
| M19 | The first states were kept without a limit on their size | At most 1/32 of the heap; with several workers 1/16 for all of them together |
| M20 | States that the store gave back no longer shared their values, and needed much more memory | Values made from words are taken again: `Pool` |
| M21 | Workers that waited in TLC's queue woke each other for ever, and the one that wanted to go on alone never saw all of them waiting | A signal of its own, as TLC has it for the thread that makes checkpoints |
| M22 | With several workers, one that had waited for the store in vain made code of its own, and wanted to go on alone for that, as the first one does. Then all of them waited for each other | Only the first worker ever goes on alone |
| M25 | Operators that use themselves were taken as plain expressions where they are a condition in an action. There, `\A` ends at the first member that is FALSE, so an error or a print of the last one was missing | Section 3 |
