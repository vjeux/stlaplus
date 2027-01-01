---- MODULE OwnNullField ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* The set of all records whose only field has no name. TLC fails when it sorts them. Here they came in order without that, and no error came.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (\E r \in Nothing(12) : r = r)
====
