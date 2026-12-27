---- MODULE KeptEmpty207 ----
(* An empty function with two arguments is no sequence as long as TLC keeps it as it was written. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [p \in {} \X {1} |-> 0]
Next == n < 14 /\ n' = n + 1 /\ v' = [p \in {} \X {1} |-> 0]
Inv == n < 20
Con == n < 5 \/ 1 \notin DOMAIN v
====
