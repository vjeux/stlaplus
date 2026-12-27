---- MODULE KeptDomain03 ----
(* TLC keeps this function as it was written until somebody asks for all of it. Its domain is S \X T before that, and a list afterwards; only the first one fails for what is no tuple. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n < 5 \/ LET f == [q \in SUBSET {1, 2} |-> 0] IN {"a", "b", "c"} \notin DOMAIN f

====
