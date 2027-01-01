---- MODULE NestedInAConstantRecord ----
EXTENDS Integers, FiniteSets
\* As NestedInAConstant, but the set stands in a record, and in a function.
VARIABLES n, v
RECURSIVE F(_)
F(k) == IF k = 0 THEN {1} \X {1, 2} ELSE LET x == F(k - 1) IN IF Cardinality(x) > 0 THEN x \cup x ELSE {}
C == [a |-> F(26), b |-> [i \in 1..2 |-> F(25 + i)]]
Init == n = 0 /\ v = {}
Next == n < 20 /\ n' = n + 1 /\ v' = C.b[1 + (n % 2)] \cup C.a
Inv == <<1, 1>> \in C.a /\ Cardinality(v) < 4
====
