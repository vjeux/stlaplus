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
| Constants with a part that is only sorted later: what stands in the domain of a function, as in `[b \|-> 2, a \|-> 1] :> 7`, and the S of a `Seq(S)` | the first comparison sorts it in the one object that TLC has for the constant, or for `TLCEval` of something constant; from then on `ToString`, `Print`, `Assert` and errors write it in another way | TLC does everything, in the whole specification (`Unsorted`), but for the arguments of actions: there the code waits, see "What is only sorted later" in section 2. The same with a VIEW or SYMMETRY where a text is made from a state: there TLC does not sort these parts of a state. M30, M34 |
| Fields that are filled later: `cupSet`, `realSet`, `capSet`, `diffSet`, `fcnRcd`, ... | `equals`, `compareTo`, `size`, `fingerPrint` | Values with such fields are never used as they are, see section 2. The evaluator works on copies, see "Lists that TLC keeps" there. M15, M17, M32 |
| Functions that stay without their values (`KeepLazy`) | `f[x]`, where `f` is made in this place or by a `LET` or an argument | The compiler follows the flag (`keep`, `Lazy.kept`), and asks when such a function gets into a state. A name can have been applied by somebody whom the compiler does not see: the evaluator, a function of code, or a member of a set that may not be there. Then it is not known whether TLC has a list: the code works out all values, asks if one fails, and asks where the function could get into a state. In a test (an invariant, a constraint, an implied action) no function gets out, so there it goes on. `ENABLED` and a prime do not take what TLC remembers of a name, and `ENABLED` replaces it. M11, M29 |
| Registers, random numbers, level, time, configuration | `TLCGet`, `TLCSet`, `RandomElement`, `JavaTime`, ... | Asks: `method` lets only named methods through. |
| Warnings, exactly four: `EXCEPT` outside of the domain; a wrong kind of field for a tuple; the same for a record; `UNCHANGED` of a changed variable | the first one comes twice, see below | Asks in all four. M26 |
| Printing | `Print`, `PrintT`, `Assert` | Asks. `Assert(TRUE, ...)` prints nothing and is answered. |
| Place in the trace file, worker, predecessor, action | nothing in the evaluator; `Trace` of `TLCExt` reads the place | The store keeps the place 0 until the record is written. M9 |

**The first warning comes twice.** TLC keeps the text of each warning and prints it once (`MP.printWarning`). But the very first one has a line about `-nowarning` more, so when the same warning comes again, its text is a new one, and it is printed once more, without that line. So it can be noticed how often something is evaluated, and when, although nothing in it prints. `Pure` does not know that. These rules make up for it (`Hush`):
- What the compiler evaluates at another time than TLC, or more often, never prints a warning. The evaluation ends there, and TLC does the state itself, at its own time. That holds for temporal predicates, views, and what `Start` does with initial states: it works out a set or a condition once where TLC does so again and again, but at least once. So as long as there was no warning, nothing that the code or the graph has left out would have printed one either.
- From the first warning until the same one comes again, nothing may be left out in which it could come. The warning says at which place of the specification it was. If this place is in a view, or with a tableau in an action or a constraint, TLC gets the behavior graph and goes on with it alone: it takes the fingerprints of next states once more for the graph, and makes the next states of a state again when that gets a node late. The predicates of the properties need no such rule. The graph evaluates each of them at least once where TLC does, and that ends it if one warns. If it is in an invariant, the code looks at all conditions of the invariants for each state. The two warnings about the kind of a field do not say where they were, so they count for all places.
- After that each warning is printed once, whoever evaluates how often.

**Shared values.** Two actions of one state can only share values, never something that is worked out later. TLC splits `A(e)` into several actions only if `e` has level 0, and then it works out `e` once at the start. `\E` in front of a disjunction is split only if its bounds are constant. The definitions of a `LET` are in no context. A lazy value gets into the context of several actions only through a specification with a parameter, and those are made without a cache. So the rule for values in section 2 is enough. (`Compiler.shared` looks for such a lazy value and never finds one.)

## 2. Which values of TLC may be used

A value that TLC already has (a constant, an argument, a member of a set) is `V.Known` only if **every part of it is listed and sorted** (`Compiler.plain`): numbers, booleans, strings, model values and intervals; and tuples, records, functions and listed sets of such values, with their domains.

Everything else is `V.Other`: `SUBSET S`, `[S -> T]`, `UNION`, `\cup` of unlisted sets, functions without a list, records whose fields are not sorted yet, `Nat`, `STRING`, ... For these the code answers only two questions:

- `x \in S`, for `Nat`, `Int`, `STRING`, `SUBSET S`, `[S -> T]`, `[a : S]` and `S \X T`: this fills nothing in TLC, and its result does not depend on what is filled.
- the members, for `\E`, `\A` and `x' \in S`: from a **new** object with the same parts (`fresh`), so TLC's object stays as it is. For `x' \in S` the list also has to be strictly increasing. Then it makes no difference whether TLC has listed the set before.

The evaluator that works out constants ahead of time (`QuietTool`) stops at any value that is not listed and sorted, and at anything that prints or makes a new string.

**Lists that TLC keeps.** `S \cup T`, `S \cap T`, `S \ T`, `UNION S` and `{x \in S : P}` stay as they were written if TLC does not list `S`. When somebody compares or counts such a set for the first time, TLC puts a sorted list into the same object. From then on each member comes once and in order, and a value is looked up in a filter by comparing it with the members. To notice that, three things have to come together:

1. a constant that is such a set, or that has one as a part;
2. a use that lists it: `=`, `#`, `Cardinality`, or being compared as a member of another set;
3. a later use that shows it. `x' \in S` makes a next state for each time that a member comes, so the number of generated states changes, and with it what counts or prints them. `x \in {y \in S : P}` with an `x` of another kind fails without a list, and is `FALSE` with an empty one. `ENABLED (x' \in S)`, `S \subseteq T` and `x \in UNION S` end at the first member that decides, so it depends on the order whether one that fails comes before it.

These rules make up for it:

- *TLC's own object gets its list in the same state as in TLC.* The evaluator only sees copies: one for each name of the specification (`QuietTool.own`), and one for each other value that TLC keeps, found by TLC's object, for example what `\E Q \in {R}` has put into the context of an action (`QuietTool.copy`). After each question the copies are compared with TLC's objects. If a copy has a list that TLC's object does not have yet, there is no answer and TLC does that state itself; the copy forgets its list (`Filled.forget`). A set that becomes a value of a state counts as listed, too: TLC lists it for the fingerprint, and it can be the constant itself (`Compiler.apart`).
- *The code answers `=`, `#` and `Cardinality` for such a set by bits only if nobody can notice the list:* TLC's object has it already, or the members come in order and each once without it (`Filled.still`). That also counts for `T \cup S`, because TLC gives back its object of `S` if `T` is empty. Otherwise it asks. For `\in`, `\subseteq`, quantifiers and `CHOOSE` TLC keeps no list of the set itself. But to go through `SUBSET S`, it counts the members of `S` first, and that lists `S`. So code only goes through a set of TLC's, or has bits for it, if nobody can notice that (`Filled.quiet`).
- *What TLC makes anew each time never has a list from before:* the value of an operator with arguments, of a `LET`, of a set that is written in place. The code keeps the value of a constant expression, but each question gets a new one, also for a part of it (`Questions.anew`).
- *An answer is kept for all later states, so it must be the same with a list and without one.* `Filled.member` and `Filled.subset` look at every member that TLC could meet in one order or the other. If one of them fails, TLC does the state. `ENABLED (x' \in S)` is only answered if `S` comes in the same order both ways (`Questions.steady`). Quantifiers and `CHOOSE` take the members sorted in any case.

*What a constant hides.* The parts of a value are compared with TLC's, but some things that it keeps are no parts of it: what the condition of a filter or the body of a function gets from a `LET`, an argument or a bound name (its context, and `LazyValue` in it); what an `EXCEPT` has put into a function without a list; the S of a `Seq(S)`; what is inside of the value that `TLCEval` of a constant keeps at its place in the text. TLC lists these, too, and an error can come or stay away by that. A `LAMBDA` or an operator as an argument of an action stands in the context of the action, with TLC's own evaluator: that prints, and lists what it finds in TLC's objects. In a specification with such a constant or action TLC does everything (`Unsorted.keeps`). It is no matter if everything hidden there is listed and sorted, or is the value of a name, which is compared by that name.

The S of a `Seq(S)` is no matter either if nobody can make TLC list or sort it. `x \in Seq(S)` looks for each member in S, and that changes nothing in S unless TLC has to compare with a member that is not sorted, sort what a `UNION` goes through, compare the domain of a function, or work out the condition of a filter that has something in its context (`Unsorted.stirs`, `deep`). All else that lists S is a comparison, a text or a count of the constant that has the `Seq(S)` in it, and `Shared.sequences` follows the uses of each name to see whether there is one: in the initial states as well, and in the conditions of filters and the bodies of functions that TLC keeps in other constants, because it works these out during the search. If not, S stays in TLC as it was written until the end, and whatever TLC does itself, it does with that S. `Seq(S)` is looked at in TLC's own object (`Filled.range`): S can be the value of another constant, and then it is sorted. Nobody may ask for the text of a `Seq(S)` to find out what it is, because that sorts S.

*What is only sorted later.* In `A([b |-> 1, a |-> 2])` TLC works out the record once, before the search, and keeps it in the context of the action as it was written. The first comparison, or the fingerprint of a state with it, sorts it in that one object, and texts and errors show it in another way from then on. The code has a sorted record of its own, and if the code did that comparison, TLC's record would stay as it was. So the code waits (`Compiler.waits`): wherever it uses such an argument it asks whether TLC's object is sorted by now, and as long as it is not, TLC does the action itself. **Nobody can notice when the code takes over:**

- Before that, the actions that use the argument are TLC's, with TLC's own object. So it gets sorted in the same state as in TLC, or never.
- After that, both are sorted, and nothing in TLC takes that back. To the code it is a constant like any other.
- An action that does not use the argument can't tell the two apart, and one that prints or makes a text asks anyway.
- The test comes before anything else is done with the argument, also in a question to the evaluator, which has a copy, too, and before the argument goes into a function of the code: such a function can have been made for another argument with an equal value, one that TLC has sorted. So no state is made twice, and nothing is printed twice.
- With several workers it depends on the timing which one sorts the object while others look at it, and the code changes the timing. So there TLC does everything (`Unsorted.acts`).

*Where TLC keeps such an object, and who sees to it here:*

| It stays in | Example | What the code does |
|---|---|---|
| a constant or a definition without arguments | `R` | a copy by its name (`QuietTool.own`) |
| a part of a constant; what `CHOOSE` or `\E q \in {R}` finds | `P[1]`, `P.a` | the copy of the whole constant, or one by TLC's object (`QuietTool.copy`) |
| the context of an action | `\E Q \in {R} : A(Q)` | a copy by TLC's object; what only has to be sorted: the code waits until TLC has done it (`Compiler.waits`) |
| the context of a filter or a function; an `EXCEPT` on a function without a list | `LET q == R IN {x \in T : P(x, q)}` | TLC does everything (`Unsorted.keeps`) |
| the S of a `Seq(S)` | `Seq(R)`, `[a : Seq({3, 1})]` | the S of TLC's own object is looked at. If it is not listed or sorted, and somebody can make TLC do that, TLC does everything (`Unsorted.noticed`) |
| an operator or a `LAMBDA` as an argument of an action | `A(LAMBDA x : x \in R)` | TLC does everything |
| `TLCEval` of a constant, at its place in the text | `TLCEval(<<R>>)` | TLC does everything if something is inside of the value that can be listed (`Unsorted.open`) |
| `TLCCache`, a register, a counter | `TLCGet(1)` | asks: `method` lets only named methods through |
| a state | `s' = {n} \cup R` | only what is listed gets into a register; else the state is TLC's, section 3 |
| nowhere: an operator with arguments, a `LET`, a set written in place | `F(0)` | a new object for each question (`Questions.anew`) |

*What makes TLC list one, or look into it:*

| Use | TLC | The code |
|---|---|---|
| `=`, `#`, being compared as a member, `Cardinality`, the fingerprint, `permute` | lists it | bits only if nobody can notice the list (`Filled.still`), else a question |
| the same for `SUBSET S`, `[S -> T]`, `[a : S]`, `S \X T` | does it to `S` and `T` | the same, for the parts |
| to go through `SUBSET S`: `x' \in`, quantifiers, `\subseteq`, the left side of `\` and `\cap` | counts the members of `S`, and so lists `S` | asks, unless nobody can notice it (`Filled.quiet`) |
| to go through all others | lists nothing | code |
| `x \in S` for a filter | works out the condition, or compares with the list | only if both come to the same (`Questions.meets`) |
| `x \in UNION S`, `S \subseteq T`, `ENABLED (x' \in S)` | ends at the first member that decides | only if every member could come first (`Filled.member`, `subset`; `Questions.steady`) |

### Functions that TLC keeps as they were written

TLC makes a list of all values of `[x \in S |-> e]` at once if `S` has a list itself (a set of that kind, or an interval). In two cases it keeps the function as it was written (`FcnLambdaValue`), and works out all of its values only when somebody asks for all of them: if one of the domains has no list, as `S \X T` or `SUBSET S`, or if there are several arguments; and for `f[x]`, where `f` is made in this place, or by a `LET` or an argument that nobody has asked for yet. As soon as it has the list, it does everything with that list.

So there are two questions: whether TLC has all values of a function at some place, and whether anybody can tell. These rules answer them.

- **In a state it has the list.** The fingerprint needs all values, and nothing but the constraints comes before it. So a row has such a function like any other one (`Compiler.lists`), and what comes from TLC's own state gets in by its list (`Filled.open`). Who can tell the two apart afterwards: `IsFiniteSet` fails for the one that was written, `IsInjective` sorts its values and so compares more of them, the texts of some errors say what kind of function it is, `-terse` prints it as it was written, and an operator that the user has written in Java can look. With `IsFiniteSet`, `IsInjective`, such an operator or a VIEW in reach, or if a constraint uses `DOMAIN` and something looks at the domain of such a function, rows have none of them, as before. The text of an error is made again with TLC's own states (`Exact`).
- **The domain.** Without the list it is `S \X T`, or the set as it was written; with it, it's a list of its members. `x \in S \X T` fails for an `x` that is no tuple, and the same question to a list is false. So TLC does `DOMAIN` itself where such a function can get. `Written` finds these places: it goes through the whole specification and keeps for each expression, each name and each variable whether it can be a set without a list, such a function, or an interval, and whether one can be inside of it, until nothing is added any more. What comes from the state in front of a step is none, because TLC has taken its fingerprint; what is assigned to a variable of the next state still can be. What it does not know can be anything.
- **The domain gets a list, too.** To work out all values, TLC counts the domain first (`FcnParams.size`), and that lists `S \cup T`, or a filter; for `S \X T` and `[a : S]` it counts the parts. If one of these sets is a constant, `x' \in S \cup T` takes other members from then on. So the code only goes through such a domain itself if nobody can notice that (`Filled.still`, `Filled.quiet`), and else it asks. The first version did not, and found 74 states in a model where TLC finds 71.
- **An empty one.** With several arguments and without the list, `toTuple` gives nothing, so `Len`, `\o` and `\in Seq(S)` fail; with the list it is the empty sequence. Where TLC may have either, the code asks.
- **Whether an error comes.** If a value fails that nobody has asked for, TLC only fails when somebody wants all of them. In a condition that is only true or false the code works out all values where TLC may have done so, and asks if one fails.

*How long TLC keeps the value of a name.* `LazyValue` keeps it for the tool, the two states and the kind of evaluation that it was worked out for.

| Name | TLC | The code |
|---|---|---|
| of a `LET` that `getNextStates` goes into | has no `LazyValue`: it works out the definition again at each place | the same (`Compiler.anew`) |
| of a `LET` inside of an expression, also of an action once all variables have a value (not with `-nowarning`) | keeps it | keeps it |
| an argument of an operator | keeps it as long as no variable has another value than when it was worked out. So it works it out again after the next variable has got its value (`TLCState.isSubset`) | the same (`Compiler.same`); where it isn't certain, it asks |

*Conditions of an invariant* are looked at again only if a variable has changed that they read, see section 9. For each state TLC has one object for each name of a `LET`, each argument, and each member of a quantifier, and what one condition does with it changes it for those behind it: it sorts it, lists it, works out all values of a function, or fails at one of them. Then the next one can say something else. So conditions that share such an object are looked at together (`Compiler.reads`, `objects`): a change of anything that one of them reads counts for the others, too. That holds in both directions. If only the second one is looked at, the code doesn't know what TLC has done in the first one.

They are only taken apart where it is certain that nothing can change the object (`settled`): a number, a string, a boolean, a model value, an interval; what comes out of the state, because TLC has sorted and listed all of it for the fingerprint; a constant that is sorted and listed already; a tuple of these, and what `EXCEPT` makes of them. All else counts as shared, whatever it is. What a name needs counts, too: `k == Cardinality(q)` is a number, but whoever asks for `k` first sorts `q`. The rule went by kinds of values twice, first for functions only, and each time it missed errors: for an empty filter that has no list, and for `{A, m, 2}` with a model value `A` that has a type. In 78 specifications of other people it takes no condition more together than the rule for functions alone.

The same question for the other places where something is left out or remembered:

| Place | What is left out | Why nobody can notice it |
|---|---|---|
| implied actions, constraints | nothing: each of them is looked at for each step, and what is shared inside of one of them is looked at in TLC's order | |
| an invariant for a state that is known already | all of it | TLC does the same: it looks at the invariants of a new state only, and at those of each state outside of the constraints. The code does so, too, with all conditions |
| a constraint for a state that is known already | all of it, if it never asks | The state was inside, and its values are the same. TLC looks at the new object before it is sorted, and could fail there, but the code asks where that depends on how a value is written |
| `UNCHANGED x`, `x' = x` | the words of `x` | TLC takes the object of the state before, and that is sorted and listed |
| the answer to a question | the work of TLC's evaluator | It counts for a number of values that stand for sorted ones. If a constant that can still be listed has a part in it, it only counts as long as TLC's object is as it was (`Filled.sure`) |

And a condition that TLC answers, and in which a constant that TLC may still list has a part, is looked at each time (`Compiler.history`).

With several workers all of them have the same objects, and whoever comes first lists one. So in TLC the number of generated states, and even the verdict, can change from run to run in such a model. The code changes the timing: one worker can do most of the states while the others stand still, or each takes many states at a time. In a model where TLC with four workers ended with an error in 60 of 60 runs, the code found none, as TLC does with one worker. So with more than one worker TLC does everything if it could list one of its objects during the search, and somebody could notice that (`Shared`). To look for a value in a set, to go through it, or to apply a function lists nothing, and most specifications do no more than that with such constants.

There is no compiler at all

- with `-maxSetSize` below 64, because TLC would refuse sets that the code makes. M3
- with `-coverage`, `-simulate`, `-dfid` and `-dump dot,constrained`, because there TLC counts or prints the single steps.
- with constraints, if the code does not make the fingerprints (`VIEW`, `SYMMETRY`, `-dump`, and temporal properties outside of the store). M7
- with less than 10 MB of heap, or with so many actions that their code would need a large part of the heap. Without a store, that is for each of several workers. M5, M19

Constants are sorted before the search begins, in TLC as well: the fields of a record, the arguments of a function, the members of a set. So `ToString(K)` is the same before and after `K # K`. What stays unsorted is only what the domain of a function or a `Seq(S)` hides, section 1, and the arguments of actions, see above.

`-terse` needs no rule of its own: it changes only the texts of functions that were kept without their values and of unlisted sets, and both ask.

## 3. Actions

TLC keeps the rest of a conjunction in a list and goes on with it when a part is done. The compiler has the same list (`Rest`), and was compared with `getNextStates*` and `processUnchanged*` line by line.

| Form | TLC | The code |
|---|---|---|
| `A /\ B`, lists | `A` first, the others wait and are done from the front | Same. |
| `A \/ B`, lists | each part with all that waits, in order; an error in `B` comes after the states of `A` | Same. If one part asks, the whole action asks, so no state is made twice. |
| all variables have a value, and warnings are on | the rest is a plain formula: `A \/ B` gives one state, not two | Same, also with `-nowarning`. |
| `\E x \in S : A` | all bounds first, left to right; first name fastest; sorted | Same. |
| `\A x \in S : A` | first binding first, then the others from the last to the second; an expression takes them one after the other | Same, also this order, also where only the number of ways or the truth of a condition counts. With primes in it, the set has to be known. M25 |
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
| recursive operators | the body, as for any other definition | Same, for some rounds; what goes further asks. A condition without a second way and without `\A` is taken as an expression, if what its inner calls pass on has no second way either. M25, M28 |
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

### Model values with a type

`T_a` has the type `T`. TLC compares it with model values of its own type and with those that have none; with a model value of another type, and with anything that is no model value, it fails. A model value without a type can be compared with everything. So:
- **Each type is a kind of its own** in the code (`Shape.atom`, less than 0), as numbers and strings are. Two values of one kind are compared directly. For two different kinds, where one is a type, the code asks.
- **What TLC compares depends on whether a set is sorted.** It looks for a value in an unsorted set from the first member on, and in a sorted one by halves. Without types both fail for the same values. But for `B_1` in `{A_1, k}` only one of the ways gets to `A_1`. The code only has sorted sets. So it compares the value with all members (`Terms.each`, `Filled.each`), and asks if one of them doesn't fit.
- **A sorted set can have members that TLC never compared**: in `{A_1, k, B_1}`, `k` stands between the other two. If TLC sorts a larger set with these members later, it may compare them, and fail. Such a set gets no number (`Terms.whole`). The same holds for what `\cup`, `\cap`, `\` and `UNION` get (`Filled.fit`).
- **A permutation that changes the type** of a model value makes a set that TLC can't sort from one that it can. With such a SYMMETRY there is no store.

## 5. Sets

- `x \in S`: `x` first, then `S`.
  - Interval: the bounds. A model value is `FALSE`. Anything is `FALSE` in an empty interval. Else not a number: asks.
  - Listed set: TLC compares `x` with some members or with all up to the hit, depending on whether the set is sorted. The code asks if `x` does not fit to one of them, so the order makes no difference. An empty set is `FALSE`.
  - `SUBSET S`: the members of `x` in order, up to the first that is not in `S`. `[S -> T]`: the domain, then the values in order. `[a : S, b : T]`: number of fields, then name, value, name, value. `S \X T`: number, then in order. `Seq(S)`: in order. Same, also when the parts depend on the state: they are worked out before, from left to right, even if they are not needed.
  - Filter `{y \in T : P}`: TLC works out `P` for `x`. But as soon as it has a list of the members, it compares `x` with them, and fails if it can't. When it makes that list depends on everything that came before. So the code answers only if TLC can compare `x` with whatever may be in `T` (`Questions.meets`): then both ways come to the same. The evaluator does the same, by one marked line in `overlay/tlc2/value/impl/SetPredValue.java`. M23
  - `x` is of another kind than these sets have: asks.
- `S \subseteq T`: the members of `S` in order, up to the first that is not in `T`. Same. If TLC keeps `S` as it was written, the order can change, see section 2. M32
- `\cup`, `\cap`, `\`: two listed sets or intervals give a listed set. All members have to fit, else it asks. `{} \cup S` is `S` itself in TLC, so an interval stays one: asks in that case. With an unlisted set TLC keeps the operation: asks.
- `{a, b}`: left to right; sorted. The members have to be known, or booleans, or numbers from -1 to 14, or tuples and records of such; else it asks when the state comes.
- A set of sets whose members can't have a bit each has a place for each of them (`V.Few`), and an operation that says whether it is there. TLC works such a set out in full, and all that can happen on the way is an error, so the order inside makes no difference; but a member that is not there is never a reason to ask. All members have to fit to each other, else it asks. Where the order can be seen (quantifiers, `CHOOSE`, next states, a row), the members are put in TLC's order first: fewer members first, and of two with as many, the one that has the lowest member that only one of them has. The first member is the first one that is there, not the first place: `\A` in an action takes that one first, and then the others from the last one on. M24
- `{x \in S : P}`: `P` for every member. `S` has to be listed; else TLC keeps the filter as it is: asks.
- `{e : x \in S}`: answered if `e` is known for every member.
- `UNION S`: only if all is known. `SUBSET S`, `[S -> T]`, `[a : S]`, `S \X T`: the parts are worked out and nothing else. They may be used for `\in`, but not as the value of a variable. M12
- `Cardinality(S)`: a listed set or an interval; above 2^31-1 members it fails: asks. On an unlisted set it also fills it: asks. M17
- `IsFiniteSet` is never answered: for a function that was kept without its values it fails, and for one with a list it is true. If a specification can reach it anywhere, tests are no exception to the rule for such functions (`Questions.finite`). M11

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
- `TLCEval(v)`: a set gets a list of its members, an interval too, and a tuple or a record becomes a function. A tuple is printed as before, but some errors tell what kind of value it is, and an interval is printed member by member. Same.
- `a :> b`, `f @@ g`: by TLC's own method if all is known. For values that are numbers of `Terms`: TLC looks for each argument of `g` among those of `f`, and then sorts all of them. Both have their arguments sorted already, and if all of these have one type, no comparison can fail. So going through both at once gives the same function (`Terms.merge`). For all others TLC does it.
- All other Java methods, also those of a user: ask.

## 9. Constraints, invariants, implied actions, and the store

- Order in `Store.one` and in `Worker.addElement`: constraints, action constraints, seen before, invariants, implied actions, into the queue. A state outside of the constraints counts as generated, and its invariants and implied actions are looked at again each time.
- The code only says "all of them hold". If one does not, or asks, TLC does it, so the error, the trace and the counts at that moment are TLC's.
- The store compares whole rows, TLC compares 64 bits. Two different states with the same fingerprint are one state for TLC and two for the store. With 10 million states the chance for that is about 1 in 370,000. This is the only known difference that stays.
- TLC takes the low 8 bits of each char for the fingerprint, so `"a"` and `"š"` are one string there. Such strings have no place in a row, and none in a register (`Compiler.str`): the code asks when one comes out of an `IF`. Only comparisons take them, because there TLC takes all of the characters. M8
- When the store gives up (memory, a form that has no place, a checkpoint, the end of the time), TLC gets the fingerprints, the records of the trace file at the same places, and the open states in the same order. M4, M10, M20
- **The end of a run with an error** (`Store.ends`). TLC prints the trace, the numbers of states and the depth. Its files stay in the directory for the states, but without a checkpoint nobody can read them, so there the one with the trace is shorter than TLC's, and the pages of the queue are missing. A checkpoint from before the error stays as it was. For the trace TLC goes back through the records from the last state to an initial one, and makes the states again from their fingerprints. Nothing else is read, so only these records are written. Why this can't be noticed:
  - A place in the file is only a link to the state before. An ALIAS, a POSTCONDITION, `-dumpTrace` and `Trace` of `TLCExt` get the states of the trace, not their places. The numbers come from the store as before (`Set.size`, `Queue.size`), and nothing changes them any more: TLC's workers have been told to stop.
  - TLC gets all states, as before, if somebody still needs them (`Worker.ends`): with `-continue`; with a time for checkpoints that somebody has chosen, because then TLC writes one after the error; if the last state is evaluated once more with the call stack (`keepCallStack`), which looks for its next states in the set; if the files are to stay (`vetoCleanup`); and if something else asks for a file or for the set afterwards.
  - With temporal properties, TLC still puts the last state into its graph after the error, and that can end the search once more, see `Live.last`. If that says that nothing can happen, the graph is not needed, either. Else TLC gets all of it. With a VIEW or SYMMETRY, where a state can stand for another one in the graph, TLC always gets all of it.
  - `-Dstla.compile.proof=true` lets TLC have everything at the very end after all, and compares the numbers.
- **Several workers.** The first one has the store, and the others stand still in TLC's queue, as if somebody had stopped it (`StateQueue.stopOthers`). TLC can have such a run, too: workers that are slow enough get no state. So the counts, the verdict, the prints and the trace are those of a run that TLC can have. The first one begins alone, and if it has no store after 10 milliseconds, the others begin, too; the states that they have done go into the store (`Run.together`). Whoever wants to stop the workers, for a checkpoint or for temporal properties, only has to wait for the first one meanwhile (`Store.Queue.suspendAll`). With temporal properties the first one begins alone, because `Live` knows the states by the order of one worker; as soon as the others go on, TLC has the graph (`Live.release`). Without a store, each worker has code of its own. M21, M22
- **Several workers that search together** (`Crew`). Threads of the store help the first worker as long as there is nothing that TLC has to do. The numbers of states and next states, the verdict and what is printed are those of TLC. The order, and with it the level of a state, the depth and the trace, depend on the time, as in TLC with several workers. Why:
  - No state is there twice, and none is lost. During such a phase, a place of the table changes only once, from empty to the number of a row, by one instruction that no processor can interrupt (`lock cmpxchg`). The row is written before that. Whoever was too late compares its row with the one that stands there now, as with any other place that is not empty. A state is only ever known by its whole row.
  - Each state is done once: it is in one piece of the list, and one worker has the piece. At the end of a phase, what nobody has done comes back into the list. All states less those that are done have to be as many as wait, or the run ends with an error.
  - A state only counts as done with all its next states. Where one of these needs TLC, nothing of it has happened yet. The phase ends, all others stand still, and TLC does this state. The new ones that the worker had found from it are in the table already, so their number goes along (`Crew.begun`): TLC counts how many new states come from each state.
  - Nobody has to stop in the middle of a state because there is no room: a worker knows how many next states there are before it looks for the first one, and asks for as many places before that.
  - Whatever TLC's evaluator has to work out for the code is worked out by one worker at a time (`Terms.shared`). TLC's values can change inside when they are looked at, for example when a set is sorted, and nothing but this touches them. The answers stand in a table that only grows during a phase. The number of the question is written last and read first, so an answer is there as a whole or not at all.
  - Where conditions of invariants are left out because a step does not touch them (`-Dstla.compile.less=true`), that is as right as with one worker: nobody goes on from a state in which an invariant does not hold. The numbers that say which ones these are go to every worker.
  - Temporal properties need the states in the order of one worker, and the smallest words for SYMMETRY are looked up by one thread. There, only the first worker searches.
  - How the workers begin, wait, wake each other and end is written down in TLA+, too (`tests/spec/model/Crew.tla`), and TLC has looked at all orders for small graphs.
  - It is never much slower than one worker. The first one knows how many states it does in a second when it is alone. If they are not at least a tenth faster together, it goes on alone for a while, and longer each time (`Crew.judge`).

### Initial states

Code makes all of them before TLC makes any (`Start`). If anything is not certain on the way, all of it is dropped, and TLC makes them: nothing has happened for it.

| | TLC | The code |
|---|---|---|
| Order | goes through the predicate from left to right; `x \in S` takes one member after the other, a function or record one part after the other, the last one fastest | The predicate is written like an action (`Compiler.first`), with the same steps. A set with many members becomes loops, one for each part of a member, the last one innermost; few members have a copy each. A set only counts if TLC lists its members in order, because TLC goes through some sets in another order if it has listed them before. Sequences of several lengths come in the order of their lengths. |
| Several ways that meet again | does the rest of the predicate once for each of them | So does the code: the rest is written once for each way, or stands in a loop that runs as often (`found/TwoWaysMeet`). |
| `IF c`, `CASE`, `c => A` | looks at the condition each time | Where it does not depend on the state, only the way that TLC goes is written. The sets on the other one can be larger than all that TLC ever lists (`found/SetsNeverListed`). |
| `x = e` | the value of `e` for the state so far | The value in the form that the analysis has found for `x`, or its number where it has found none. If a value has no place in that form, all is dropped. |
| When all variables have a value | the rest of the predicate is one condition | One test. |
| A filter: `x \in {y \in S : p}` | takes the members of S one by one and tests each | The same: `p` is tested inside of the loops over S, and the filter is never made as a whole. |
| A state that comes again | counts as generated, and nothing else | Same. The code of the search looks for it (`Loop`), so two states are the same one if their rows are. |
| Constraints, invariants, implied initial predicates | a state outside of the constraints counts as generated; TLC looks at the invariants for it, too; else it looks at them if the state is new | New states and those outside of the constraints are tested. If a test does not hold, everything is dropped, so TLC finds it at its own place, with its own counts (`found/OutsideAndWrong`). |
| The code stops in the middle | | Its registers and the place where it goes on are kept in memory. So it goes on behind a full array and where an answer was missing. If a test can't be done, everything is dropped. |
| Large sets | takes the members one by one, as far as it comes | The parts of functions, records and tuples are lists, and the whole is never listed. If one of these lists is longer than 65,536, or the predicate takes too many expressions, TLC does all of it. These are numbers and not times, so a specification is always done in the same way. |
| When | | Before TLC makes any initial state, so nothing has to be taken back. If anything is not certain, TLC makes all of them, as if there were no code. |

### Sets that TLC keeps, in a state

TLC keeps `S \X T`, `[S -> T]`, `[a : S]`, `SUBSET S` and what `\cup`, `\cap`, `\`, `UNION` and a filter make of them as they were written. If such a set is a value of a variable, or a part of one, then:
- **It has a list.** TLC takes the fingerprint of a state before it does anything else with it, and that makes a list of each such set and keeps it. From then on it goes through the members in the order of the list. So the number of such a value (`Terms.kept`) has the number of the list behind it.
- **It is not that list.** How a large one is printed, whether a value is in it, and how two of a kind are compared goes by its parts. So the number has these, too, and TLC's own object answers. The parts are only asked what is in them. They answer the same and fail for the same values in any order, so a sorted copy of them is enough.
- **With a VIEW it may have none.** Then TLC only lists what is in the view. So there such a set only has a number if it makes no difference whether it has a list (`Terms.waits`), and never if it is a filter. The same holds for what an operator makes of such sets, as long as that is in no state.
- **On the disk it becomes a list.** TLC's queue has pages of 8,192 states. As soon as another state comes behind a full page, all of it is written, and what is read again has lists only. The members of `S \cup T` come in another order then, and with them the next states. With one worker it is certain which states that are: `Store.turn` counts them, and gives the values of such a page the numbers that they have as lists. With several workers TLC's pages depend on the time, so nothing is done there.

### Which states are the same with SYMMETRY or VIEW

| | TLC | The store |
|---|---|---|
| A state with SYMMETRY | the fingerprint of the smallest state that the permutations make of it, by the order of values, one variable after the other | the smallest words that they make of its row. The permutations have to be a group (`Keys.few` tries all products), and none makes the same of two values. Then two states have the same images or none in common, and any way to choose one of them says the same, as in blood-tla (`docs/engine.md` there, section 15). |
| Values that TLC can't compare | it fails when it comes to compare two of them. It only compares images of the same state, up to the first difference | Values of one form can always be compared. For values that are only numbers, all that came to one place have to fit together (`Mould`, as in blood-tla), or at least those of this state; else TLC does the state. |
| The forms of the values | | Lists, and functions over them, have room for all that the permutations make of their values (`Keys.close`); else the value becomes a number. So an image always has a place. |
| A VIEW without SYMMETRY | the fingerprint of its value | If it is some variables in tuples, two values are equal exactly if these variables are. A constant beside them changes nothing if TLC can compare it with itself. For anything else the value gets a number. |
| A VIEW with SYMMETRY | the smallest state first, and then the fingerprint of the view of that one | If no permutation changes a variable outside of the view, the view of the smallest state is the smallest of all views, and any other choice does as well (see above). Else such a variable has a say in which permutations make the smallest state. Then the row is done as TLC does it: one variable after the other, each piece in TLC's order of values, and a piece outside of the view only says which permutations are left (`Images.exact`). |
| A state that is found again | the first one stays. TLC looks at the constraints of each next state before it looks for its fingerprint | Same. The constraints can hold for one state and not for another one with the same key, so with a key the code always looks at them (`Store.one`), also if the state is known. |
| Fingerprints, when TLC gets the states | of the smallest state in its own order | `Images.smallest` looks for that one again, in TLC's order. |

### Errors

The code never reports an error itself: where TLC would fail, it asks, and TLC's evaluator fails on a state that came out of a row. That state has the same value as TLC's, but not the same objects, and an error can show it:
- The text says how TLC has a value: as it was written, or as a list.
- After an error TLC evaluates once more, and writes the position of each expression into the object that comes out. With `b = Dom`, the state has the object of the constant itself, and `s \cup Dom` with an empty `s` gives back that object. So an error about `b` has the position of `s \cup Dom`, too. If `b` was written out, it has not.

So all states on the way are made again by TLC's evaluator, as for the trace that TLC prints, and what has failed is evaluated once more on the last one (`Exact`). That error is reported, and TLC goes on with these states. Without an error nothing of this happens.
- **The first error changes something, too.** For its text TLC lists a function that it had kept as it was written. If that is a constant, the next error about it has another text. So the state out of the row is evaluated once more as well. If it then says the same as TLC's own state, the state makes no difference, and the first text is reported (`ListedTooEarly`).
- **Which places count.** Only those that TLC writes after the error, and it evaluates all actions of the state again then, from the first one on. So the place can come from another action than the one that fails (`SourceOtherAction`). What TLC has done for other states leaves none, because it writes no places while it searches (`SourceOtherWay`).
- **The disk.** A state of a page that TLC has written to its disk, or would have written while the store had the state (`Store.pages`), is written and read, too: all sets and functions in it have lists then. With several workers it depends on the time which states that are, so none is.
- **Only if nobody notices.** If something in the specification prints, stores a value or draws by chance, the error stays as it is. For an error in a temporal property, all temporal formulas count, too (`PrintTemporal`). The same with `-continue`, and for a full stack or memory.
- **With a VIEW or SYMMETRY** the trace leads to a state with the same fingerprint. If that is another state than the one that failed, the error stays as it is.
- **Several workers.** While one worker of TLC fails, the others go on, and that decides how the run ends: one of them can report something else first, and what they have found decides whether TLC fails again when it evaluates once more for the positions. In the store one state is done after the other, so a small model would end as with one worker, in a way that TLC with several workers never shows. So whoever fails in the store does not report that at once. TLC gets everything as it is, all other workers go on, and the one that has failed waits until they have done some 150 states: in Java's TLC they do 100 to 300 meanwhile (`Run.others`). If another worker fails in that time, it waits, too, and the first one reports. It is the other way round if the state has many new next states (`Run.OVERTAKEN`): in TLC the others take the first ones while the one worker still makes more, and from some 100 to 300 on they always fail first. So then they get the time for as many states, also if something is violated, and whoever fails among them reports first. `FailsBesideOthers`, `KeptSeenWorkers`, `FailsBehindOthers`, `ViolatedBehindOthers`
- **More than 32,767 steps, several workers.** TLC can't write a state of such a high level to its disk, and says so. With several workers fewer states wait than with one, because the others take some while one of them adds more. So the store gives a state that has more next states than there is room for back to TLC, with everything else, and TLC's own workers do it (`Store.wide`). There is no store any more from then on, not even in between: to begin, the first worker stops the others first, and one of them can be in the middle of such a state. If nobody takes any states meanwhile, its next states fill a page that would never get full in TLC (`Store.Queue.deep`). `DeepWideWorkers`
- If TLC does not fail the second time, the first error stays. With `-Dstla.compile.strict=true` the run ends then: one of the two evaluations is wrong.

## 10. Temporal properties

TLC keeps a behavior graph (`LiveCheck.addNextState`, `DiskGraph`, `TableauDiskGraph`) and looks for counterexamples in it (`LiveWorker`). `Live` and `Cycle` do the same with numbers, as long as there is none.

| What | TLC | Here |
|---|---|---|
| Which state is it | its fingerprint | Its place in the order in which TLC finds the states. One worker takes them from the queue in the same order, so the state with number `n` is done after `n` others. If one comes out of turn, TLC goes on alone. |
| Initial states | one that is new goes into the queue; then each order of solution looks with which of the first nodes of its tableau it is consistent, or fails, and then the search ends at this state | If code makes them (`Start`), the tests look at the rows of all of them before the store takes one (`Tests.first`). If a test fails, or if there is no store, nothing has happened yet and TLC makes them itself, so it ends at the same one. TLC's own graph gets these nodes when it is needed. |
| Next states of a state | all inside of the constraints, in a `SetOfStates`, and at last the state itself | Their numbers, each once, in the order in which they are found. |
| Order of the edges. It decides which counterexample TLC finds. | the order of the places in that set: the fingerprint modulo its size. It begins with 16 times `multiplier`, and grows to 2n + 1 places when it is half full, whatever comes next. `multiplier` is one higher after a state whose set has grown. | The same table with numbers (`Live.order`). A state that comes twice can only make the set grow earlier, not in another way, because the state itself comes after it in any case. |
| What the predicates say | for each order of solution: the tests of steps for each next state, the tests of the state, then each node of the tableau for each next state. The graph changes after that. An error comes for each order of solution when it has its turn. | If TLC has the states, it does that. If nobody can notice (`Pure`), each part of a predicate is only evaluated the first time for a state or a step; a second time it would say the same, and an error comes the first time. Parts are the same if TLC says so (`LiveExprNode.equals`: the same place in the formula). If it fails, TLC's graph gets the state for the orders of solution in front, as in TLC. In the store the code does it; where it asks, TLC's evaluator does it in this order; if that fails, TLC does the whole state again and fails in its own way. |
| A predicate, an action or a constraint prints | as often as it is evaluated: a predicate about a step again for each order of solution, and one in a node of the tableau for all next states of each state, also for those that it knows | If nobody can notice anything but what is printed (`Live.loud`), the code asks before it comes to that, and TLC's evaluator goes through all open predicates in TLC's order (`Tests.loud`), also through the next states in the order of TLC's set. What the same predicate has printed for the same states comes once more, without evaluating it again. All of this is held back until the state is in the graph (`Hush.hold`): if TLC has to do the state itself, nobody gets it. As soon as a state would get a node of a tableau after it was done, TLC goes on alone, because it makes the next states of this state once more. With a view or symmetry TLC does all of it. `PrintInFairAction`, `PrintInTableau`, `PrintLate`, `PrintAtTheEnd` |
| The steps are written down by the search itself (`Loop`, `Graph`) | | For each next state inside of the constraints, the machine code writes down its number and what the predicates say about the step, and if it is new, with which nodes of the tableaux it goes; at the end of a state the same for the step to itself, and what is said about the state. If a predicate asks, the state is not done yet: all of its next states are there, but nothing is said, and the store goes on as if there were no such code. So an error comes at the same state, with the same counts. The record of a state (`Records`) has each step as often as it was found, in this order; a second one to the same state says the same, so it changes no answer, and TLC's own graph gets only the first one, as in its set. A step to a state that is known already can be outside of an action constraint; so where there is one, the constraints of all next states come first, and such a step is left out. What is said about the nodes of the initial states is asked before, for those that TLC has not asked about yet; if one of these predicates asks, each state is done one by one. |
| A state gets a node of the tableau after it was done | its next states are made and evaluated again: first the step to itself, then the others in the order of the actions | The edges are known already. So with a tableau something is evaluated less often than in TLC. That is only done if nobody can notice (`Pure`). |
| A view or symmetry: states that are alike count as the same one | the first one that it finds stands for all. But when it evaluates a predicate, it takes the state that it has at hand: for a step the next state as it was made, and for a state that gets a node later the one through which it got it. So what holds for a step can depend on the way to it. Two next states that are alike are both in its set. | `Alike` makes the nodes and steps as TLC makes them, one by one, each with what is said about exactly this state. The store keeps the next states of the present state as they were found (`Kin`); two of them are the same one if all their words are, not only the key. If a state that is only like one of the known ones leads to a state that the search does not know, which a view or steps that are not symmetric make possible, TLC goes on alone. |
| TLC ends the search | when a state that is done gets a node, and a node from which on everything is allowed can come next and is consistent with the same state; only for formulas without fairness and the like (`hasEmptyPEM`) | `Live.reach` keeps the nodes of each state for these formulas. In this case TLC gets all states before this one, and does it itself. |
| The next states of a state are not complete, because something is violated or fails | with a tableau, it may work them out again when it puts the state into the graph, and find also those behind the error, or the same error | Such a state is up to TLC (`Live.failed`). |
| Counterexample | a component of the graph without the edges that a `<>[]` forbids; more than one node, or a step to itself; each `[]<>` holds somewhere in it; each promise is kept somewhere in it | The same question. A component without some edges lies inside of one with all edges. So all components are found once, and only those that can still satisfy a model are divided further. States that are not done are not in the graph, in TLC neither. |
| Most components can't be a counterexample | each order of solution looks at all of its nodes | First, the components of the graph of the states alone, once for all orders of solution (`Loops`). All nodes of a counterexample lie on one circle of steps, so their states do, too, and lie in one of these components. Each has a node of the tableau that a behavior can come back to. So a component of states can only be enough if all of its states that go with such a node, and all steps between them, have together what the case needs: each `[]<>` and each `<>[]` somewhere, and each promise. If not, the answer is "no" for all that lies inside. A yes is never the answer here, only "perhaps". |
| The first part of a counterexample, before it comes back to the same states | the graph only has nodes that a behavior can reach | A "no" of `Loops` needs no look at it. The first part only says whether a behavior can get to a component. If no component has what the case needs, it does not matter where a behavior comes from. To leave this question out can make a "perhaps" of a "no", but never a "no" of a "perhaps". Where the answer is "perhaps", `Loops` asks the question once for all these cases: from the initial states on, each state hands on the nodes that a behavior can have in the next states (`reach`). These are the pairs of a state and a node that TLC's graph has, so no node of a counterexample is missing. Then it looks at the components again, with these nodes only. What could still be enough is up to `Cycle`, which begins with the initial nodes and goes along the steps of the pairs, as TLC does. |
| A tableau with more than 64 nodes | for each state and each node, whether they go together | A state has one bit for each node in a word otherwise. Here it has a bit for each different predicate instead (`Wide`), and whether it goes with a node follows from these: some of the bits have to be 1, some have to be 0. TLC does not evaluate a predicate behind one that does not hold, so if the code asks, it evaluates them in its own order, and what it has not evaluated counts as false: no node needs it. `Loops` only asks which promises are kept by the nodes of a state. This is worked out once for each combination of bits. The question which nodes a behavior can reach in a state is left to `Cycle`. `LargeTableau`, `ManyPredicates` |
| Memory | the steps are on the disk; a table with an entry for each state and each order of solution is in memory | The graph may take a quarter of the heap. If it needs more, TLC gets it and goes on with its own. Where TLC's table alone would take more than the graph here, to give up would only need more memory, so the graph may take up to three eighths then. |
| Lists for next states that get longer in the middle of the search | | There can be more new states then than there was memory for in the graph. So the memory is asked for before the lists grow. If there is none, the code is made once more without the graph, and goes on with the first state that is not done. |
| `N total distinct states` | the sum over the orders of solution: all states that are done, with a tableau also those that have got a node | The same (`Live.size`). |
| When it checks | at the end, and every minute if a graph has more than a tenth new nodes, see `-lncheck` | TLC's own `doPeriodicWork`. `Live.doLiveCheck` only knows bounds while the worker goes on, so it may stop the worker once more than TLC does; then `check` decides with the exact number. |

`Live` is not used outside of the store with several workers, with `-dump`, with `-coverage` (TLC counts there how often something is evaluated), with `-dfid`, or with more than 63 promises in a tableau, or 64 without a large one. With a view or symmetry, it is not used with more than 64 nodes in a tableau either.

**`ENABLED`** (`Compiler.can`) was compared with `enabled`, `enabledAppl` and `enabledUnchanged` line by line. They are like those for next states (section 3), with these differences:

| Form | TLC | The code |
|---|---|---|
| `A \/ B`, `\E x \in S : A`, `x' \in S` | the first way that leads to a next state ends it, so an error behind it never comes | Same: what stands behind is only worked out if there was none. |
| a variable that gets no value | no error: `ENABLED` is true as soon as all parts are done | Same. If its value is asked for: asks. |
| `<<A>>_v`, `WF_v(A)`, `SF_v(A)` | `A`, then the rest, then `v` in the state and in the next state; the same value: this is no way | Same. Fairness with `[A]_v` and `v`: always true, without evaluating anything. |
| `UNCHANGED e` | a variable: its value, or a warning if it has another one already; a tuple: the first part, then from the last one to the second; else both values | Same. Where there would be a warning, it asks. |
| variables of an instance | `x'` is the variable `x` of the instance itself, by its name, and not what the instance puts in its place | Same (`Scope.near`), up to 8 such variables. |
| `\A x \in S : A`, where nobody knows how many members `S` has | the first member, then from the last one to the second | Same, if there is no prime in it: whether there is a way through it is found as for next states (`Compiler.ways`), and what comes behind it is the same for each way. Else: asks. M25 |
| `ENABLED` inside of `ENABLED`, functions with actions in them, recursive operators | | Ask. |

## 11. Evidence

- **Matrix.** 677 modules with about 2 million actions: every operator with all pairs of 107 (and in a second set 109) kinds of values, and 53 forms of actions, on 3 states each, beside TLC's evaluator. 646,078 answers of the code are the same as TLC's: number and order of the next states, their texts, the classes of the values, new names, prints and errors. 5,386,559 times the code asked. This ran with the classes in Java, on the sources of 18:47; since then only the limit of 2^20 members for intervals was added. For each answer the fingerprint, the row, and the value read back from the row were compared, too. In 58 places the code answers with an interval that is too long for TLC; TLC's error comes when the state is stored, at the same place.
- **Model values with types.** 1,300 models from `Typed.java`, with up to three types, that fail in TLC late or only in one way: in three ways, no difference but for the lines of the evaluation stack of two errors. One of them comes without types, too: TLC writes positions into its object of a constant. `MeetsT` has types, too.
- **Machine code against the interpreter** for the same actions: 5,845,455 runs, no difference.
- **Values that are filled later**: 60 values, each new and after its fingerprint, 22,173 observations.
- **Several workers.** 1,591 models with 4 workers. If the first one does the first states alone (`-Dstla.compile.alone`), every line is the one of TLC with one worker. If all of them work, the verdict and the counts are the same, but for models where TLC itself has other counts from run to run (a view or symmetry, sets that are listed late); in 1,020 of them TLC worked out the next states of all states once more at the end, and found as many as were counted, all of them there (`-Dstla.compile.proof`). `tests/spec/Stopped.java` stops all workers again and again at any time, writes checkpoints and takes everything from the store: nobody works while all are stopped, and nothing is lost. Where one worker lists a set that another one looks at, TLC does everything itself (section 2), and still microseconds decide which of the two comes first. In one model TLC in Java found the error in 100 of 100 runs, and the classes of the compiler in Java's TLC in none, without any code for the model. The built program found it in 60 of 60. As soon as TLC itself has loaded the classes for that before the search, it finds no error in 60 of 60 either.
- **Several workers that search together.** 2,321 models without temporal properties, 4 workers, in four ways: always together, in pieces of two states; as long as they are faster than one; with a store that gives everything to TLC again and again; and with room for so few answers that they have to be forgotten. Verdict and counts are the same as in TLC. In about 1,250 of the models TLC worked out everything once more at the end of each way (`-Dstla.compile.proof`). 39 searches were ended from outside in the middle, and Java's TLC went on from the checkpoint to the same end. 41 mistakes were put into `Crew`, `Loop`, `Store` and `Terms` on purpose. 37 are found, and the other four only cost time. The first tests had missed five more: nothing looked for rows that are in the table twice, the store never ended in the middle of its own work, the answers never had to be forgotten, and in small models two different states never want the same place at the same time (that shows with 16 workers and a million states).
- **Temporal properties with one worker.** 1,221 models, nearly all of them random, each in seven ways, two of them with a check after every 40 states; and the 86 models of tlaplus/Examples that have temporal properties and take at most a minute by their manifest, in three ways. Up to 9 of the first and 3 of the others are not compared: TLC alone needs more than 2 minutes for them, or more than 400 seconds. Five of the others show nothing, because TLC ends with an error before there is a second state. For all that were compared everything that is printed is the same. With `-Dstla.compile.prove=true`, and where there is a counterexample, TLC's files with the graph are the same, too, byte for byte. 320 of them also ran with states that go back to TLC again and again, and with registers and code of their own for everything. With 4 workers, one of them writes the graph while the others wait: 320 models have the same verdict, and but for two with symmetry the same counts. For these two, TLC alone has other counts from run to run.
- **Mistakes that were put into this part on purpose**: 78, and 76 are found. The other two only cost time: a place in a table that is lost when it grows, and a state that TLC does alone when there is no memory for longer lists. Random models alone find most of them, but not all. For those in the search for components, `LoopsT.java` looks at random graphs; others need a model of their own, or a small heap. Three mistakes of the first versions did not show in any random model: what TLC says about an initial state only when it is a next state (`InitialStateAsked`), no room in the graph for many new states when the lists grow (`WideAndLate`), and one word for several pieces of code in the record of a state (`-Dstla.compile.single=true`).
- **Initial states.** 1,183 models with random initial predicates, some of them with up to 4 million states, in three ways: as always; with `-Dstla.compile.machine=2`, where the code makes all initial states and each one that TLC makes after that is compared with it, in its order; and with an array for the states that is full after nearly each of them. No difference. 1,670 other models in two ways: none. 24 mistakes were put into this part on purpose, and 22 are found. The other two change nothing that a model has shown: that a condition under `\E` could give a variable its value is noticed later, too, and then TLC does it; and where the processor looks into the table ahead of time only takes time.
- **Sets that TLC keeps, in a state.** 298 models from `Holds.java` in four ways: from the first state on, after three states, with `-Dstla.compile.machine=2`, and without the analysis. No difference; in the first 400 states of each, the code has the next states for two thirds of the actions. 100 models with 8 workers and `-Dstla.compile.proof=true`: no error. 17 mistakes were put into this part on purpose, and 14 are found, 11 of them by a model of their own (`Kept*`). Two of the other three only cost time. The third one takes sets of all kinds with the same parts and members for the same: no model shows a difference.
- **Warnings.** 1,427 models, most of them with warnings, in seven ways, with a collector for which TLC gives no warning of its own: everything that is printed is the same. Before the repair, 24 to 33 of the first 597 were different in each way. 20 mistakes were put into this part on purpose, and 19 are found. The other one, that a view does not count for the behavior graph, changes nothing that a model has shown: whoever puts a state into the graph evaluates its view once more, and that ends it already.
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
| M14 | Both sides known, but not sorted | Section 2, and section 4 for types |
| M15 | `fcnRcd` filled early changed the text of an error | Section 2 |
| M16 | Unsorted records in the domain of a constant | Section 2 |
| M17 | `\cup` and `UNION` that are not listed give members twice until somebody lists them | Section 2 |
| M18 | A late change of form in a model with a constraint | `tell` only for states that the code has done |
| M19 | The first states were kept without a limit on their size | At most 1/32 of the heap; with several workers 1/16 for all of them together |
| M20 | States that the store gave back no longer shared their values, and needed much more memory | Values made from words are taken again: `Pool` |
| M21 | Workers that waited in TLC's queue woke each other for ever, and the one that wanted to go on alone never saw all of them waiting | A signal of its own, as TLC has it for the thread that makes checkpoints |
| M22 | With several workers, one that had waited for the store in vain made code of its own, and wanted to go on alone for that, as the first one does. Then all of them waited for each other | Only the first worker ever goes on alone |
| M23 | A value was looked up in a filter by its predicate where TLC had a list of the members already, and fails | Section 5 |
| M24 | A set of sets with places without a member: `\A` in an action took the last place first, and so another error or none came out | Section 5 |
| M25 | Conditions in an action were taken as plain expressions where only their truth counts: recursive operators, and witnesses that are counted. There, `\A` ends at the first member that is FALSE, so an error or a print of the last one was missing | Section 3 |
| M26 | A warning counted as something that nobody notices a second time, but TLC prints its first one twice. The second one came later, or never, where the compiler evaluated less often than TLC: temporal predicates, conditions of invariants that a step leaves alone, initial states | Section 1 |
| M27 | Whether anybody notices how often something is evaluated was asked for one invariant after the other, and an operator that was seen before counted as harmless, also after it had been the reason for a "no". So the second invariant with an operator that prints was left out | `Pure` forgets what it has seen when the answer is no |
| M28 | A recursive operator as a condition in an action: its inner call was taken for one way, whatever it passes on. TLC makes a next state for each way in which `F(a \/ b, k - 1)` is true, and the code only one | Section 3 |
| M29 | An operator got a function that TLC keeps without its values, and passed it on to another operator. There it counted as one whose values are listed, so an error in one of them was missing when all of them were needed | What is handed out for a name counts as made there (`Compiler.given`) |
| M30 | TLC sorts its own object of a constant when somebody compares it, and `ToString` writes it in another way from then on. The code compares values of its own, so TLC's object stayed as it was: a condition on the text gave other states | Section 1 |
| M31 | What a branch had behind an `ASK` was not written as machine code, but `Whole` had counted the next states in it. So from there on a next state was taken for one of another action: states were missing, and invariants were left out that read what had changed | The number of a next state is a part of its instruction now (`Code.emit`), nobody counts them. `Whole` and `Mach` write nothing behind an `ASK` |
| M32 | TLC lists a set in its own object of a constant. The code worked on copies, and only those behind a name were compared with TLC's. For a constant that was reached as a part of another one, by `CHOOSE` or through the context of an action, TLC's object never got its list: more generated states, and a false error for an empty filter. The other way round, a constant expression had one object that kept a list where TLC makes a new one: an error was missing. And `ENABLED (x' \in S)` and `\subseteq` took the members in sorted order where TLC takes them as they were written: an error was missing there, too | Section 2, "Lists that TLC keeps" |
| M33 | The same as M32 for what a constant hides: the context of a filter or a function, an `EXCEPT`, the S of a `Seq(S)`, an operator as an argument of an action. Nobody compared that with TLC's object: errors were missing, others were false, and a `LAMBDA` printed twice | Section 2, "What a constant hides" |
| M34 | The check whether a constant has a `Seq(S)` in it asked for its text. To write it, TLC sorts the S in its own object, so afterwards TLC looked for a value in a sorted S, and an error had another text than in TLC, where nobody ever sorted it | Section 2, "What a constant hides" |
