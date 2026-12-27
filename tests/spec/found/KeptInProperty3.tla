---- MODULE KeptInProperty3 ----
(* DOMAIN of a function that TLC keeps as it was written, in a temporal property *)
EXTENDS Integers, FiniteSets
VARIABLE n
K == ((SUBSET {1, 2}) \cup (SUBSET {2, 3}))
f == [zq, zr \in K |-> 1]
Init == n = 0
Next == n < 30 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == []<>(n < 99 /\ DOMAIN f # {n})
====
