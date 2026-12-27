---- MODULE KeptInProperty5 ----
(* DOMAIN of a function that TLC keeps as it was written, in a temporal property *)
EXTENDS Integers, FiniteSets
VARIABLE n
K == ((SUBSET {1, 2}) \cup (SUBSET {2, 3}))
G(g) == [][DOMAIN g # {n}]_n
Init == n = 0
Next == n < 30 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == G([zq, zr \in K |-> 1])
====
