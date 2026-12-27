---- MODULE FunctionOnlyForDomain ----
(* Only the domain is asked for, but TLC works out all values of the function when it makes it, and fails there. It has no list of one member of the domain, so there was no list of the function here, either, and nobody looked whether its values fail. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES n, v

Init == n = 0 /\ v = {}
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ ({v} \in DOMAIN [q \in {SUBSET {1}, {v}} |-> "a" + 1]) \/ TRUE
====
