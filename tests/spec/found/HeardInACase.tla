---- MODULE HeardInACase ----
\* One arm of a CASE prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == CASE k = 1 -> Print("one", k + 1) [] k = 2 -> k + 2 [] OTHER -> k + 0 * k
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2), D(2)>>
====
