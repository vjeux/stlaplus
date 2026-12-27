---- MODULE ValueIsListed ----
(* A function has a set that TLC keeps as it was written for a value. To compare the function, TLC lists that set, so each of its members comes once from then on. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o
Q == (({1, 2} \X {3}) \cup ({2, 0} \X {3}))
Init == n = 0 /\ o = 0
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ o' = 0 /\ (n = 25 => [x \in {1} |-> Q] = [x \in {1} |-> {<<0, 3>>, <<1, 3>>, <<2, 3>>}])
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ (IF n > 30 THEN o' \in Q ELSE o' = 0)
Next == A \/ B
====
