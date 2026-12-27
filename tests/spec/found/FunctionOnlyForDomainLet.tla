---- MODULE FunctionOnlyForDomainLet ----
(* The same with a name for the function. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v

Init == n = 0 /\ v = {}
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ (LET f == [q \in {SUBSET {1}, {v}} |-> "a" + 1] IN {v} \in DOMAIN f) \/ TRUE
====
