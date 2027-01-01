---- MODULE UsualWithAPostcondition ----
\* The POSTCONDITION of the specification belongs to it. It prints how many states there are, and asks Q.
EXTENDS Integers, Sequences, FiniteSets, TLC
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4)>>
Post == PrintT(<<TLCGet("distinct"), Q(4), Q(4)>>)
====
