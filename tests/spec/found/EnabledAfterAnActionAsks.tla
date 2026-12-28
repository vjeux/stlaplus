---- MODULE EnabledAfterAnActionAsks ----
\* The action asks what is in the filter, and TLC does the state. The code that only asks for ENABLED <<Next>>_vars has no check of its own there, because the action has the same one: it must not run for such a state. It read an answer that was not there, and crashed.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
vars == <<n, o>>
K == {x \in [1..2 -> {1, 2}] : x[1] > 5}
P == CHOOSE f \in {[i \in Nat |-> q] : q \in {K}} : TRUE
Init == n = 0 /\ o = 0 
A == n < 20 /\ n % 5 # 4 /\ n' = n + 1 /\ o' = 0
B == n < 20 /\ n % 5 = 4 /\ n' = n + 1 /\ (o' = IF ENABLED (o' \in P[n]) THEN 1 ELSE 2)
Next == A \/ B
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == []<>(o = o)
====
