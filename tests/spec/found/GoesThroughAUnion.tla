---- MODULE GoesThroughAUnion ----
\* TLC keeps SUBSET s \cup ... as it was written. \E goes through its members in order, whether there is a list or not, so an answer with the members is enough.
EXTENDS Integers, FiniteSets
VARIABLES s, n
RECURSIVE Sum(_)
Sum(t) == IF t = {} THEN 0 ELSE LET x == CHOOSE x \in t : TRUE IN x + Sum(t \ {x})
Some == LET few == {b \in SUBSET s : Sum(b) % 3 = 1} IN few \cup {{x, 9} : x \in s}
Init == s = {} /\ n = 0
Next == \/ \E x \in 1..4 : s' = s \cup {x} /\ n' = n
        \/ \E b \in Some : n' = n + Cardinality(b) /\ s' = s \ b /\ n < 7
====
