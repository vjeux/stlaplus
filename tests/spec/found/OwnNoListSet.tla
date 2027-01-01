---- MODULE OwnNoListSet ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A set without a list. TLC fails, and the text names the method that TLC calls first.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (1 \in Nothing(6))
====
