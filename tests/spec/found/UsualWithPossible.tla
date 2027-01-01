---- MODULE UsualWithPossible ----
\* TLC makes a module of its own for _POSSIBLE later, and that one counts with TLCSet. Without -noTE it finds TLCExt there already.
EXTENDS Integers, Sequences, FiniteSets
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<Q(4), Q(4)>>
Low == n < 3
Full == Q(4) = Q(4) /\ n = 2
Never == n = 77
====
