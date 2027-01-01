---- MODULE AFewStates ----
\* workers: 8
\* 15 states, and a value that code can't have: the evaluator does all of them. The numbers at the end are a part of the end with `-Dstates=true`.
EXTENDS Integers, FiniteSets, TLC
VARIABLE f
Init == f = 0
Next == f < 14 /\ f' \in {2 * f + 1, 2 * f + 2} /\ Cardinality({f} \X {1, 2}) = 2
Inv == f # 7
====
