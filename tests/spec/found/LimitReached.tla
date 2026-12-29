---- MODULE LimitReached ----
\* With exactly as many members as `-maxSetSize` says there is no error.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE Cardinality({x \in 0..(n + 19500) : x % 7 # 9}) + Cardinality({x % 7 : x \in 0..(n + 19500)}) + Cardinality({x + y : x \in 0..(n - 300), y \in 0..99}) + Cardinality({p \in (0..(n - 300)) \X (0..99) : p[1] + p[2] # n}) + Len(SelectSeq([x \in 1..(n + 19501) |-> x % 7], LAMBDA y : y # 9))
Inv == n < 500 \/ \A y \in {x \in 0..(n + 19499) : x % 7 # 9} : y >= 0
====
