---- MODULE WrittenFilterThatPrints ----
\* As WrittenFunctionThatPrints, with a filter, and the error comes from an invariant. The filter stands in a tuple.
EXTENDS Integers, TLC
VARIABLES n, out
T == <<{x \in SUBSET (1..30) : PrintT("in")}, 1>>
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = ({1} \in T[1])
Inv == n < 450 \/ 1 \in 7
====
