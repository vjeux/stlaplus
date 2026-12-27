---- MODULE KeptInProperty1 ----
(* DOMAIN of a function that TLC keeps as it was written, in a temporal property *)
EXTENDS Integers, FiniteSets
VARIABLE n
K == ((SUBSET {1, 2}) \cup (SUBSET {2, 3}))
Pq(Q) == <>[](n < 99 /\ (n = 25 => (DOMAIN [zq, zr \in Q |-> 1] # {n})))
Init == n = 0
Next == n < 30 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(Next)
Prop == Pq(K)
====
