---- MODULE OwnNoNames ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A record with a value and without a list of names. TLC fails, and the text names its own field.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (Nothing(9).a = 1)
====
