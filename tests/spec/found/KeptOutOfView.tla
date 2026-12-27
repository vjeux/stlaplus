---- MODULE KeptOutOfView ----
(* The VIEW leaves out v, which has TLC's own object of the constant K. Who compares two states must not list it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, o, v
K == {x \in ((SUBSET {1, 2}) \cup (SUBSET {2, 3})) : Cardinality(x) > 7}
Init == n = 0 /\ s = {0} /\ o = 0 /\ v = K
A == n < 60 /\ n % 10 # 9 /\ n' = n + 1 /\ s' = {n % 3} /\ o' = 0 /\ v' = v
B == n < 60 /\ n % 10 = 9 /\ n > 5 /\ n' = n + 1 /\ s' = s /\ v' = v /\ o' = ([zx \in {1} |-> "a"] \in v)
D == n < 60 /\ n % 10 = 9 /\ n <= 30 /\ n' = n + 1 /\ s' = s /\ o' = 0 /\ v' = v
Next == A \/ B \/ D
Vw == <<n, s, o>>
Con == (n = 25 => ([zq, zr \in K |-> n] # <<n>>))
====
