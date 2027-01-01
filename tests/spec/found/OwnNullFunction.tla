---- MODULE OwnNullFunction ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* The same for the only argument of a function.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (~ \E x \in DOMAIN Nothing(2) : x = 3)
====
