---- MODULE LimitOfSelectSeq ----
\* `SelectSeq` puts what it keeps into the same kind of list as a filter. Here the sequence has as many elements as TLC allows for the first 500 states, and then one more is kept.
\* options: -maxSetSize 20000
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a
K == [x \in 1..20001 |-> x % 7]
Init == n = 0 /\ a = 0
Next == n < 501 /\ n' = n + 1 /\ a' = Len(SelectSeq(K, LAMBDA y : y # 3 \/ n = 500))
====
