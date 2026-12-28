---- MODULE WrittenSetsWithLittleMemory ----
\* When the memory gets short, all of TLC's objects for values go, because they can be made again. For a set that TLC keeps as it was written they can't: only its object knows what it is.
\* compiler: -Dstla.compile.memory=200000 -Dstla.compile.piece=7
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES s, t, q, n
Sets == {SUBSET {1, 2}, SUBSET {3}, {1} \cup {5}, {<<1, 2>>, <<1, 3>>} \cup {<<n, n>>}, [a : {1, 2}], {1, 2} \X {n}}
Init == s = {} /\ t = 0 /\ q = <<>> /\ n = 0
Take == \E x \in 1..6 : s' = (CASE x = 1 -> SUBSET {1, n} [] x = 2 -> SUBSET {n} [] x = 3 -> {1} \cup {n} [] x = 4 -> [a : {1, n}] [] x = 5 -> {1, 2} \X {n} [] OTHER -> {{n}, {1}} \cup {{}}) /\ UNCHANGED <<t, q>> /\ n' = (n + 1) % 4
Look == t < 40 /\ t' = t + 1 /\ q' = (IF Len(q) < 3 THEN Append(q, {t % 7, t % 5, n}) ELSE Tail(q)) /\ UNCHANGED <<s, n>> /\ Cardinality(s) < 9
Show == t % 9 = 8 /\ \E x \in s : q' = <<{x} = {x}, x \in s>> /\ UNCHANGED <<s, t, n>>
Next == Take \/ Look \/ Show
Inv == /\ Cardinality(s) >= 0 /\ \A x \in s : x \in s
       /\ {} \in {s} => s = {}
====
