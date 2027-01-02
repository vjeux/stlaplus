---- MODULE WithinARecordInside ----
\* The value is a record that nobody has sorted yet, and the definitions of the instance ask each other. Then somebody sorts it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [a |-> 0, z |-> 0]
I(r) == INSTANCE WithinRecords WITH K <- r
Both(r) == <<I(r)!E(1), I(r)!E(1), IF n = 2 THEN DOMAIN r ELSE {}, I(r)!E(1), r = r, I(r)!E(1)>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Both([z |-> 1, a |-> 2]), Both([z |-> 1, a |-> 2])>>
====
