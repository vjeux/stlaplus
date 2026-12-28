---- MODULE EnabledAfterAnActionAsks2 ----
\* The same with a filter that has members, and an error in ENABLED.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
vars == <<n, o>>
K == {x \in [1..2 -> {1, 2}] : x[1] > 1}
P == CHOOSE f \in {[i \in Nat |-> q] : q \in {K}} : TRUE
Init == n = 0 /\ o = 0 
A == n < 20 /\ n % 5 # 4 /\ n' = n + 1 /\ o' = 0
B == n < 20 /\ n % 5 = 4 /\ n' = n + 1 /\ (o' = IF ENABLED (\E i \in {n} : o' \in P[n] /\ (o' = <<1, 2>> \/ o'[9] = i)) THEN 1 ELSE 2)
Next == A \/ B
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == []<>(o = o)
====
