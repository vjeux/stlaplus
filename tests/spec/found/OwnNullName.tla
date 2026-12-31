---- MODULE OwnNullName ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A record that has a field without a name behind the field a. For b, TLC compares the null, too, and fails: the text names what it asks there.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (Nothing(10).b = 1)
====
