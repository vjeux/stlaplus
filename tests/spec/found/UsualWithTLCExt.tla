---- MODULE UsualWithTLCExt ----
\* The specification extends TLCExt itself, so what is in there counts.
EXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
Same(k) == AssertEq(Q(k), Q(k))
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4), Same(4), Same(4)>>
====
