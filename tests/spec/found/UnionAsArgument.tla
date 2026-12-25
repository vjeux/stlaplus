---- MODULE UnionAsArgument ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Op(T) == T # {} /\ x' \in T
Init == n = 0 /\ x = {}
Next == n < 60 /\ n' = n + 1 /\ Op(UNION {SUBSET {1}, SUBSET {2}})
====
