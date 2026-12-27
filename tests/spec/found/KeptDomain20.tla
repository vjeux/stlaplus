---- MODULE KeptDomain20 ----
(* TLC keeps this function as it was written until somebody asks for all of it. Its domain is S \X T before that, and a list afterwards; only the first one fails for what is no tuple. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
D == {1, 2} \X {m1, m2}
Init == n = 0 /\ v = [p \in D |-> 0]
Next == n < 12 /\ n' = n + 1 /\ v' = [p \in D |-> n]
Inv == TRUE
Con == n < 5 \/ [v' EXCEPT ![[a |-> 1]] = 0] # 7
====
