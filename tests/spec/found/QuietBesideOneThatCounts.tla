---- MODULE QuietBesideOneThatCounts ----
\* Count prints nothing, but TLCSet and TLCGet count how often it is asked for. Q has nothing to do with it, so Q may keep its answers, and Count may not.
EXTENDS Integers, Sequences, FiniteSets, TLC
Count(k) == IF k > 0 /\ k < 9 /\ TLCSet(1, TLCGet(1) + 1) THEN TLCGet(1) + 0 * k ELSE 0
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ TLCSet(1, 0) /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Count(1), Count(1), Q(4), Q(4), Count(1)>>
====
