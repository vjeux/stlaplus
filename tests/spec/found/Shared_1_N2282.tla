---- MODULE Shared_1_N2282 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == ((n < 9 => <<f1>>[1][<<1, 1>>] = f1[<<1, 1>>]) /\ o' = 1) \/ (o' = 2 /\ [a |-> 1] \notin DOMAIN f1)
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ Q([a1 \in 1..2, b1 \in 1..3 |-> 10 * a1 + b1])
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
====
