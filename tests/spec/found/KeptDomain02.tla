---- MODULE KeptDomain02 ----
(* TLC keeps this function as it was written until somebody asks for all of it. Its domain is S \X T before that, and a list afterwards; only the first one fails for what is no tuple. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v
Init == n = 0 /\ v = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n < 5 \/ LET f == [i \in 1..2, j \in 1..3 |-> 10 * i + j] IN f[1, 1] = 11 /\ [a |-> 1] \notin DOMAIN f

====
