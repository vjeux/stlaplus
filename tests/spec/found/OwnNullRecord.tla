---- MODULE OwnNullRecord ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A record whose only field has no name. TLC fails when it compares the name, also with itself. Here the same object counted as equal, and no error came.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (LET r == Nothing(3) IN r = r)
====
