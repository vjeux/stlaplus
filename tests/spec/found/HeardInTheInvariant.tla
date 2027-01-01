---- MODULE HeardInTheInvariant ----
\* The invariant prints, and asks the same quiet definition as Next.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
Inv == PrintT(<<"inv", n, D(1)>>) /\ D(1) = D(1)
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1)>>
====
