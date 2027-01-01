---- MODULE UsualWithTheModuleItself ----
\* The specification extends the module for the trace itself, so what is in there counts.
EXTENDS Integers, TLC, _TLCTrace
VARIABLES n, out
Q(k) == IF \E i \in 1..5 : i * i = k THEN {i \in 1..9 : i # k} ELSE {i \in 1..9 : i < k}
Init == n = 0 /\ out = <<>>
Next == n < 6 /\ n' = n + 1 /\ out' = <<Q(4), Q(4)>>
====
