# The engine for the whole language

`DESIGN.md` has the compiler for specifications as it was first: only values of a few forms, and whatever else came up sent a whole action back to TLC. This is the plan for the
next one. Every expression of every specification gets code. Where there is no fast code, TLC's evaluator works the expression out once for its inputs, and a table keeps the answer.

## Rules that stay

1. Code either comes to its end and gives exactly what TLC gives, in TLC's order, or it **asks**. Then TLC does that action itself, as if there were no code.
2. Errors, messages, prints, traces, chance, time, files, `TLCGet`, `TLCSet` are TLC's. Nothing of them is ever in a table. If an action can reach one of them, TLC does all of that action,
   from its start: else it would happen twice.
3. TLC's own objects are never changed.
4. Whatever has no written reason (`WHY.md`) goes back to TLC.

## Values

**Every value has a number.** `Terms` keeps all values that were met. Only values whose parts are all listed and sorted (`Compiler.plain`) get in; anything else asks.

A register with a value of any form (`V.Any`) holds `form << 32 | class`:

- `class` is the same for two values exactly when TLC finds them equal: `1..2` and `{1, 2}`; `<<5>>` and `[i \in {1} |-> 5]`.
- `form` is the same only if TLC also prints them alike and lists them in the same order.

So `a = b` can be decided by the lower halves if they agree. If they do not, TLC may fail (`1 = "a"`), so that is a look into the table.

The fast forms (`Int`, `Bool`, `Str`, `Mod`, `Set` with one bit for each member, `Fcn`, `Seq`, `Range`) stay. `box` makes an `Any` of each of them. Nothing depends on which form is used
but the time.

**In a row,** the class is part of what is compared and hashed. The form stands behind it in words that are neither: TLC keeps the first of two equal states, and so does the row.

## One new instruction: LOOK

`to = LOOK(k, a, b)`: what the table has for question `k` and the two words `a`, `b`.

- It is there: the code goes on with it.
- The answer is `NO`: TLC fails there, or must do it itself. The code asks (`Code.look` adds that by itself).
- It is not there: the code **stops with a miss**. Whoever runs it works the answer out, puts it into the table and runs the code of this state again from the start. Code has no effects, so
  nobody can notice that. No machine code ever calls anything.

A question is an object, `Terms.Question`, with a method `answer(long a, long b)` that gives a word or `NO`. More than two words go in by pairs: `Code.pair(a, b)` is a number for the two together.

Questions of the engine: `box` for each form, `EQUAL`, `CLASS`, `KIND`, `COUNT` (members of a set, entries of a function), `NTH` (a member in TLC's order).

**Recall:** the question "what is expression `e`, when the names in it have these values, in these states". TLC's own evaluator (`QuietTool`) answers. It stops at everything in rule 2, and then
the answer is `NO`. Its words are the variables that `e` reads and the names from outside. This is what makes the language complete. The table belongs to one search and one worker.

Three things are easy to miss. An operator is known by the Java method that TLC runs for it, not by its name: without the CommunityModules' jar the definitions in TLA+ count, and some of
them give other results. A set that TLC has not listed yet can give a member twice, so it gets no number. And nobody makes a new string ahead of time: the order of strings is the order in
which they were made.

**Memory.** The tables get a part of the heap; a full one starts again empty. If there is no room for more numbers, all states go back to TLC, as the store does it today.

**Where a table does not help:** if nearly every state brings other inputs, an answer costs what it costs in TLC. Only fast code helps there.

## Loops

`Code.loop(count, body)` runs `body` with a register that counts from 0. The body may emit next states, ask and look. Registers from outside may be read in it, not written; a register that is
written in it is not read outside, apart from an accumulator made with `Code.cell`, which is set before the loop and in it by `MOVE`.

`\E x \in S : A` of an action with an `S` of any form is such a loop with `x = NTH(S, i)`. Quantifiers, `CHOOSE`, filters and maps over such sets are loops with a cell, or a recall as a whole.

## Who writes what

- **Engine** (`Code`, `Mach`, `Clean`, `Whole`, `Pack`, `Fit`, `Shape`, `Terms`, `Engine`): values with numbers, LOOK, loops, misses, rows with forms, initial states.
- **Language** (`Compiler`, `V`): every operator for every form, recall as the way out in one place (`eval`), so that no operator has to know about it.
- **Temporal properties** (`Live` and the store's side of it): on numbers of states.

## Checks

`-Dstla.compile.machine=2` compares, for each state: machine code, the interpreter of the code, and TLC's evaluator, for next states, tests, rows and fingerprints; every answer of a
question is worked out twice. The same specifications as always run without and with the engine beside Java's TLC, all of them for each version.
