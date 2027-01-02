---- MODULE JoinedWithAnotherSet ----
EXTENDS Integers
\* What is added depends on a value of the state, so the list of the set that was added before is of no use (Questions.Join.key).
VARIABLES n, v
Init == n = 0 /\ v = {1} \X {1, 2}
Next == n < 900 /\ n' = n + 1 /\ v' = IF n % 50 = 0 THEN {1} \X {1, 2} ELSE v \cup ({n % 7} \X {3, 4})
Inv == n % 50 # 9 \/ \A k \in 1..6 : <<k, 3>> \in v
====
