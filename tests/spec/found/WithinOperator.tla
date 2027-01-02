---- MODULE WithinOperator ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS Op(_)
D(k) == IF k > 0 /\ k < 9 THEN <<k, Op(k), {i \in 1..6 : i # k /\ i # Op(i)}>> ELSE <<>>
====
