---- MODULE JoinedAtTwoPlaces ----
EXTENDS Integers
\* Two steps add another set, and both only depend on n. What one of them has found is of no use for the other one (Questions.Join.key).
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..2 /\ v = {1} \X {1, 2}
Next == /\ n < 900 /\ n' = n + 1 /\ x' = x
        /\ \/ n % 50 = 0 /\ v' = {1} \X {1, 2}
           \/ n % 50 # 0 /\ x = 1 /\ v' = v \cup ({n % 7} \X {3})
           \/ n % 50 # 0 /\ x = 2 /\ v' = v \cup ({3} \X {n % 7})
Inv == n % 50 # 9 \/ \A k \in 1..6 : (IF x = 1 THEN <<k, 3>> ELSE <<3, k>>) \in v
====
