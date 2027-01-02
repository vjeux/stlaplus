---- MODULE WithinARecord ----
\* The value is a record that nobody has sorted yet, and its text shows that. In the third state somebody sorts it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [a |-> 0, z |-> 0]
I(r) == INSTANCE WithinText2 WITH K <- r
Both(r) == <<I(r)!D(1), I(r)!D(1), IF n = 2 THEN DOMAIN r ELSE {}, I(r)!D(1), r = r, I(r)!D(1)>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Both([z |-> 1, a |-> 2]), Both([z |-> 1, a |-> 2])>>
====
