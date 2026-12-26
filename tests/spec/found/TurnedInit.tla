---- MODULE TurnedInit ----
(* The initial predicate goes through \A as a step does: the first member, then from the last one to the second. For n = 2371, number 3 fails before number 2 ends it: there is no s[0]. *)
EXTENDS Integers, Sequences
VARIABLES n, s, m
Init == n \in 0..3000 /\ s \in {<<1, 2>>, <<2, 1>>} /\ (\A j \in 1..3 : IF j = 3 THEN s[IF n = 2371 THEN 0 ELSE 1] < 3 ELSE j # 2 \/ n % 2 = 0) /\ m \in 1..2
Next == n < 0 /\ n' = n + 1 /\ UNCHANGED <<s, m>>
====
