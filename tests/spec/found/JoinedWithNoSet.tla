---- MODULE JoinedWithNoSet ----
EXTENDS Integers
\* In one line of states v is a tuple, and TLC fails when something is added to it (Questions.Join.of).
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..2 /\ v = IF x = 1 THEN {1} \X {1, 2} ELSE <<<<1, 1>>, <<1, 2>>>>
Next == n < 900 /\ n' = n + 1 /\ x' = x /\ v' = IF n = 850 THEN v \cup ({2} \X {3, 5, 7}) ELSE v
====
